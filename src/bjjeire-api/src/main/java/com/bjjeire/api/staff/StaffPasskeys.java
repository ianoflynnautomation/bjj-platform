package com.bjjeire.api.staff;

import com.bjjeire.api.config.BjjEireProperties;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.web.webauthn.api.AttestationConveyancePreference;
import org.springframework.security.web.webauthn.api.AuthenticatorAssertionResponse;
import org.springframework.security.web.webauthn.api.AuthenticatorAttestationResponse;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.AuthenticatorTransport;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutableCredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCose;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredential;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialDescriptor;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialParameters;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.security.web.webauthn.management.ImmutableRelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyPublicKey;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The passkey ceremonies (spec 007 FR-003, research R9), through Spring Security's WebAuthn support on WebAuthn4J.
 *
 * <p>The API keeps no HTTP session, so each ceremony's challenge waits in a {@link StaffCeremony} document between its
 * two requests. The options are built here, not by Spring's defaults, so the second request can rebuild exactly the
 * options the browser was given from the stored challenge. The relying party is the organisation's public URL: its host
 * is the relying party id and its origin the only allowed origin.
 */
@Component
@Profile("!seeder")
@Slf4j
class StaffPasskeys {
    private static final Duration TIMEOUT = StaffCeremony.LIFETIME;
    private static final TypeReference<PublicKeyCredential<AuthenticatorAttestationResponse>> ATTESTATION =
            new TypeReference<>() {};
    private static final TypeReference<PublicKeyCredential<AuthenticatorAssertionResponse>> ASSERTION =
            new TypeReference<>() {};

    private final MongoTemplate mongoTemplate;
    private final Clock clock;
    private final PublicKeyCredentialRpEntity relyingParty;
    private final Webauthn4JRelyingPartyOperations operations;
    private final JsonMapper json;

    StaffPasskeys(MongoTemplate mongoTemplate, Clock clock, StaffTokens tokens, BjjEireProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.clock = clock;
        URI site = URI.create(tokens.issuer());
        String origin = site.getScheme() + "://" + site.getHost() + (site.getPort() < 0 ? "" : ":" + site.getPort());
        String name = properties.organisation().name();
        this.relyingParty = PublicKeyCredentialRpEntity.builder()
                .id(site.getHost())
                .name(name.isBlank() ? site.getHost() : name)
                .build();
        this.operations = new Webauthn4JRelyingPartyOperations(
                new UserEntities(mongoTemplate), new Credentials(mongoTemplate, clock), relyingParty, Set.of(origin));
        this.json = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();
    }

    /** A ceremony's id and the options to give the browser, in the WebAuthn JSON form. */
    record Options(String ceremonyId, JsonNode publicKey) {}

    /** Starts registering a passkey for {@code login}. Gives the login a user handle if it has none. */
    Options registrationOptions(StaffLogin login) {
        String userHandle = userHandle(login);
        Bytes challenge = Bytes.random();
        StaffCeremony ceremony = mongoTemplate.insert(StaffCeremony.builder()
                .purpose(StaffCeremony.Purpose.REGISTER)
                .staffLoginId(login.getId())
                .challenge(challenge.toBase64UrlString())
                .userHandle(userHandle)
                .expiresAt(clock.instant().plus(TIMEOUT))
                .build());
        PublicKeyCredentialCreationOptions options =
                creationOptions(challenge, userEntity(login, userHandle), excluded(login.getId()));
        return new Options(ceremony.getId(), json.valueToTree(options));
    }

