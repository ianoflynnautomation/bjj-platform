package com.bjjeire.api.seeder;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.registration.BjjEireCompetitionRegistration;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

public final class SeederJson {
    private SeederJson() {}

    public static ObjectMapper mapper(boolean strict, boolean relativeDates, Clock clock) {
        JsonMapper.Builder builder = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, strict)
                .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES, !strict);

        if (relativeDates) {
            SimpleModule relativeModule = new SimpleModule();
            relativeModule.addDeserializer(Instant.class, new RelativeInstantDeserializer(clock));
            builder.addModule(relativeModule);
        }

        ObjectMapper mapper = builder.build();
        for (Class<?> auditedType :
                List.of(BjjEireCompetition.class, Account.class, BjjEireCompetitionRegistration.class)) {
            mapper.addMixIn(auditedType, AuditJsonMixin.class);
        }
        mapper.addMixIn(MerchOrder.class, CreatedAtJsonMixin.class);
        return mapper;
    }

    /** Orders store only their creation time, under {@code createdAt}. */
    private interface CreatedAtJsonMixin {
        @JsonProperty("createdAt")
        Instant getCreatedOnUtc();

        @JsonProperty("createdAt")
        void setCreatedOnUtc(Instant value);
    }

    private interface AuditJsonMixin {
        @JsonProperty("createdAt")
        Instant getCreatedOnUtc();

        @JsonProperty("createdAt")
        void setCreatedOnUtc(Instant value);

        @JsonProperty("updatedAt")
        Instant getUpdatedOnUtc();

        @JsonProperty("updatedAt")
        void setUpdatedOnUtc(Instant value);
    }
}
