package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.staff.StaffDtos.StaffLoginDto;
import com.bjjeire.api.staff.StaffDtos.StaffMeDto;
import com.bjjeire.api.staff.StaffDtos.StaffPasskeyDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Builds the staff read models. */
@Component
@RequiredArgsConstructor
class StaffViews {
    private final MongoTemplate mongoTemplate;

    StaffMeDto me(StaffLogin login) {
        return new StaffMeDto(
                login.getId(),
                login.getEmail(),
                login.getDisplayName(),
                login.getRole(),
                locations(login),
                false,
                null,
                passkeys(login.getId()));
    }

    StaffMeDto me(SupportGrant grant) {
        return new StaffMeDto(
                grant.getId(),
                grant.getOperatorEmail(),
                "Support",
                StaffRole.OWNER,
                List.of(),
                true,
                grant.getEndsAt(),
                List.of());
    }

    StaffLoginDto login(StaffLogin login) {
        return new StaffLoginDto(
                login.getId(),
                login.getEmail(),
                login.getDisplayName(),
                login.getRole(),
                locations(login),
                login.getState(),
                passkeys(login.getId()),
                login.getCreatedAt(),
                login.getVersion());
    }

    List<StaffPasskeyDto> passkeys(String staffLoginId) {
        Query query = Query.query(Criteria.where("staffLoginId").is(staffLoginId))
                .with(Sort.by(Sort.Direction.ASC, "createdAt"));
        return mongoTemplate.find(query, StaffCredential.class).stream()
                .map(credential -> new StaffPasskeyDto(
                        credential.getId(),
                        credential.getLabel(),
                        credential.getCreatedAt(),
                        credential.getLastUsedAt()))
                .toList();
    }

    private static List<String> locations(StaffLogin login) {
        return login.getRole().everyLocation() || login.getLocationIds() == null
                ? List.of()
                : List.copyOf(login.getLocationIds());
    }
}