    /**
     * Verifies the browser's answer to a registration ceremony and stores the passkey. Empty when the ceremony is
     * unknown, used, expired, or belongs to another login, or the answer does not verify.
     */
    Optional<StaffCredential> register(StaffLogin login, String ceremonyId, JsonNode credential, String label) {
        Optional<StaffCeremony> ceremony = take(ceremonyId, StaffCeremony.Purpose.REGISTER);
        if (ceremony.isEmpty() || !login.getId().equals(ceremony.get().getStaffLoginId())) {
            return Optional.empty();
        }
        StaffCeremony started = ceremony.get();
        PublicKeyCredentialCreationOptions options = creationOptions(
                Bytes.fromBase64(started.getChallenge()), userEntity(login, started.getUserHandle()), List.of());
        try {
            PublicKeyCredential<AuthenticatorAttestationResponse> answer =
                    json.readValue(credential.toString(), ATTESTATION);
            CredentialRecord record = operations.registerCredential(
                    new ImmutableRelyingPartyRegistrationRequest(options, new RelyingPartyPublicKey(answer, label)));
            return Optional.ofNullable(mongoTemplate.findOne(
                    Query.query(Criteria.where("credentialId")
                            .is(record.getCredentialId().toBase64UrlString())),
                    StaffCredential.class));
        } catch (RuntimeException refused) {
            log.info(
                    "A passkey registration did not verify: {}",
                    refused.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Starts a sign-in with a passkey. The browser offers whichever passkey the person holds for this site. */
    Options authenticationOptions() {
        Bytes challenge = Bytes.random();
        StaffCeremony ceremony = mongoTemplate.insert(StaffCeremony.builder()
                .purpose(StaffCeremony.Purpose.AUTHENTICATE)
                .challenge(challenge.toBase64UrlString())
                .expiresAt(clock.instant().plus(TIMEOUT))
                .build());
        return new Options(ceremony.getId(), json.valueToTree(requestOptions(challenge)));
    }

    /** The login whose passkey answered the ceremony, or empty when nothing verifies. */
    Optional<String> authenticate(String ceremonyId, JsonNode credential) {
        Optional<StaffCeremony> ceremony = take(ceremonyId, StaffCeremony.Purpose.AUTHENTICATE);
        if (ceremony.isEmpty() || credential == null) {
            return Optional.empty();
        }
        try {
            PublicKeyCredential<AuthenticatorAssertionResponse> answer =
                    json.readValue(credential.toString(), ASSERTION);
            PublicKeyCredentialUserEntity user = operations.authenticate(new RelyingPartyAuthenticationRequest(
                    requestOptions(Bytes.fromBase64(ceremony.get().getChallenge())), answer));
            return Optional.ofNullable(user).map(PublicKeyCredentialUserEntity::getName);
        } catch (RuntimeException refused) {
            log.info("A passkey sign-in did not verify: {}", refused.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private Optional<StaffCeremony> take(String ceremonyId, StaffCeremony.Purpose purpose) {
        if (ceremonyId == null || !org.bson.types.ObjectId.isValid(ceremonyId)) {
            return Optional.empty();
        }
        StaffCeremony ceremony = mongoTemplate.findAndRemove(
                Query.query(Criteria.where("_id").is(ceremonyId).and("purpose").is(purpose)), StaffCeremony.class);
        if (ceremony == null || !clock.instant().isBefore(ceremony.getExpiresAt())) {
            return Optional.empty();
        }
        return Optional.of(ceremony);
    }

    private PublicKeyCredentialCreationOptions creationOptions(
            Bytes challenge, PublicKeyCredentialUserEntity user, List<PublicKeyCredentialDescriptor> exclude) {
        return PublicKeyCredentialCreationOptions.builder()
                .rp(relyingParty)
                .user(user)
                .challenge(challenge)
                .pubKeyCredParams(PublicKeyCredentialParameters.ES256, PublicKeyCredentialParameters.RS256)
                .timeout(TIMEOUT)
                .excludeCredentials(exclude)
                .authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                        .residentKey(ResidentKeyRequirement.REQUIRED)
                        .userVerification(UserVerificationRequirement.PREFERRED)
                        .build())
                .attestation(AttestationConveyancePreference.NONE)
                .build();
    }

    private PublicKeyCredentialRequestOptions requestOptions(Bytes challenge) {
        return PublicKeyCredentialRequestOptions.builder()
                .challenge(challenge)
                .timeout(TIMEOUT)
                .rpId(relyingParty.getId())
                .allowCredentials(List.of())
                .userVerification(UserVerificationRequirement.PREFERRED)
                .build();
    }

    private List<PublicKeyCredentialDescriptor> excluded(String staffLoginId) {
        return mongoTemplate
                .find(Query.query(Criteria.where("staffLoginId").is(staffLoginId)), StaffCredential.class)
                .stream()
                .map(credential -> PublicKeyCredentialDescriptor.builder()
                        .type(PublicKeyCredentialType.PUBLIC_KEY)
                        .id(Bytes.fromBase64(credential.getCredentialId()))
                        .build())
                .toList();
    }

    private String userHandle(StaffLogin login) {
        if (login.getUserHandle() != null) {
            return login.getUserHandle();
        }
        String handle = Bytes.random().toBase64UrlString();
        StaffLogin updated = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(login.getId())
                        .and("userHandle")
                        .is(null)),
                new Update().set("userHandle", handle),
                org.springframework.data.mongodb.core.FindAndModifyOptions.options()
                        .returnNew(true),
                StaffLogin.class);
        if (updated != null) {
            login.setUserHandle(handle);
            return handle;
        }
        StaffLogin current = mongoTemplate.findById(login.getId(), StaffLogin.class);
        login.setUserHandle(current == null ? handle : current.getUserHandle());
        return login.getUserHandle();
    }

    private static PublicKeyCredentialUserEntity userEntity(StaffLogin login, String userHandle) {
        return ImmutablePublicKeyCredentialUserEntity.builder()
                .id(Bytes.fromBase64(userHandle))
                .name(login.getId())
                .displayName(login.getEmail())
                .build();
    }

    /** The WebAuthn user is the staff login: its id is the user name and its user handle the WebAuthn id. */
    private record UserEntities(MongoTemplate mongoTemplate) implements PublicKeyCredentialUserEntityRepository {
        @Override
        public PublicKeyCredentialUserEntity findById(Bytes id) {
            StaffLogin login = mongoTemplate.findOne(
                    Query.query(Criteria.where("userHandle").is(id.toBase64UrlString())), StaffLogin.class);
            return login == null ? null : userEntity(login, login.getUserHandle());
        }

        @Override
        public PublicKeyCredentialUserEntity findByUsername(String username) {
            if (username == null || !org.bson.types.ObjectId.isValid(username)) {
                return null;
            }
            StaffLogin login = mongoTemplate.findById(username, StaffLogin.class);
            return login == null || login.getUserHandle() == null ? null : userEntity(login, login.getUserHandle());
        }

        @Override
        public void save(PublicKeyCredentialUserEntity userEntity) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id")
                            .is(userEntity.getName())
                            .and("userHandle")
                            .is(null)),
                    new Update().set("userHandle", userEntity.getId().toBase64UrlString()),
                    StaffLogin.class);
        }

        @Override
        public void delete(Bytes id) {
            // A login's user handle never changes; removing a login keeps it.
        }
    }

