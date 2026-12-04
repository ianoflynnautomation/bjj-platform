package com.bjjeire.api.registration;

import com.bjjeire.api.account.AccountSaved;
import com.bjjeire.api.account.AccountService;
import com.bjjeire.api.account.SignUpProfile;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.competition.CompetitionDto;
import com.bjjeire.api.competition.CompetitionService;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.DivisionDto;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Copies a competitor's new name, academy and affiliation to their active sign-ups in competitions still running, and
 * flags a sign-up whose division no longer fits their belt or gender (research R8, spec edge case). The division is
 * never changed for them.
 *
 * <p>Runs after the profile save commits, in a transaction of its own, from the event publication registry (ADR-0017).
 * A failure leaves the publication incomplete and {@code config.EventPublicationSweep} resubmits it. It reads the
 * profile as it is now, so running it again, or after a later save, is harmless.
 */
@Component
@RequiredArgsConstructor
class RegistrationProfileListener {
    private final MongoTemplate mongoTemplate;
    private final CompetitionService competitionService;
    private final ApiCache cache;
    private final AccountService accountService;

    @ApplicationModuleListener
    void onProfileSaved(AccountSaved event) {
        // Gone: the account was deleted after the save, and RegistrationAnonymiser has dealt with its sign-ups.
        accountService.findSignUpProfileById(event.accountId()).ifPresent(this::propagate);
    }

    private void propagate(SignUpProfile profile) {
        List<CompetitionRegistration> active = mongoTemplate.find(
                Query.query(Criteria.where("accountId")
                        .is(profile.accountId())
                        .and("active")
                        .is(true)),
                CompetitionRegistration.class);
        if (active.isEmpty()) {
            return;
        }
        Map<String, Optional<CompetitionDto>> competitions = active.stream()
                .map(CompetitionRegistration::getCompetitionId)
                .distinct()
                .collect(Collectors.toMap(id -> id, competitionService::getForAdmin));
        for (CompetitionRegistration registration : active) {
            Optional<CompetitionDto> competition = competitions.get(registration.getCompetitionId());
            if (competition.isEmpty()
                    || competition.get().status() == CompetitionStatus.FINISHED
                    || competition.get().status() == CompetitionStatus.CANCELLED) {
                continue;
            }
            boolean mismatch = competition.get().divisions().stream()
                    .filter(division -> division.id().equals(registration.getDivisionId()))
                    .findFirst()
                    .map(division -> !fits(division, profile))
                    .orElse(false);
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id")
                            .is(registration.getId())
                            .and("active")
                            .is(true)),
                    new Update()
                            .set("displayName", profile.displayName())
                            .set("academy", profile.academy())
                            .set("affiliation", profile.affiliation())
                            .set("academyKey", TeamKeys.academyKey(profile.academy()))
                            .set("affiliationKey", TeamKeys.affiliationKey(profile.affiliation()))
                            .set("profileMismatch", mismatch),
                    CompetitionRegistration.class);
        }
        cache.removeByTag(ApiCache.COMPETITIONS_TAG);
    }

    private static boolean fits(DivisionDto division, SignUpProfile profile) {
        return division.gender() == profile.gender() && division.belt() == profile.belt();
    }
}
