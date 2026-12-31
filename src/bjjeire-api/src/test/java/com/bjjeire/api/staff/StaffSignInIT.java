package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.SoftwarePasskey;
import java.time.Duration;
import java.util.List;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Spec 007 FR-003, research R9: invitation, passkey sign-in, emailed link, refresh and sign-out. */
@Tag("#9101")
class StaffSignInIT extends StaffIntegrationTest {
    private static final String NEW_PERSON = "new.person@example.test";
    private static final String AT_BOOTSTRAP = "[\"" + OrganisationIds.BOOTSTRAP_LOCATION + "\"]";

    @Test
    void shouldInviteAPersonWhoRedeemsTheLinkRegistersAPasskeyAndSignsInWithIt() {
        ResponseEntity<String> invited = invite(NEW_PERSON, "MANAGER", AT_BOOTSTRAP, OWNER_TOKEN);
        assertThat(invited.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(invited).at("/state").asString()).isEqualTo("INVITED");

        ResponseEntity<String> firstSignIn = redeem(linkTokenMailedTo(NEW_PERSON));
        assertThat(body(firstSignIn).at("/staff/role").asString()).isEqualTo("MANAGER");
        assertThat(body(firstSignIn).at("/staff/passkeys").isEmpty()).isTrue();
        assertThat(firstSignIn.getHeaders().getFirst("Set-Cookie"))
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=" + ApiRoutes.STAFF_SESSION);
        // #8002: the marker the site's header reads. Readable by scripts, so it must not carry the token.
        assertThat(firstSignIn.getHeaders().get("Set-Cookie"))
                .hasSize(2)
                .element(1, InstanceOfAssertFactories.STRING)
                .startsWith("bjj_staff_signed_in=1;")
                .contains("Path=/;", "Secure", "SameSite=Strict")
                .doesNotContain("HttpOnly");
        StaffLogin activated =
                mongoTemplate.findOne(Query.query(Criteria.where("email").is(NEW_PERSON)), StaffLogin.class);
        assertThat(activated.getState()).isEqualTo(StaffLoginState.ACTIVE);

        SoftwarePasskey laptop = new SoftwarePasskey();
        ResponseEntity<String> registered = registerPasskey(accessToken(firstSignIn), laptop);
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(registered).at("/label").asString()).isEqualTo("Laptop");