    /** Passkeys in {@link StaffCredential}. */
    private record Credentials(MongoTemplate mongoTemplate, Clock clock) implements UserCredentialRepository {
        @Override
        public void delete(Bytes credentialId) {
            mongoTemplate.remove(
                    Query.query(Criteria.where("credentialId").is(credentialId.toBase64UrlString())),
                    StaffCredential.class);
        }

        @Override
        public void save(CredentialRecord record) {
            String credentialId = record.getCredentialId().toBase64UrlString();
            StaffCredential existing = mongoTemplate.findOne(
                    Query.query(Criteria.where("credentialId").is(credentialId)), StaffCredential.class);
            if (existing != null) {
                existing.setSignatureCount(record.getSignatureCount());
                existing.setUvInitialized(record.isUvInitialized());
                existing.setBackupState(record.isBackupState());
                existing.setLastUsedAt(clock.instant());
                mongoTemplate.save(existing);
                return;
            }
            String userHandle = record.getUserEntityUserId().toBase64UrlString();
            StaffLogin login = mongoTemplate.findOne(
                    Query.query(Criteria.where("userHandle").is(userHandle)), StaffLogin.class);
            if (login == null) {
                throw new IllegalStateException("A passkey was registered for an unknown user handle");
            }
            Instant now = clock.instant();
            mongoTemplate.insert(StaffCredential.builder()
                    .staffLoginId(login.getId())
                    .credentialId(credentialId)
                    .userHandle(userHandle)
                    .publicKey(new Bytes(record.getPublicKey().getBytes()).toBase64UrlString())
                    .signatureCount(record.getSignatureCount())
                    .uvInitialized(record.isUvInitialized())
                    .backupEligible(record.isBackupEligible())
                    .backupState(record.isBackupState())
                    .transports(
                            record.getTransports() == null
                                    ? List.of()
                                    : record.getTransports().stream()
                                            .map(AuthenticatorTransport::getValue)
                                            .sorted()
                                            .toList())
                    .attestationObject(base64(record.getAttestationObject()))
                    .attestationClientDataJson(base64(record.getAttestationClientDataJSON()))
                    .label(label(record.getLabel()))
                    .createdAt(now)
                    .lastUsedAt(now)
                    .build());
        }

