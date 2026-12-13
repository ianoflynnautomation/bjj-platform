package com.bjjeire.api.feature;

import com.bjjeire.api.web.FeatureSettingSnapshot;
import com.bjjeire.api.web.FeatureSettingSource;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Reads {@code featureSettings} for the flag cache. */
@Component
@RequiredArgsConstructor
public class FeatureSettingSourceImpl implements FeatureSettingSource {
    private final FeatureSettingRepository repository;

    @Override
    public List<FeatureSettingSnapshot> load() {
        List<FeatureSettingSnapshot> rows = new ArrayList<>();
        for (FeatureSetting setting : repository.findAll()) {
            rows.add(new FeatureSettingSnapshot(
                    setting.getFeature(), setting.getScope(), setting.getLocationIds(), setting.getReadOnlyUntil()));
        }
        return List.copyOf(rows);
    }
}
