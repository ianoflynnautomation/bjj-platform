package com.bjjeire.api.competition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.organisation.LocationGuardImpl;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@ExtendWith(MockitoExtension.class)
class CompetitionServiceTest {
    private static final String ID = "665624c1ad01ce465c6cf456";

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private AuditInfoProvider auditInfoProvider;

    @Mock
    private AuditRecorder auditRecorder;

    @Mock
    private UriService uriService;

    @Mock
    private DivisionSignUps divisionSignUps;

    private CompetitionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompetitionServiceImpl(
                mongoTemplate,
                auditInfoProvider,
                auditRecorder,
                new ApiCache(),
                uriService,
                Clock.fixed(Instant.parse("2026-05-31T00:00:00Z"), ZoneOffset.UTC),
                divisionSignUps,
                new LocationGuardImpl(mongoTemplate));
    }

    /**
     * The publish rules are checked on a copy read before the write. An edit that empties the divisions in between must
     * not let an empty competition through, so the write itself requires a division.
     */
    @Test
    void shouldPublishOnlyADraftThatStillHasADivisionWhenItIsWritten() {
        Competition draft =
                CompetitionTestData.competition("bjjeire", CompetitionStatus.DRAFT, LocalDate.parse("2026-06-27"));
        draft.setId(ID);
        given(mongoTemplate.findById(ID, Competition.class)).willReturn(draft);

        // ApiExceptionHandler answers this with 409 urn:bjjeire:conflict.
        assertThatThrownBy(() -> service.publish(ID)).isInstanceOf(OptimisticLockingFailureException.class);

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate)
                .findAndModify(
                        query.capture(), any(Update.class), any(FindAndModifyOptions.class), eq(Competition.class));
        Document filter = query.getValue().getQueryObject();
        assertThat(filter.get("_id")).isEqualTo(ID);
        assertThat(filter.get("divisions.0", Document.class)).containsEntry("$exists", true);
    }

    /**
     * Publish checks the window on the copy it read. Guarding on that copy's version means any edit in between, a
     * window change included, makes the publish fail instead of publishing what was not checked.
     */
    @Test
    void shouldPublishOnlyTheVersionWhoseWindowWasChecked() {
        Competition draft =
                CompetitionTestData.competition("bjjeire", CompetitionStatus.DRAFT, LocalDate.parse("2026-06-27"));
        draft.setId(ID);
        draft.setVersion(4L);
        given(mongoTemplate.findById(ID, Competition.class)).willReturn(draft);

        assertThatThrownBy(() -> service.publish(ID)).isInstanceOf(RuntimeException.class);

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate)
                .findAndModify(
                        query.capture(), any(Update.class), any(FindAndModifyOptions.class), eq(Competition.class));
        assertThat(query.getValue().getQueryObject().get("version")).isEqualTo(4L);
    }

    /**
     * #3006, #3007, research R3: the upcoming list is cached, but a page cached on the competition day is not served
     * after midnight in Ireland. The next read asks Mongo again with the new Irish date.
     */
    @Test
    @Tag("#3006")
    @Tag("#3007")
    void shouldStopServingYesterdaysCachedUpcomingListAtMidnightInIreland() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-06-27T22:59:00Z"));
        Clock moving = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };
        CompetitionServiceImpl movingService = new CompetitionServiceImpl(
                mongoTemplate,
                auditInfoProvider,
                auditRecorder,
                new ApiCache(),
                uriService,
                moving,
                divisionSignUps,
                new LocationGuardImpl(mongoTemplate));
        given(mongoTemplate.find(any(Query.class), eq(Competition.class))).willReturn(List.of());

        movingService.getUpcoming(new PaginationRequest(1, 100), "/api/v1/competition");
        movingService.getUpcoming(new PaginationRequest(1, 100), "/api/v1/competition");
        now.set(Instant.parse("2026-06-27T23:00:00Z"));
        movingService.getUpcoming(new PaginationRequest(1, 100), "/api/v1/competition");

        ArgumentCaptor<Query> queries = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate, times(2)).find(queries.capture(), eq(Competition.class));
        Document first = queries.getAllValues().get(0).getQueryObject();
        Document second = queries.getAllValues().get(1).getQueryObject();
        assertThat(first.get("status")).isEqualTo(CompetitionStatus.PUBLISHED);
        assertThat(first.get("date", Document.class)).containsEntry("$gte", LocalDate.parse("2026-06-27"));
        assertThat(second.get("date", Document.class)).containsEntry("$gte", LocalDate.parse("2026-06-28"));
    }
}
