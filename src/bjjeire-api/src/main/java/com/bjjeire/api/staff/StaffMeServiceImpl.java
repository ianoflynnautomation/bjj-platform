package com.bjjeire.api.staff;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffMeDto;
import com.bjjeire.api.staff.StaffDtos.StaffPasskeyDto;
import com.bjjeire.api.web.ApiProblems;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
@Profile("!seeder")
@RequiredArgsConstructor
public class StaffMeServiceImpl implements StaffMeService {
    private final MongoTemplate mongoTemplate;
    private final StaffPasskeys passkeys;
    private final StaffViews views;
    private final AuditRecorder auditRecorder;

    @Override
    public StaffMeDto me() {
        StaffAccess access = access();
        if (access.support()) {
            SupportGrant grant = mongoTemplate.findById(access.supportGrantId(), SupportGrant.class);
            if (grant == null) {
                throw ApiProblems.unauthorized("This sign-in has ended. Sign in again.");
            }
            return views.me(grant);
        }
        return views.me(login(access));
    }

    @Override
    public PasskeyOptionsDto registrationOptions() {
        StaffPasskeys.Options options = passkeys.registrationOptions(login(ownLogin()));
        return new PasskeyOptionsDto(options.ceremonyId(), options.publicKey());
    }

    @Override
    public StaffPasskeyDto registerPasskey(String ceremonyId, JsonNode credential, String label) {
        StaffLogin login = login(ownLogin());
        StaffCredential saved = passkeys.register(login, ceremonyId, credential, label)
                .orElseThrow(() -> ApiProblems.badRequest(
                        "The passkey could not be registered. Start again from the passkey button."));
        auditRecorder.record(AuditAction.Create, StaffCredential.ENTITY_NAME, saved.getId(), 1);
        return new StaffPasskeyDto(saved.getId(), saved.getLabel(), saved.getCreatedAt(), saved.getLastUsedAt());
    }

    @Override
    public boolean removePasskey(String passkeyId) {
        StaffAccess access = ownLogin();
        long removed = mongoTemplate
                .remove(
                        Query.query(Criteria.where("_id")
                                .is(passkeyId)
                                .and("staffLoginId")
                                .is(access.staffLoginId())),
                        StaffCredential.class)
                .getDeletedCount();
        if (removed > 0) {
            auditRecorder.record(AuditAction.Delete, StaffCredential.ENTITY_NAME, passkeyId, removed);
        }
        return removed > 0;
    }

    private StaffAccess ownLogin() {
        StaffAccess access = access();
        if (access.support()) {
            throw ApiProblems.forbidden();
        }
        return access;
    }

    private StaffLogin login(StaffAccess access) {
        StaffLogin login = mongoTemplate.findById(access.staffLoginId(), StaffLogin.class);
        if (login == null) {
            throw ApiProblems.unauthorized("This sign-in has ended. Sign in again.");
        }
        return login;
    }

    private static StaffAccess access() {
        return StaffAccess.current().orElseThrow(() -> ApiProblems.unauthorized("Sign in as staff."));
    }
}
