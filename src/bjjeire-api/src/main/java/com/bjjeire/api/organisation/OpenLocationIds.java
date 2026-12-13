package com.bjjeire.api.organisation;

import com.bjjeire.api.web.OpenLocations;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Open locations from the {@code Location} collection. */
@Component
@RequiredArgsConstructor
public class OpenLocationIds implements OpenLocations {
    private final MongoTemplate mongoTemplate;

    @Override
    public List<String> ids() {
        Query query = Query.query(Criteria.where("state").is(LocationState.OPEN));
        List<String> ids = new ArrayList<>();
        for (OrganisationLocation location : mongoTemplate.find(query, OrganisationLocation.class)) {
            ids.add(location.getId());
        }
        return List.copyOf(ids);
    }

    @Override
    public boolean isOpen(String id) {
        if (id == null) {
            return false;
        }
        OrganisationLocation location = mongoTemplate.findById(id, OrganisationLocation.class);
        return location != null && location.getState() == LocationState.OPEN;
    }
}
