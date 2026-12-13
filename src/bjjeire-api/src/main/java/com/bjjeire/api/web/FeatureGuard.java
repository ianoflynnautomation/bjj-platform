package com.bjjeire.api.web;

/**
 * Refuses a use of a feature at a location where it is off. Later slices call this beside {@code LocationGuard}. A
 * refusal is a 404, the same answer as a feature that is off everywhere.
 */
public interface FeatureGuard {
    /**
     * Continues when the flag is on at the location.
     *
     * @param flag catalogue flag
     * @param locationId location the record belongs to
     */
    void require(FeatureFlag flag, String locationId);
}
