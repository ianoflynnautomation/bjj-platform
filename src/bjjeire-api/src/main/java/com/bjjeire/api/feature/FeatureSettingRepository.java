package com.bjjeire.api.feature;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Stored feature switches. */
public interface FeatureSettingRepository extends MongoRepository<FeatureSetting, String> {
    /**
     * @param feature wire name
     * @return the switch, if the owner has saved one
     */
    Optional<FeatureSetting> findByFeature(String feature);
}
