package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.config.BootstrapProperties;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Invites the first owner when the organisation has none (spec 007 #9132, research R8). Runs after the organisation
 * data move. An invited owner counts, so a second start mails nobody. A blank {@code bootstrap.owner-email} invites
 * nobody.
 */
@Component
@Profile("!seeder")
@Slf4j
@RequiredArgsConstructor
@Order(3)
public class StaffBootstrap implements ApplicationRunner {
    private final MongoTemplate mongoTemplate;
    private final BootstrapProperties bootstrap;
    private final StaffLinks links;
    private final StaffMails mails;
    private final Clock clock;

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("validate") || args.containsOption("help")) {
            return;
        }
        inviteFirstOwner();
    }

    /** The invited owner, or empty when an owner exists or no email is configured. */
    public Optional<StaffLogin> inviteFirstOwner() {
        String email = StaffSessionServiceImpl.normalise(bootstrap.ownerEmail());
        if (email.isEmpty() || ownerExists()) {
            return Optional.empty();
        }
        StaffLogin invited;
        try {
            // Only a removed login with this email is taken over; any other is someone who still works here. A
            // login that is not removed makes the upsert collide on the unique email, as does a second copy
            // starting at the same moment, and either way nobody else is invited.
            invited = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("email").is(email).and("state").is(StaffLoginState.REMOVED)),
                    new Update()
                            .set("role", StaffRole.OWNER)
                            .set("locationIds", List.of())
                            .set("state", StaffLoginState.INVITED)
                            .unset("removedAt")
                            .inc("securityVersion", 1)
                            .inc("version", 1)
                            .setOnInsert("displayName", email)
                            .setOnInsert("createdAt", clock.instant())
                            .setOnInsert("createdBy", StaffLogin.BOOTSTRAP),
                    FindAndModifyOptions.options().upsert(true).returnNew(true),
                    StaffLogin.class);
        } catch (DuplicateKeyException alreadyStaff) {
            log.warn("Did not invite the first owner: the configured email already has a staff login");
            return Optional.empty();
        }
        if (invited == null) {
            return Optional.empty();
        }
        mails.invite(invited, links.create(StaffLinkPurpose.INVITE, invited.getId()));
        log.info("Invited the first owner of the organisation");
        return Optional.of(invited);
    }

    private boolean ownerExists() {
        return mongoTemplate.exists(
                Query.query(
                        Criteria.where("role").is(StaffRole.OWNER).and("state").ne(StaffLoginState.REMOVED)),
                StaffLogin.class);
    }
}
