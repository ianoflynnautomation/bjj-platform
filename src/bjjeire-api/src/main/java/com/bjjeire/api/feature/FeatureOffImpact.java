package com.bjjeire.api.feature;

import java.util.List;

/**
 * What an owner would lose by narrowing a feature. Later slices register a bean. Switching off never deletes; the words
 * are the warning.
 */
public interface FeatureOffImpact {
    /** @return the stored feature's wire name */
    String feature();

    /**
     * @param nextScope the scope the owner is asking for
     * @param locationIds the locations the owner is asking for
     * @return sentences, empty when nothing is in the way
     */
    List<String> impactOf(String nextScope, List<String> locationIds);
}
