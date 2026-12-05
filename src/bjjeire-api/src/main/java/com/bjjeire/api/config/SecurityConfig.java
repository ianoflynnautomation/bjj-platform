package com.bjjeire.api.config;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.web.AccountFeatureGateFilter;
import com.bjjeire.api.web.CompetitionFeatureGateFilter;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.MerchFeatureGateFilter;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

@Profile("!seeder")
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private static final Duration ACCOUNT_DISCOVERY_BACKOFF = Duration.ofSeconds(30);

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter,
            SecurityProblemHandlers problemHandlers,
            BjjEireProperties properties,
            JwtDecoder workforceJwtDecoder,
            FeatureFlagService featureFlags,
            ObjectMapper objectMapper,
            Clock clock,
            Environment environment,
            RevokedAccounts revokedAccounts)
            throws Exception {
        BjjEireProperties.LocalSignIn localSignIn = properties.localSignIn();
        // Fail startup rather than issue organiser tokens outside local development (ADR-0014).
        LocalSignInTokens.requireSafe(localSignIn, environment);
        // Fail startup rather than refuse every account sign-in (ADR-0019).
        AccountIssuerGuard.requireConfigured(properties.accountAuth(), properties.featureFlags(), environment);
        OrganisationSettingsGuard.requireConfigured(properties.organisation(), environment);
        String writerAuthority = "SCOPE_" + properties.auth().writerScope();
        Set<String> accountIssuers = accountIssuers(properties);
        JwtDecoder routingDecoder =
                bearerDecoder(properties, workforceJwtDecoder, featureFlags, clock, revokedAccounts);
        // "Authenticated" has always meant a workforce account. A self-registered competitor does not inherit it.
        AuthorizationManager<RequestAuthorizationContext> workforceAccount = (authentication, context) -> {
            Authentication current = authentication.get();
            boolean workforce = current != null
                    && current.isAuthenticated()
                    && !(current instanceof AnonymousAuthenticationToken)
                    && !isAccountPrincipal(current, accountIssuers);
            return new AuthorizationDecision(workforce);
        };
        // A competitor is a principal from the account tenant holding the account role. A workforce
        // account with an app role of the same name is not one.
        AuthorizationManager<RequestAuthorizationContext> accountHolder = (authentication, context) -> {
            Authentication current = authentication.get();
            boolean competitor = current != null
                    && isAccountPrincipal(current, accountIssuers)
                    && current.getAuthorities().stream()
                            .anyMatch(authority ->
                                    IssuerAwareAuthoritiesConverter.ACCOUNT_AUTHORITY.equals(authority.getAuthority()));
            return new AuthorizationDecision(competitor);
        };
        return http.cors(cors -> {})
                // Ahead of authentication: a switched-off feature answers 404, not 401 (ADR-0013).
                .addFilterBefore(
                        new CompetitionFeatureGateFilter(featureFlags, objectMapper),
                        BearerTokenAuthenticationFilter.class)
                .addFilterBefore(
                        new MerchFeatureGateFilter(featureFlags, objectMapper), BearerTokenAuthenticationFilter.class)
                .addFilterBefore(
                        new AccountFeatureGateFilter(featureFlags, objectMapper), BearerTokenAuthenticationFilter.class)
                .csrf(csrf -> csrf.disable())
                .exceptionHandling(handling ->
                        handling.authenticationEntryPoint(problemHandlers).accessDeniedHandler(problemHandlers))
                .authorizeHttpRequests(authorize -> {
                    if (localSignIn.enabled()) {
                        authorize
                                .requestMatchers(
                                        HttpMethod.POST, ApiRoutes.LOCAL_SIGN_IN, ApiRoutes.LOCAL_ACCOUNT_SIGN_IN)
                                .permitAll();
                    }
                    authorize
                            .requestMatchers(
                                    ApiRoutes.FEATURE_FLAG + "/**",
                                    "/health",
                                    "/metrics",
                                    "/actuator/health/**",
                                    "/actuator/info",
                                    "/swagger-ui/**",
                                    "/v3/api-docs/**")
                            .permitAll()
                            .requestMatchers(HttpMethod.GET, ApiRoutes.DONATE + "/**")
                            .permitAll();
                    accountAndCompetitionRules(authorize, writerAuthority, accountHolder);
                    // Ahead of the writer-only catch-all below.
                    merchRules(authorize, writerAuthority, guestOrAccountHolder(accountHolder));
                    organisationRules(authorize, writerAuthority);
                    writerCatchAll(authorize, writerAuthority, workforceAccount);
                })
                .oauth2ResourceServer(oauth2 -> oauth2.authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers)
                        .jwt(jwt -> jwt.decoder(routingDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }

    /**
     * The account (ADR-0019) and the competition feature (ADR-0012, ADR-0013). Order matters: the first match wins, and
     * everything not named here falls through to the writer-only rules.
     */
    private static void accountAndCompetitionRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            String writerAuthority,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        authorize
                // Every method, so a method the route lacks answers 405, not 401. Only POST is mapped, and its
                // controller verifies the Stripe signature.
                .requestMatchers(ApiRoutes.STRIPE_WEBHOOK)
                .permitAll()
                // The organiser's account tools (research R8), above the account holder's rule, which would otherwise
                // match /account/admin. Every method, so PUT and PATCH answer 405 to the organiser (#7032).
                .requestMatchers(ApiRoutes.ACCOUNT + "/admin", ApiRoutes.ACCOUNT + "/admin/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(ApiRoutes.ACCOUNT + "/**", ApiRoutes.REGISTRATION + "/**")
                .access(accountHolder)
                // No method restriction on these: Spring MVC serves HEAD through the GET handler.
                .requestMatchers(ApiRoutes.COMPETITION + "/*/eligible-division")
                .access(accountHolder)
                .requestMatchers(
                        ApiRoutes.COMPETITION + "/admin",
                        ApiRoutes.COMPETITION + "/admin/**",
                        ApiRoutes.COMPETITION + "/*/registration",
                        ApiRoutes.COMPETITION + "/*/registration/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(HttpMethod.GET, ApiRoutes.COMPETITION, ApiRoutes.COMPETITION + "/**")
                .permitAll();
    }

    /**
     * The organisation and its locations. Admin routes need the writer scope and come first: a public {@code GET
     * /organisation/**} would otherwise make {@code /organisation/admin} public. The exact public read is open.
     */
    private static void organisationRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            String writerAuthority) {
        authorize
                .requestMatchers(ApiRoutes.ORGANISATION + "/admin", ApiRoutes.ORGANISATION + "/admin/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(HttpMethod.GET, ApiRoutes.ORGANISATION)
                .permitAll();
    }

    /**
     * Last: every write not named above needs the writer scope, and anything else a workforce account (constitution
     * principle V).
     */
    private static void writerCatchAll(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            String writerAuthority,
            AuthorizationManager<RequestAuthorizationContext> workforceAccount) {
        authorize
                .requestMatchers(HttpMethod.POST, "/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(HttpMethod.PUT, "/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(HttpMethod.PATCH, "/**")
                .hasAuthority(writerAuthority)
                .requestMatchers(HttpMethod.DELETE, "/**")
                .hasAuthority(writerAuthority)
                .anyRequest()
                .access(workforceAccount);
    }

    /**
     * Checkout takes no token (a guest) or an account token (ADR-0019, research R10). A token that is not valid never
     * gets here (401), and any other principal, such as the organiser's, is refused rather than treated as a guest.
     */
    private static AuthorizationManager<RequestAuthorizationContext> guestOrAccountHolder(
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        return (authentication, context) -> {
            Authentication current = authentication.get();
            if (current == null || current instanceof AnonymousAuthenticationToken || !current.isAuthenticated()) {
                return new AuthorizationDecision(true);
            }
            return accountHolder.authorize(authentication, context);
        };
    }

    /**
     * BJJ Éire merch (ADR-0016). The admin rules come first: the public patterns {@code /product/*} and
     * {@code /order/*} would otherwise match {@code /admin} and make the admin lists public. No method restriction on
     * them, so HEAD is covered too. Guests need no token to check out (spec {@code #6012}); an account holder may send
     * theirs (ADR-0019). An order is read only through the account ({@code /api/v1/account/orders}, under the account
     * rule) or by the admin; a GET on any other {@code /order/*} path is open only so it answers 404, not 401.
     */
    private static void merchRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            String writerAuthority,
            AuthorizationManager<RequestAuthorizationContext> guestOrAccountHolder) {
        authorize
                .requestMatchers(
                        ApiRoutes.PRODUCT + "/admin",
                        ApiRoutes.PRODUCT + "/admin/**",
                        ApiRoutes.ORDER + "/admin",
                        ApiRoutes.ORDER + "/admin/**")
                .hasAuthority(writerAuthority)
                // Every method, as for registration's webhook: its controller verifies the signature.
                .requestMatchers(ApiRoutes.ORDER_STRIPE_WEBHOOK)
                .permitAll()
                .requestMatchers(
                        HttpMethod.GET,
                        ApiRoutes.PRODUCT,
                        ApiRoutes.PRODUCT + "/*",
                        ApiRoutes.PRODUCT + "/photo/**",
                        ApiRoutes.ORDER + "/*")
                .permitAll()
                .requestMatchers(HttpMethod.POST, ApiRoutes.ORDER)
                .access(guestOrAccountHolder);
    }

    /**
     * Two issuers, one filter chain (ADR-0012). The JwtDecoder bean stays the workforce decoder, so Spring Boot's
     * configuration and the integration-test stub both keep working. A deleted account's tokens are refused before any
     * rule sees them (research R11).
     */
    private static JwtDecoder bearerDecoder(
            BjjEireProperties properties,
            JwtDecoder workforceJwtDecoder,
            FeatureFlagService featureFlags,
            Clock clock,
            RevokedAccounts revokedAccounts) {
        BjjEireProperties.AccountAuth accountAuth = properties.accountAuth();
        BjjEireProperties.LocalSignIn localSignIn = properties.localSignIn();
        boolean accountsEnabled = accountsEnabled(featureFlags);
        return new RevocationCheckingJwtDecoder(
                routingDecoder(
                        workforceJwtDecoder,
                        accountJwtDecoder(accountAuth, clock),
                        accountAuth,
                        accountsEnabled,
                        localSignIn.enabled() ? LocalSignInTokens.decoder(localSignIn.secret(), clock) : null),
                accountIssuers(properties),
                revokedAccounts);
    }

    /**
     * The account serves competitions and merch: either on sends account tokens to the account tenant (#7001,
     * ADR-0019). With both off they go to the workforce decoder, which refuses their issuer.
     */
    static boolean accountsEnabled(FeatureFlagService featureFlags) {
        return featureFlags.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous())
                || featureFlags.isEnabled(FeatureFlag.MERCH, FeatureFlagContext.anonymous());
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter(BjjEireProperties properties) {
        BjjEireProperties.AccountAuth accountAuth = properties.accountAuth();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(
                new IssuerAwareAuthoritiesConverter(accountIssuers(properties), accountAuth.scope()));
        return converter;
    }

    /**
     * Issuers whose tokens are competitors: the account tenant, plus the local account issuer where local sign-in is on
     * (ADR-0014). Every other issuer keeps the workforce mapping.
     */
    static Set<String> accountIssuers(BjjEireProperties properties) {
        Set<String> issuers = new HashSet<>();
        if (!properties.accountAuth().issuerUri().isEmpty()) {
            issuers.add(properties.accountAuth().issuerUri());
        }
        if (properties.localSignIn().enabled()) {
            issuers.add(LocalSignInTokens.ACCOUNT_ISSUER);
        }
        return Set.copyOf(issuers);
    }

    /**
     * Chooses between the two decoders. With both features that use accounts off, no token is ever sent to the account
     * tenant: the workforce decoder sees it and rejects its issuer.
     */
    static JwtDecoder routingDecoder(
            JwtDecoder workforce,
            JwtDecoder competitor,
            BjjEireProperties.AccountAuth accountAuth,
            boolean accountsEnabled) {
        return routingDecoder(workforce, competitor, accountAuth, accountsEnabled, null);
    }

    /** As above, plus the local sign-in decoder where local sign-in is on, or null (ADR-0014). */
    static JwtDecoder routingDecoder(
            JwtDecoder workforce,
            JwtDecoder competitor,
            BjjEireProperties.AccountAuth accountAuth,
            boolean accountsEnabled,
            JwtDecoder local) {
        return new RoutingJwtDecoder(workforce, competitor, accountsEnabled ? accountAuth.issuerUri() : "", local);
    }

    /**
     * Builds the decoder for account tokens. Discovery is deferred to the first account token, so a tenant that is
     * unreachable, or still the placeholder, cannot stop the API from starting, and a failed discovery is not repeated
     * for {@link #ACCOUNT_DISCOVERY_BACKOFF}.
     */
    private static JwtDecoder accountJwtDecoder(BjjEireProperties.AccountAuth accountAuth, Clock clock) {
        return new BackoffJwtDecoder(
                () -> {
                    NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(accountAuth.issuerUri());
                    decoder.setJwtValidator(accountTokenValidator(accountAuth));
                    return decoder;
                },
                ACCOUNT_DISCOVERY_BACKOFF,
                clock);
    }

    /**
     * What an account token must satisfy besides its signature: issued by the account tenant, not expired, and meant
     * for this API. With no audience configured every token is rejected.
     */
    static OAuth2TokenValidator<Jwt> accountTokenValidator(BjjEireProperties.AccountAuth accountAuth) {
        List<String> audiences = accountAuth.audiences();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<Collection<String>>(
                JwtClaimNames.AUD, values -> values != null && values.stream().anyMatch(audiences::contains));
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(accountAuth.issuerUri()), audience);
    }

    private static boolean isAccountPrincipal(Authentication authentication, Set<String> accountIssuers) {
        return authentication.getPrincipal() instanceof Jwt jwt
                && jwt.getClaimAsString(JwtClaimNames.ISS) != null
                && accountIssuers.contains(jwt.getClaimAsString(JwtClaimNames.ISS));
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(BjjEireProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.cors().allowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "HEAD", "OPTIONS", "POST", "PUT", "DELETE"));
        // No order key header any more: an order is read only through the account (ADR-0019, FR-014).
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setExposedHeaders(
                List.of("X-RateLimit-Limit", "X-RateLimit-Remaining", "X-RateLimit-Reset", "Retry-After"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
