package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.OpenLocations;
import com.bjjeire.api.web.OrganisationEntitlements;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/** #9201: planning Essentials does not write. */
@ExtendWith(MockitoExtension.class)
class FeatureAdminServiceTest {
    @Mock
    private FeatureSettingRepository repository;

    @Mock
    private FeatureSettingStore store;

    @Mock
    private OrganisationEntitlements entitlements;

    @Mock
    private OpenLocations openLocations;

    @Mock
    private FeatureOffImpactRegistry impacts;

    @Mock
    private FeatureFlagService featureFlags;

    @Mock
    private AuditRecorder auditRecorder;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private Clock clock;

    @InjectMocks
    private FeatureAdminServiceImpl service;

    @Test
    @Tag("#9201")
    void shouldNotWriteWhenThePresetIsADryRun() {
        when(repository.findAll()).thenReturn(List.of());
        when(entitlements.includes(any())).thenReturn(true);
        when(openLocations.ids()).thenReturn(List.of());

        PresetResult result = service.applyPreset(new ApplyPresetCommand("essentials", true, null));

        assertThat(result.dryRun()).isTrue();
        assertThat(result.changes()).extracting(FeatureChange::feature).contains("Gym", "Dashboard");
        verifyNoInteractions(store, events, auditRecorder);
    }
}
