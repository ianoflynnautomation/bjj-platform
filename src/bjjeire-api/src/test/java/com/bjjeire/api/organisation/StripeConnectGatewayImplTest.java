package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.bjjeire.api.organisation.StripeConnectGateway.ConnectGatewayException;
import com.stripe.StripeClient;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What the gateway sends to Stripe, and how it reads a refusal, against a local stand-in for Stripe's API (#9120). */
@Tag("#9120")
class StripeConnectGatewayImplTest {
    private record Seen(String method, String path, String idempotencyKey, String body) {}

    private final List<Seen> requests = new CopyOnWriteArrayList<>();
    private HttpServer stripe;
    private int status = 200;
    private String answer = "{\"id\":\"acct_v2\",\"object\":\"v2.core.account\"}";
    private StripeConnectGatewayImpl gateway;

    @BeforeEach
    void startStripe() throws IOException {
        stripe = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        stripe.createContext("/", exchange -> {
            requests.add(new Seen(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("Idempotency-Key"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        stripe.start();
        gateway = new StripeConnectGatewayImpl(StripeClient.builder()
                .setApiKey("sk_test_local")
                .setApiBase("http://" + stripe.getAddress().getHostString() + ":"
                        + stripe.getAddress().getPort())
                .setMaxNetworkRetries(0)
                .build());
    }

    @AfterEach
    void stopStripe() {
        stripe.stop(0);
    }

    @Test
    void shouldCreateAMerchantAccountThroughAccountsV2() {
        assertThat(gateway.createAccount("IE", "desk@example.test", "key-1")).isEqualTo("acct_v2");

        Seen sent = requests.getFirst();
        assertThat(sent.method()).isEqualTo("POST");
        assertThat(sent.path()).isEqualTo("/v2/core/accounts");
        assertThat(sent.idempotencyKey()).isEqualTo("key-1");
        JsonNode body = JsonMapper.shared().readTree(sent.body());
        assertThat(body.at("/contact_email").asString()).isEqualTo("desk@example.test");
        assertThat(body.at("/identity/country").asString()).isEqualTo("IE");
        assertThat(body.at("/dashboard").asString()).isEqualTo("full");
        assertThat(body.at("/defaults/responsibilities/fees_collector").asString())
                .isEqualTo("stripe");
        assertThat(body.at("/defaults/responsibilities/losses_collector").asString())
                .isEqualTo("stripe");
        assertThat(body.at("/configuration/merchant/capabilities/card_payments/requested")
                        .asBoolean())
                .isTrue();
    }

    @ParameterizedTest
    @CsvSource({"400,true", "401,true", "403,true", "409,false", "429,false", "500,false"})
    void shouldTellARefusalFromAnAnswerWorthRetrying(int code, boolean refused) {
        status = code;
        answer = "{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"No\"}}";

        ConnectGatewayException failed =
                catchThrowableOfType(ConnectGatewayException.class, () -> gateway.createAccount("IE", null, "key-1"));

        assertThat(failed.refused()).isEqualTo(refused);
    }

    @Test
    void shouldNotCallAnUnreachableStripeARefusal() {
        stripe.stop(0);

        ConnectGatewayException failed =
                catchThrowableOfType(ConnectGatewayException.class, () -> gateway.createAccount("IE", null, "key-1"));

        assertThat(failed.refused()).isFalse();
    }
}
