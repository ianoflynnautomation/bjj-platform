package com.bjjeire.api.feature;

import com.bjjeire.api.web.FeatureResolution;
import java.util.HashSet;
import java.util.List;

/** Whether a new scope drops locations the current one covers. Widening is not narrowing. */
public final class FeatureNarrowing {
    private FeatureNarrowing() {}

    /**
     * @param current the stored switch
     * @param nextScope the scope being asked for
     * @param nextLocationIds the locations being asked for
     * @return true when the owner is switching off or dropping a location
     */
    public static boolean narrows(FeatureResolution.Setting current, String nextScope, List<String> nextLocationIds) {
        if ("off".equals(current.scope())) {
            return false;
        }
        if ("off".equals(nextScope)) {
            return true;
        }
        if ("allLocations".equals(current.scope())) {
            return "chosenLocations".equals(nextScope);
        }
        return "chosenLocations".equals(current.scope())
                && "chosenLocations".equals(nextScope)
                && !new HashSet<>(nextLocationIds).containsAll(current.locationIds());
    }
}
