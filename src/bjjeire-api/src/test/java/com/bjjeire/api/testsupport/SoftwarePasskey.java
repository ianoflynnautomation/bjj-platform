package com.bjjeire.api.testsupport;

import com.webauthn4j.data.AuthenticatorAssertionResponse;
import com.webauthn4j.data.AuthenticatorAttestationResponse;
import com.webauthn4j.data.AuthenticatorSelectionCriteria;
import com.webauthn4j.data.PublicKeyCredential;
import com.webauthn4j.data.PublicKeyCredentialCreationOptions;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialRequestOptions;
import com.webauthn4j.data.PublicKeyCredentialRpEntity;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.PublicKeyCredentialUserEntity;
import com.webauthn4j.data.ResidentKeyRequirement;
import com.webauthn4j.data.UserVerificationRequirement;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.test.authenticator.webauthn.NoneAttestationAuthenticator;
import com.webauthn4j.test.authenticator.webauthn.WebAuthnAuthenticatorAdaptor;
import com.webauthn4j.test.client.ClientPlatform;
import java.util.Base64;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A software passkey on a browser at the organisation's public URL (spec 007 FR-003). It reads the options the API
 * sends in their WebAuthn JSON form and answers in that form, as {@code navigator.credentials} would. One instance is
 * one device: it keeps the passkeys it creates.
 */
public final class SoftwarePasskey {
    /** Must match {@code bjj-platform.organisation.public-url}. */
    public static final String ORIGIN = "http://localhost:5173";

    private static final Base64.Decoder DECODE = Base64.getUrlDecoder();
    private static final Base64.Encoder ENCODE = Base64.getUrlEncoder().withoutPadding();

    private final ClientPlatform platform;
    private final JsonMapper json = JsonMapper.builder().build();

    public SoftwarePasskey() {
        this(ORIGIN);
    }

    /** A device on another site: its answers name that origin. */
    public SoftwarePasskey(String origin) {
        platform = new ClientPlatform(
                Origin.create(origin), new WebAuthnAuthenticatorAdaptor(new NoneAttestationAuthenticator()));
    }

    /** Answers registration options ({@code publicKey} of the API's response) with a new passkey. */
    public JsonNode create(JsonNode options) {
        JsonNode user = options.at("/user");
        PublicKeyCredentialCreationOptions creation = new PublicKeyCredentialCreationOptions(
                new PublicKeyCredentialRpEntity(
                        options.at("/rp/id").asString(), options.at("/rp/name").asString()),
                new PublicKeyCredentialUserEntity(
                        DECODE.decode(user.at("/id").asString()),
                        user.at("/name").asString(),
                        user.at("/displayName").asString()),
                new DefaultChallenge(DECODE.decode(options.at("/challenge").asString())),
                List.of(new PublicKeyCredentialParameters(
                        PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256)),
                null,
                List.of(),
                new AuthenticatorSelectionCriteria(
                        null, ResidentKeyRequirement.REQUIRED, UserVerificationRequirement.PREFERRED),
                null,
                null);
        PublicKeyCredential<AuthenticatorAttestationResponse, ?> credential = platform.create(creation);
        ObjectNode answer = credential(credential.getRawId());
        ObjectNode response = answer.putObject("response");
        response.put(
                "clientDataJSON", ENCODE.encodeToString(credential.getResponse().getClientDataJSON()));
        response.put(
                "attestationObject",
                ENCODE.encodeToString(credential.getResponse().getAttestationObject()));
        response.putArray("transports");
        return answer;
    }

    /** Answers sign-in options with a passkey this device holds for the relying party. */
    public JsonNode get(JsonNode options) {
        PublicKeyCredentialRequestOptions request = new PublicKeyCredentialRequestOptions(
                new DefaultChallenge(DECODE.decode(options.at("/challenge").asString())),
                null,
                options.at("/rpId").asString(),
                List.of(),
                UserVerificationRequirement.PREFERRED,
                null);
        PublicKeyCredential<AuthenticatorAssertionResponse, ?> credential = platform.get(request);
        ObjectNode answer = credential(credential.getRawId());
        ObjectNode response = answer.putObject("response");
        AuthenticatorAssertionResponse assertion = credential.getResponse();
        response.put("clientDataJSON", ENCODE.encodeToString(assertion.getClientDataJSON()));
        response.put("authenticatorData", ENCODE.encodeToString(assertion.getAuthenticatorData()));
        response.put("signature", ENCODE.encodeToString(assertion.getSignature()));
        if (assertion.getUserHandle() != null) {
            response.put("userHandle", ENCODE.encodeToString(assertion.getUserHandle()));
        }
        return answer;
    }

    private ObjectNode credential(byte[] rawId) {
        ObjectNode answer = json.createObjectNode();
        String id = ENCODE.encodeToString(rawId);
        answer.put("id", id);
        answer.put("rawId", id);
        answer.put("type", "public-key");
        answer.putObject("clientExtensionResults");
        return answer;
    }
}
