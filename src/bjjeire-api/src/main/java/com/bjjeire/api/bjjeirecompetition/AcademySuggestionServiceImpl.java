package com.bjjeire.api.bjjeirecompetition;

import com.bjjeire.api.common.ApiCache;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.schema.JsonSchemaObject;
import org.springframework.stereotype.Service;

/**
 * Reads academy names from confirmed sign-ups only: the names competitor lists already show (spec 006 research R3).
 * Names held only on a private profile are never read. The sign-up collection is read by name, as
 * {@link MongoDivisionSignUps} does, so this package does not depend on {@code registration}.
 */
@Service
@RequiredArgsConstructor
public class AcademySuggestionServiceImpl implements AcademySuggestionService {
    private static final String CACHE_KEY = "academy-suggestions";

    private final MongoTemplate mongoTemplate;
    private final ApiCache cache;

    @Override
    public List<AcademySuggestionDto> suggest(String query) {
        String wanted = AcademyNames.normalise(query);
        return academies().stream()
                .filter(academy -> academy.key().contains(wanted))
                .limit(LIMIT)
                .map(academy -> new AcademySuggestionDto(academy.name()))
                .toList();
    }

    /** Every academy on a confirmed sign-up, most used first. Cached for the competitions region's five minutes. */
    private List<KnownAcademy> academies() {
        return cache.getOrCreate(ApiCache.BJJEIRE_COMPETITIONS_TAG, CACHE_KEY, this::loadAcademies);
    }

    private List<KnownAcademy> loadAcademies() {
        Aggregation spellings = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("status")
                        .is(MongoDivisionSignUps.CONFIRMED)
                        .and("academy.name")
                        .type(JsonSchemaObject.Type.STRING)),
                Aggregation.group("academy.name").count().as("count"));
        Map<String, Tally> byKey = new HashMap<>();
        for (Document spelling : mongoTemplate
                .aggregate(spellings, MongoDivisionSignUps.REGISTRATION_COLLECTION, Document.class)
                .getMappedResults()) {
            String name = spelling.getString("_id").trim();
            String key = AcademyNames.normalise(name);
            if (key != null) {
                byKey.computeIfAbsent(key, ignored -> new Tally()).add(name, spelling.getInteger("count"));
            }
        }
        return byKey.entrySet().stream()
                .map(entry ->
                        new KnownAcademy(entry.getKey(), entry.getValue().mostUsedSpelling(), entry.getValue().total))
                .sorted(Comparator.comparingInt(KnownAcademy::signUps)
                        .reversed()
                        .thenComparing(KnownAcademy::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private record KnownAcademy(String key, String name, int signUps) {}

    /** The spellings of one academy and how often each was used. */
    private static final class Tally {
        private final Map<String, Integer> spellings = new HashMap<>();
        private int total;

        void add(String spelling, int count) {
            spellings.merge(spelling, count, Integer::sum);
            total += count;
        }

        /** The most used spelling; a tie goes to the first in alphabetical order, so the answer is stable. */
        String mostUsedSpelling() {
            return spellings.entrySet().stream()
                    .min(Map.Entry.<String, Integer>comparingByValue()
                            .reversed()
                            .thenComparing(Map.Entry.comparingByKey()))
                    .orElseThrow()
                    .getKey();
        }
    }
}