        ResponseEntity<String> passkeySignIn = passkeySignIn(laptop);
        assertThat(body(passkeySignIn).at("/staff/email").asString()).isEqualTo(NEW_PERSON);
        assertThat(get(ApiRoutes.STAFF_ME, accessToken(passkeySignIn)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        // No password, and only the public key is stored.
        assertThat(mongoTemplate.findAll(StaffCredential.class))
                .singleElement()
                .satisfies(
                        credential -> assertThat(credential.getStaffLoginId()).isEqualTo(activated.getId()));
    }

    @Test
    void shouldLetALinkWorkOnlyOnce() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        String link = linkTokenMailedTo(NEW_PERSON);

        assertThat(redeem(link).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(redeem(link).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(redeem("not-a-real-token").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @Tag("#9101")
    void shouldLetAnInvitationLastSevenDaysASignInLinkFifteenMinutesAndASignInTwelveHours() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        assertThat(mongoTemplate.findAll(StaffLink.class))
                .singleElement()
                .satisfies(link -> assertThat(link.getExpiresAt()).isEqualTo(FIXED_NOW.plus(Duration.ofDays(7))));

        redeem(linkTokenMailedTo(NEW_PERSON));
        assertThat(mongoTemplate.findAll(StaffSession.class))
                .singleElement()
                .satisfies(
                        session -> assertThat(session.getExpiresAt()).isEqualTo(FIXED_NOW.plus(Duration.ofHours(12))));

        restTemplate.postForEntity(
                ApiRoutes.STAFF_SESSION + "/link",
                jsonEntity("{ \"email\": \"" + NEW_PERSON + "\" }", null),
                Void.class);
        assertThat(mongoTemplate.findAll(StaffLink.class))
                .filteredOn(link -> link.getPurpose() == StaffLinkPurpose.SIGN_IN)
                .singleElement()
                .satisfies(link -> assertThat(link.getExpiresAt()).isEqualTo(FIXED_NOW.plus(Duration.ofMinutes(15))));
    }

    @Test
    void shouldRefuseAnExpiredInvitation() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        String link = linkTokenMailedTo(NEW_PERSON);
        mongoTemplate.updateMulti(
                new Query(),
                new org.springframework.data.mongodb.core.query.Update().set("expiresAt", FIXED_NOW),
                StaffLink.class);

        assertThat(redeem(link).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldRefuseANonOwnerInvitationWithoutALocationOrAtAClosedOne() {
        assertThat(invite(NEW_PERSON, "COACH", "[]", OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(invite(NEW_PERSON, "COACH", "[\"aaaaaaaaaaaaaaaaaaaaaaaa\"]", OWNER_TOKEN)
                        .getStatusCode()
                        .is4xxClientError())
                .isTrue();
        assertThat(mongoTemplate.findAll(StaffLogin.class)).noneMatch(login -> NEW_PERSON.equals(login.getEmail()));
    }

    @Test
    void shouldRefuseInvitingAnEmailThatIsAlreadyStaff() {
        assertThat(invite("COACH@example.test", "COACH", AT_BOOTSTRAP, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldAnswerALinkRequestTheSameWayForAnyEmailAndMailOnlyAnActiveLogin() {
        for (String email : List.of("coach@example.test", "nobody@example.test")) {
            assertThat(restTemplate
                            .postForEntity(
                                    ApiRoutes.STAFF_SESSION + "/link",
                                    jsonEntity("{ \"email\": \"" + email + "\" }", null),
                                    String.class)
                            .getStatusCode())
                    .isEqualTo(HttpStatus.ACCEPTED);
        }

        assertThat(mailer.awaitSent(1)).extracting(message -> message.to()).containsExactly("coach@example.test");
        assertThat(body(redeem(linkTokenMailedTo("coach@example.test")))
                        .at("/staff/role")
                        .asString())
                .isEqualTo("COACH");
    }

    @Test
    void shouldRefuseAPasskeyAnswerFromAnotherSite() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        String token = accessToken(redeem(linkTokenMailedTo(NEW_PERSON)));

        assertThat(registerPasskey(token, new SoftwarePasskey("https://evil.example"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(mongoTemplate.findAll(StaffCredential.class)).isEmpty();
    }

    @Test
    void shouldRefuseAPasskeyTheOrganisationDoesNotKnow() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        SoftwarePasskey device = new SoftwarePasskey();
        registerPasskey(accessToken(redeem(linkTokenMailedTo(NEW_PERSON))), device);
        mongoTemplate.remove(new Query(), StaffCredential.class);

        assertThat(passkeySignIn(device).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    /** Research R9: the refresh token rotates; presenting a used one ends the whole sign-in. */
    @Test
    void shouldRotateTheRefreshTokenAndEndTheSignInWhenAUsedOneComesBack() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        String first = refreshCookie(redeem(linkTokenMailedTo(NEW_PERSON)));

        ResponseEntity<String> renewed = refresh(first);
        String second = refreshCookie(renewed);
        assertThat(body(renewed).at("/accessToken").asString()).isNotBlank();
        assertThat(second).isNotEqualTo(first);

        assertThat(refresh(first).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(second).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldEndTheSignInOnSignOut() {
        invite(NEW_PERSON, "COACH", AT_BOOTSTRAP, OWNER_TOKEN);
        String cookie = refreshCookie(redeem(linkTokenMailedTo(NEW_PERSON)));

        ResponseEntity<String> signedOut = signOut(cookie);

        assertThat(signedOut.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(signedOut.getHeaders().get("Set-Cookie"))
                .hasSize(2)
                .allSatisfy(cleared -> assertThat(cleared).contains("Max-Age=0"));
        assertThat(refresh(cookie).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
