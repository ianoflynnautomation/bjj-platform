package com.bjjeire.api.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

/**
 * The impact contributors. Production beans are injected. A test adds one and removes it, because the integration tests
 * share one Spring context.
 */
@Component
public class FeatureOffImpactRegistry {
    private final List<FeatureOffImpact> beans;
    private final List<FeatureOffImpact> extra = new CopyOnWriteArrayList<>();

    /** @param beans contributors declared as Spring beans; empty until a later slice */
    public FeatureOffImpactRegistry(List<FeatureOffImpact> beans) {
        this.beans = List.copyOf(beans);
    }

    /** @param impact a contributor for one test */
    public void add(FeatureOffImpact impact) {
        extra.add(impact);
    }

    /** @param impact the contributor {@link #add} registered */
    public void remove(FeatureOffImpact impact) {
        extra.remove(impact);
    }

    /** Drops every contributor a test added. */
    public void clearExtras() {
        extra.clear();
    }

    /**
     * @param feature wire name
     * @param nextScope proposed scope
     * @param locationIds proposed locations
     * @return sentences from every contributor for that feature
     */
    public List<String> impactOf(String feature, String nextScope, List<String> locationIds) {
        List<String> messages = new ArrayList<>();
        for (FeatureOffImpact contributor : contributors()) {
            if (feature.equals(contributor.feature())) {
                messages.addAll(contributor.impactOf(nextScope, locationIds));
            }
        }
        return List.copyOf(messages);
    }

    private List<FeatureOffImpact> contributors() {
        List<FeatureOffImpact> all = new ArrayList<>(beans);
        all.addAll(extra);
        return all;
    }
}
