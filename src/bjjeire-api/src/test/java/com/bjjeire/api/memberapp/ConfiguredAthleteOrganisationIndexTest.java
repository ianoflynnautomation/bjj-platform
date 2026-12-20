package com.bjjeire.api.memberapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.config.ControlPlaneProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The control-plane read the phone's organisation list uses ({@code #9271}). */
class ConfiguredAthleteOrganisationIndexTest {
    @AfterEach
    void clearAthlete() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReadTheAthletesOrganisationsAndMapEachSlug() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/platform/v1/me/organisations", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            path.set(exchange.getRequestURI().getPath());
            byte[] body = """
                    [{"slug":"northside","name":"Northside","region":"eu","url":"https://northside.example","kinds":["member"]},
                     {"slug":" ","name":"Blank","region":"eu","url":"https://blank.example","kinds":[]}]
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            assertThat(index(server).organisations("aoife")).isEmpty();
            assertThat(path.get()).isNull();

            signIn("athlete-token");
            List<AthleteOrganisation> found = index(server).organisations("aoife");

            assertThat(path.get()).isEqualTo("/platform/v1/me/organisations");
            assertThat(authorization.get()).isEqualTo("Bearer athlete-token");
            assertThat(found)
                    .containsExactly(
                            new AthleteOrganisation("northside", "Northside", "https://northside.example", ""));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldListNothingWhenTheControlPlaneIsUnconfigured() {
        signIn("athlete-token");
        assertThat(new ConfiguredAthleteOrganisationIndex(new ControlPlaneProperties("")).organisations("aoife"))
                .isEmpty();
        assertThat(new ConfiguredAthleteOrganisationIndex(new ControlPlaneProperties("  ")).organisations("aoife"))
                .isEmpty();
    }

    @Test
    void shouldListNothingWhenTheControlPlaneRefuses() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/platform/v1/me/organisations", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            signIn("athlete-token");
            assertThat(index(server).organisations("aoife")).isEmpty();
        } finally {
            server.stop(0);
        }
    }

    private static ConfiguredAthleteOrganisationIndex index(HttpServer server) {
        int port = server.getAddress().getPort();
        return new ConfiguredAthleteOrganisationIndex(new ControlPlaneProperties("http://127.0.0.1:" + port));
    }

    private static void signIn(String token) {
        Jwt jwt =
                Jwt.withTokenValue(token).header("alg", "none").subject("aoife").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