        @Override
        public CredentialRecord findByCredentialId(Bytes credentialId) {
            StaffCredential credential = mongoTemplate.findOne(
                    Query.query(Criteria.where("credentialId").is(credentialId.toBase64UrlString())),
                    StaffCredential.class);
            return credential == null ? null : record(credential);
        }

        @Override
        public List<CredentialRecord> findByUserId(Bytes userId) {
            return mongoTemplate
                    .find(
                            Query.query(Criteria.where("userHandle").is(userId.toBase64UrlString())),
                            StaffCredential.class)
                    .stream()
                    .map(Credentials::record)
                    .toList();
        }

        private static CredentialRecord record(StaffCredential credential) {
            Set<AuthenticatorTransport> transports = credential.getTransports() == null
                    ? Set.of()
                    : credential.getTransports().stream()
                            .map(AuthenticatorTransport::valueOf)
                            .collect(Collectors.toSet());
            return ImmutableCredentialRecord.builder()
                    .credentialType(PublicKeyCredentialType.PUBLIC_KEY)
                    .credentialId(Bytes.fromBase64(credential.getCredentialId()))
                    .userEntityUserId(Bytes.fromBase64(credential.getUserHandle()))
                    .publicKey(ImmutablePublicKeyCose.fromBase64(credential.getPublicKey()))
                    .signatureCount(credential.getSignatureCount())
                    .uvInitialized(credential.isUvInitialized())
                    .backupEligible(credential.isBackupEligible())
                    .backupState(credential.isBackupState())
                    .transports(transports)
                    .attestationObject(
                            credential.getAttestationObject() == null
                                    ? null
                                    : Bytes.fromBase64(credential.getAttestationObject()))
                    .attestationClientDataJSON(
                            credential.getAttestationClientDataJson() == null
                                    ? null
                                    : Bytes.fromBase64(credential.getAttestationClientDataJson()))
                    .label(credential.getLabel())
                    .created(credential.getCreatedAt())
                    .lastUsed(credential.getLastUsedAt())
                    .build();
        }

        private static String base64(Bytes bytes) {
            return bytes == null ? null : bytes.toBase64UrlString();
        }

        private static String label(String label) {
            if (label == null || label.isBlank()) {
                return "Passkey";
            }
            String trimmed = label.trim();
            return trimmed.length() > 60 ? trimmed.substring(0, 60) : trimmed;
        }
    }
}
