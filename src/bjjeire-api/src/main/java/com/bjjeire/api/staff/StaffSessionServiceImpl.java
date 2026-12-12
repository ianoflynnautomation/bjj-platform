package com.bjjeire.api.staff;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffSessionDto;
import com.bjjeire.api.web.ApiProblems;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Service
@Profile("!seeder")
@RequiredArgsConstructor
public class StaffSessionServiceImpl implements StaffSessionService {
    private static final String NOT_VALID = "This sign-in is not valid. Ask for a new link.";

    private final MongoTemplate mongoTemplate;
    private final StaffTokens tokens;
    private final StaffLinks links;
    private final StaffSessions sessions;
    private final StaffPasskeys passkeys;
    private final StaffMails mails;
    private final StaffViews views;
    private final StaffDirectory directory;
    private final AuditRecorder auditRecorder;
    private final Clock clock;

    @Override
    public void requestLink(String email) {
        StaffLogin login = mongoTemplate.findOne(
                Query.query(Criteria.where("email")
                        .is(normalise(email))
                        .and("state")
                        .is(StaffLoginState.ACTIVE)),
                StaffLogin.class);
        if (login != null) {
            mails.signIn(login, links.create(StaffLinkPurpose.SIGN_IN, login.getId()));
        }
    }

    @Override
    public SignedIn redeemLink(String token) {
        StaffLink link = links.redeem(token).orElseThrow(StaffSessionServiceImpl::notValid);
        return switch (link.getPurpose()) {
            case INVITE -> staff(activate(link.getStaffLoginId()));
            case SIGN_IN -> staff(active(link.getStaffLoginId()).orElseThrow(StaffSessionServiceImpl::notValid));
            case SUPPORT -> support(link.getSupportGrantId());
        };
    }

    @Override
    public PasskeyOptionsDto passkeyOptions() {
        StaffPasskeys.Options options = passkeys.authenticationOptions();
        return new PasskeyOptionsDto(options.ceremonyId(), options.publicKey());
    }

    @Override
    public SignedIn signInWithPasskey(String ceremonyId, JsonNode credential) {
        String loginId = passkeys.authenticate(ceremonyId, credential)
                .orElseThrow(() -> ApiProblems.unauthorized("The passkey could not be verified."));
        return staff(active(loginId).orElseThrow(() -> ApiProblems.unauthorized("The passkey could not be verified.")));
    }

    @Override
    public SignedIn refresh(String refreshToken) {
        StaffSessions.Refresh next = sessions.rotate(refreshToken).orElseThrow(StaffSessionServiceImpl::expired);
        StaffSession session = next.session();
        if (session.getSupportGrantId() != null) {
            SupportGrant grant = mongoTemplate.findById(session.getSupportGrantId(), SupportGrant.class);
            if (grant == null || !grant.liveAt(clock.instant())) {
                sessions.revokeGrant(session.getSupportGrantId());
                throw expired();
            }
            return signedIn(tokens.issueSupport(grant), views.me(grant), next);
        }
        Optional<StaffLogin> login = active(session.getStaffLoginId());
        if (login.isEmpty()) {
            sessions.revokeLogin(session.getStaffLoginId());
            throw expired();
        }
        return signedIn(tokens.issue(login.get()), views.me(login.get()), next);
    }

    @Override
    public void signOut(String refreshToken) {
        sessions.end(refreshToken);
    }

    @Override
    public SignedIn localSignIn(String email) {
        Query query = email == null || email.isBlank()
                ? Query.query(Criteria.where("role")
                                .is(StaffRole.OWNER)
                                .and("state")
                                .ne(StaffLoginState.REMOVED))
                        .with(Sort.by(Sort.Direction.ASC, "createdAt", "_id"))
                : Query.query(Criteria.where("email")
                        .is(normalise(email))
                        .and("state")
                        .ne(StaffLoginState.REMOVED));
        StaffLogin login = mongoTemplate.findOne(query, StaffLogin.class);
        if (login == null) {
            throw ApiProblems.notFound();
        }
        return staff(login.getState() == StaffLoginState.INVITED ? activate(login.getId()) : login);
    }

    private SignedIn staff(StaffLogin login) {
        return signedIn(tokens.issue(login), views.me(login), sessions.startStaff(login.getId()));
    }

    private SignedIn support(String grantId) {
        SupportGrant grant = grantId == null ? null : mongoTemplate.findById(grantId, SupportGrant.class);
        if (grant == null || !grant.liveAt(clock.instant())) {
            throw notValid();
        }
        return signedIn(tokens.issueSupport(grant), views.me(grant), sessions.startSupport(grant));
    }

    private static SignedIn signedIn(
            StaffTokens.Issued access, StaffDtos.StaffMeDto me, StaffSessions.Refresh refresh) {
        return new SignedIn(
                new StaffSessionDto(access.accessToken(), access.expiresAt(), me),
                refresh.token(),
                refresh.expiresAt());
    }

    /** An invited login becomes active on its first sign-in. A removed one cannot sign in. */
    private StaffLogin activate(String loginId) {
        StaffLogin activated = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(loginId).and("state").is(StaffLoginState.INVITED)),
                new Update().set("state", StaffLoginState.ACTIVE).inc("securityVersion", 1),
                FindAndModifyOptions.options().returnNew(true),
                StaffLogin.class);
        if (activated != null) {
            directory.evictLogin(loginId);
            auditRecorder.recordAs(loginId, AuditAction.Update, StaffLogin.ENTITY_NAME, loginId, null, 1);
            return activated;
        }
        return active(loginId).orElseThrow(StaffSessionServiceImpl::notValid);
    }

    private Optional<StaffLogin> active(String loginId) {
        if (loginId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mongoTemplate.findById(loginId, StaffLogin.class))
                .filter(login -> login.getState() == StaffLoginState.ACTIVE);
    }

    static String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException notValid() {
        return ApiProblems.unauthorized(NOT_VALID);
    }

    private static ResponseStatusException expired() {
        return ApiProblems.unauthorized("This sign-in has ended. Sign in again.");
    }
}
