package com.bjjeire.api.config;

import com.bjjeire.api.attendance.KioskTokenAuthentication;
import com.bjjeire.api.attendance.KioskTokens;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.staff.StaffTokenAuthentication;
import com.bjjeire.api.staff.StaffTokens;
import com.bjjeire.api.staff.SupportRequestAudit;
import com.bjjeire.api.web.AccountFeatureGateFilter;
import com.bjjeire.api.web.CompetitionFeatureGateFilter;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.MerchFeatureGateFilter;
import com.bjjeire.api.web.OrganisationFeatureGate;
import com.bjjeire.api.web.OrganisationFeatureGateFilter;
import com.bjjeire.api.web.OrganisationFeatureGates;
import com.nimbusds.jwt.JWTParser;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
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
            ObjectProvider<JwtDecoder> fallbackJwtDecoder,
            StaffTokens staffTokens,
            StaffTokenAuthentication staffAuthentication,
            KioskTokenAuthentication kioskAuthentication,
            AuditRecorder auditRecorder,
            FeatureFlagService featureFlags,
            ObjectMapper objectMapper,
            Clock clock,
            Environment environment,
            RevokedAccounts revokedAccounts)
            throws Exception {
        BjjEireProperties.LocalSignIn localSignIn = properties.localSignIn();
        // Fail startup rather than sign anyone in without a passkey outside local development (ADR-0014).
        LocalSignInTokens.requireSafe(localSignIn, environment);
        // Fail startup rather than refuse every account sign-in (ADR-0019).
        AccountIssuerGuard.requireConfigured(properties.accountAuth(), properties.featureFlags(), environment);
        OrganisationSettingsGuard.requireConfigured(properties.organisation(), environment);
        Set<String> accountIssuers = accountIssuers(properties);
        JwtDecoder routingDecoder = bearerDecoder(
                properties,
                fallbackJwtDecoder.getIfAvailable(() -> SecurityConfig::refuse),
                staffTokens.issuer(),
                organisationDecoder(staffAuthentication, kioskAuthentication),
                featureFlags,
                clock,
                revokedAccounts);
        // A competitor is a principal from the account tenant holding the account role.
        AuthorizationManager<RequestAuthorizationContext> accountHolder = (authentication, context) -> {
            Authentication current = authentication.get();
            boolean competitor = current != null
                    && isAccountPrincipal(current, accountIssuers)
                    && current.getAuthorities().stream()
                            .anyMatch(authority ->
                                    IssuerAwareAuthoritiesConverter.ACCOUNT_AUTHORITY.equals(authority.getAuthority()));
            return new AuthorizationDecision(competitor);
        };
        addOrganisationFeatureGates(http, featureFlags, objectMapper);
        return http.cors(cors -> {})
                // Ahead of authentication: a switched-off feature answers 404, not 401 (ADR-0013).
                .addFilterBefore(
                        new CompetitionFeatureGateFilter(featureFlags, objectMapper),
                        BearerTokenAuthenticationFilter.class)
                .addFilterBefore(
                        new MerchFeatureGateFilter(featureFlags, objectMapper), BearerTokenAuthenticationFilter.class)
                .addFilterBefore(
                        new AccountFeatureGateFilter(featureFlags, objectMapper), BearerTokenAuthenticationFilter.class)
                // After authentication and before authorization: a refused request under support access is recorded
                // too.
                .addFilterAfter(new SupportRequestAudit(auditRecorder), BearerTokenAuthenticationFilter.class)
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
                    staffRules(authorize);
                    accountAndCompetitionRules(authorize, accountHolder);
                    merchRules(authorize, guestOrAccountHolder(accountHolder));
                    organisationRules(authorize);
                    gymRules(authorize, accountHolder);
                    attendanceRules(authorize, accountHolder);
                    beltRules(authorize, accountHolder);
                    billingRules(authorize, accountHolder, guestOrAccountHolder(accountHolder));
                    bookingRules(authorize, accountHolder);
                    posRules(authorize);
                    dashboardRules(authorize);
                    reportRules(authorize);
                    forecastRules(authorize);
                    memberInsightsRules(authorize, accountHolder);
                    memberAppRules(authorize, accountHolder);
                    // Last: anything not named above is the owner's (FR-001a: anything not listed is refused).
                    authorize.anyRequest().hasAuthority(StaffRole.OWNER.authority());
                })
                .oauth2ResourceServer(oauth2 -> oauth2.authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers)
                        .jwt(jwt -> jwt.decoder(routingDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }

    /** Members, plans and the timetable (spec 010 slice S2). Admin rules come before the public reads. */
    private static void gymRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        authorize
                .requestMatchers(HttpMethod.POST, ApiRoutes.MEMBER + "/admin/*/payment")
                .access(may(StaffPermission.PAYMENT_RECORD))
                .requestMatchers(HttpMethod.GET, ApiRoutes.MEMBER + "/admin", ApiRoutes.MEMBER + "/admin/**")
                .access(may(StaffPermission.MEMBER_VIEW))
                .requestMatchers(HttpMethod.HEAD, ApiRoutes.MEMBER + "/admin", ApiRoutes.MEMBER + "/admin/**")
                .access(may(StaffPermission.MEMBER_VIEW))
                .requestMatchers(ApiRoutes.MEMBER + "/admin", ApiRoutes.MEMBER + "/admin/**")
                .access(may(StaffPermission.MEMBER_MANAGE))
                .requestMatchers(ApiRoutes.MEMBERSHIP_PLAN + "/admin", ApiRoutes.MEMBERSHIP_PLAN + "/admin/**")
                .access(may(StaffPermission.PLAN_MANAGE))
                .requestMatchers(HttpMethod.GET, ApiRoutes.MEMBERSHIP_PLAN, ApiRoutes.MEMBERSHIP_PLAN + "/**")
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, ApiRoutes.MEMBERSHIP_PLAN, ApiRoutes.MEMBERSHIP_PLAN + "/**")
                .permitAll()
                .requestMatchers(ApiRoutes.MEMBERSHIP + "/admin", ApiRoutes.MEMBERSHIP + "/admin/**")
                .access(may(StaffPermission.MEMBER_MANAGE))
                .requestMatchers(ApiRoutes.TIMETABLE + "/admin", ApiRoutes.TIMETABLE + "/admin/**")
                .access(may(StaffPermission.TIMETABLE_MANAGE))
                .requestMatchers(HttpMethod.GET, ApiRoutes.TIMETABLE, ApiRoutes.TIMETABLE + "/**")
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, ApiRoutes.TIMETABLE, ApiRoutes.TIMETABLE + "/**")
                .permitAll()
                .requestMatchers(ApiRoutes.ME_MEMBERSHIP, ApiRoutes.ME_FAMILY)
                .access(accountHolder);
    }

    /** Check-in, the tablet, and the access log (spec 010 slice S3). Specific routes come before the wider ones. */
    private static void attendanceRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        String kiosk = ApiRoutes.ATTENDANCE + "/kiosk";
        String admin = ApiRoutes.ATTENDANCE + "/admin";
        String accessAdmin = ApiRoutes.ACCESS + "/admin";
        authorize
                .requestMatchers(HttpMethod.POST, kiosk + "/pair")
                .access(ownerOrManager())
                .requestMatchers(kiosk, kiosk + "/**")
                .hasAuthority(KioskTokenAuthentication.AUTHORITY)
                .requestMatchers(HttpMethod.POST, admin + "/roll-call")
                .access(may(StaffPermission.ATTENDANCE_RECORD))
                .requestMatchers(HttpMethod.POST, admin + "/*/override")
                .access(may(StaffPermission.ATTENDANCE_RECORD))
                .requestMatchers(HttpMethod.POST, admin + "/point/*/revoke")
                .access(ownerOrManager())
                .requestMatchers(HttpMethod.GET, admin, admin + "/**")
                .access(may(StaffPermission.ATTENDANCE_RECORD))
                .requestMatchers(HttpMethod.POST, ApiRoutes.ME_CHECK_IN)
                .access(accountHolder)
                .requestMatchers(HttpMethod.GET, ApiRoutes.ME_CHECK_IN)
                .access(accountHolder)
                .requestMatchers(HttpMethod.PUT, accessAdmin + "/settings")
                .hasAuthority(StaffRole.OWNER.authority())
                .requestMatchers(HttpMethod.GET, accessAdmin + "/log", accessAdmin + "/settings")
                .access(ownerOrManager());
    }

    /**
     * Belts (spec 010 slice S4). Promotions and sign-offs are a coach's, a member's ranks every staff role's, other
     * reads the promoting roles', and every other belt write the owner's. Specific routes come before the wider ones.
     */
    private static void beltRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        String admin = ApiRoutes.BELT + "/admin";
        authorize
                .requestMatchers(HttpMethod.POST, admin + "/promotion", admin + "/sign-off")
                .access(may(StaffPermission.BELT_PROMOTE))
                .requestMatchers(HttpMethod.GET, admin + "/member/**")
                .access(may(StaffPermission.MEMBER_VIEW))
                .requestMatchers(HttpMethod.HEAD, admin + "/member/**")
                .access(may(StaffPermission.MEMBER_VIEW))
                .requestMatchers(HttpMethod.GET, admin, admin + "/**")
                .access(may(StaffPermission.BELT_PROMOTE))
                .requestMatchers(HttpMethod.HEAD, admin, admin + "/**")
                .access(may(StaffPermission.BELT_PROMOTE))
                .requestMatchers(admin, admin + "/**")
                .access(may(StaffPermission.BELT_SETUP))
                .requestMatchers(HttpMethod.GET, ApiRoutes.ME_PROGRESS)
                .access(accountHolder);
    }

    /**
     * Gym billing (spec 010 slice S6, ADR-0033). Joining is a public write, by a guest or a signed-in athlete. A
     * member's history needs {@code MONEY_FIGURES}, a refund {@code REFUND}, discounts {@code PLAN_MANAGE}, and the
     * location's billing rules the owner. Specific routes come before the wider ones.
     */
    private static void billingRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder,
            AuthorizationManager<RequestAuthorizationContext> guestOrAccountHolder) {
        String admin = ApiRoutes.BILLING + "/admin";
        authorize
                .requestMatchers(HttpMethod.POST, ApiRoutes.JOIN)
                .access(guestOrAccountHolder)
                .requestMatchers(ApiRoutes.ME_BILLING, ApiRoutes.ME_BILLING + "/**")
                .access(accountHolder)
                .requestMatchers(admin + "/member/**")
                .access(may(StaffPermission.MONEY_FIGURES))
                .requestMatchers(HttpMethod.POST, admin + "/payment/*/refund")
                .access(may(StaffPermission.REFUND))
                .requestMatchers(admin + "/discount", admin + "/discount/**", admin + "/membership/*/discount")
                .access(may(StaffPermission.PLAN_MANAGE))
                .requestMatchers(admin + "/settings/**")
                .hasAuthority(StaffRole.OWNER.authority());
    }

    /**
     * Booking (spec 010 slice S7). Trials are a public write and the bookable week a public read. A member's bookings
     * take an account token. The rules are an owner's or a manager's; private-lesson slots also a coach's, whose own
     * slots only the service lets them change. Every other booking route is {@code BOOKING_MANAGE}'s.
     */
    private static void bookingRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        String admin = ApiRoutes.BOOKING + "/admin";
        authorize
                .requestMatchers(HttpMethod.GET, ApiRoutes.TRIAL)
                .permitAll()
                .requestMatchers(HttpMethod.HEAD, ApiRoutes.TRIAL)
                .permitAll()
                .requestMatchers(HttpMethod.POST, ApiRoutes.TRIAL)
                .permitAll()
                .requestMatchers(ApiRoutes.ME_BOOKING, ApiRoutes.ME_BOOKING + "/**")
                .access(accountHolder)
                .requestMatchers(admin + "/rules/**")
                .access(ownerOrManager())
                .requestMatchers(admin + "/private-slot", admin + "/private-slot/**")
                .access(AuthorityAuthorizationManager.hasAnyAuthority(
                        StaffRole.OWNER.authority(), StaffRole.MANAGER.authority(), StaffRole.COACH.authority()))
                .requestMatchers(admin, admin + "/**")
                .access(may(StaffPermission.BOOKING_MANAGE));
    }

    /**
     * Point of sale (spec 010 slice S9). The till day is {@code TILL_CLOSE}'s; items and readers an owner's or a
     * manager's; reading the catalogue and every sale route {@code POS_SELL}'s. Specific routes come first.
     */
    private static void posRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        String admin = ApiRoutes.POS + "/admin";
        authorize
                .requestMatchers(admin + "/till-day", admin + "/till-day/**")
                .access(may(StaffPermission.TILL_CLOSE))
                .requestMatchers(admin + "/item", admin + "/item/**", admin + "/reader", admin + "/reader/**")
                .access(ownerOrManager())
                .requestMatchers(admin, admin + "/**")
                .access(may(StaffPermission.POS_SELL));
    }

    /**
     * The today screen (spec 010 slice S5): every staff role reads it. The service refuses money figures to roles
     * without {@code MONEY_FIGURES}, and other locations through the location guard.
     */
    private static void dashboardRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        String admin = ApiRoutes.DASHBOARD + "/admin";
        authorize
                .requestMatchers(HttpMethod.GET, admin, admin + "/**")
                .access(may(StaffPermission.DASHBOARD_VIEW))
                .requestMatchers(HttpMethod.HEAD, admin, admin + "/**")
                .access(may(StaffPermission.DASHBOARD_VIEW));
    }

    /**
     * Reports and attendance analytics (spec 010 slice S10): an owner or a manager. The service refuses revenue to
     * roles without {@code MONEY_FIGURES}, and other locations through the location guard.
     */
    private static void reportRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        String report = ApiRoutes.REPORT + "/admin";
        String analytics = ApiRoutes.ATTENDANCE_ANALYTICS + "/admin";
        authorize
                .requestMatchers(report, report + "/**", analytics, analytics + "/**")
                .access(may(StaffPermission.REPORT_VIEW));
    }

    /**
     * The revenue forecast and its what-ifs (spec 010 slice S11): an owner or a manager, the roles with
     * {@code MONEY_FIGURES}. Other locations are refused in the service.
     */
    private static void forecastRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        String admin = ApiRoutes.FORECAST + "/admin";
        authorize.requestMatchers(admin, admin + "/**").access(may(StaffPermission.MONEY_FIGURES));
    }

    /**
     * Member insights (spec 010 slice S12): the labels are {@code INSIGHTS_VIEW}'s (owner, manager, coach), never the
     * front desk's or the member's. A member reads and sets only their own opt-out, with an account token. Other
     * locations are refused in the service.
     */
    private static void memberInsightsRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        String admin = ApiRoutes.MEMBER_INSIGHTS + "/admin";
        authorize
                .requestMatchers(admin, admin + "/**")
                .access(may(StaffPermission.INSIGHTS_VIEW))
                .requestMatchers(ApiRoutes.ME_INSIGHTS_OPT_OUT)
                .access(accountHolder);
    }

    /**
     * The members' app (spec 010 slice S8). An account holder registers a phone, chooses notification kinds, and reads
     * the organisations that same athlete can open. Staff tokens are not accepted.
     */
    private static void memberAppRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        authorize
                .requestMatchers(
                        ApiRoutes.ME_PUSH,
                        ApiRoutes.ME_PUSH + "/**",
                        ApiRoutes.ME_ORGANISATIONS,
                        ApiRoutes.ME_NOTIFICATION_KINDS)
                .access(accountHolder);
    }

    /** An owner or a manager. A coach and the front desk are refused. */
    private static AuthorizationManager<RequestAuthorizationContext> ownerOrManager() {
        return AuthorityAuthorizationManager.hasAnyAuthority(
                StaffRole.OWNER.authority(), StaffRole.MANAGER.authority());
    }

    /**
     * Staff and kiosk tokens share an issuer. The audience, read before the signature is checked, picks the decoder.
     * The chosen decoder still validates the signature, the issuer and its own audience.
     */
    private static JwtDecoder organisationDecoder(StaffTokenAuthentication staff, KioskTokenAuthentication kiosk) {
        return token -> kioskAudience(token)
                ? kiosk.decoder().decode(token)
                : staff.decoder().decode(token);
    }

    private static boolean kioskAudience(String token) {
        try {
            List<String> audience = JWTParser.parse(token).getJWTClaimsSet().getAudience();
            return audience != null && audience.contains(KioskTokens.AUDIENCE);
        } catch (ParseException | RuntimeException unparseable) {
            return false;
        }
    }

    /** Grants a route family to the roles one permission lists (spec 007 FR-001a). */
    private static AuthorizationManager<RequestAuthorizationContext> may(StaffPermission permission) {
        return AuthorityAuthorizationManager.hasAnyAuthority(permission.authorities());
    }

    /**
     * Staff sign-in is public: it is how a token is obtained. The signed-in staff member's own routes take any staff
     * token. Support grants are an owner's own: an operator under support access cannot grant or end one (FR-006).
     */
    private static void staffRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        AuthorizationManager<RequestAuthorizationContext> ownerNotSupport =
                notUnderSupport(AuthorityAuthorizationManager.hasAuthority(StaffRole.OWNER.authority()));
        authorize
                .requestMatchers(
                        HttpMethod.POST,
                        ApiRoutes.STAFF_SESSION + "/link",
                        ApiRoutes.STAFF_SESSION + "/link/redeem",
                        ApiRoutes.STAFF_SESSION + "/passkey/options",
                        ApiRoutes.STAFF_SESSION + "/passkey",
                        ApiRoutes.STAFF_SESSION + "/refresh")
                .permitAll()
                .requestMatchers(HttpMethod.DELETE, ApiRoutes.STAFF_SESSION)
                .permitAll()
                .requestMatchers(ApiRoutes.STAFF_ME, ApiRoutes.STAFF_ME + "/**")
                .hasAuthority(StaffRole.STAFF_AUTHORITY)
                .requestMatchers(ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS, ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS + "/**")
                .access(ownerNotSupport)
                // An operator may read the staff list but not change it, so support access leaves no standing
                // login behind (FR-006).
                .requestMatchers(HttpMethod.GET, ApiRoutes.STAFF_ADMIN_LOGINS, ApiRoutes.STAFF_ADMIN_LOGINS + "/**")
                .access(may(StaffPermission.ORGANISATION_MANAGE))
                .requestMatchers(ApiRoutes.STAFF_ADMIN_LOGINS, ApiRoutes.STAFF_ADMIN_LOGINS + "/**")
                .access(notUnderSupport(may(StaffPermission.ORGANISATION_MANAGE)))
                .requestMatchers(ApiRoutes.STAFF_ADMIN, ApiRoutes.STAFF_ADMIN + "/**")
                .access(may(StaffPermission.ORGANISATION_MANAGE))
                .requestMatchers(ApiRoutes.FEATURE_ADMIN, ApiRoutes.FEATURE_ADMIN + "/**")
                .access(notUnderSupport(may(StaffPermission.ORGANISATION_MANAGE)));
    }

    /** Gym and Insights routes answer 404 while the feature is off everywhere, ahead of authentication (spec 010). */
    private static void addOrganisationFeatureGates(
            HttpSecurity http, FeatureFlagService featureFlags, ObjectMapper objectMapper) throws Exception {
        for (OrganisationFeatureGate gate : OrganisationFeatureGates.ALL) {
            http.addFilterBefore(
                    new OrganisationFeatureGateFilter(featureFlags, objectMapper, gate),
                    BearerTokenAuthenticationFilter.class);
        }
    }

    /** {@code allowed}, but never for an operator acting under a support grant (FR-006). */
    private static AuthorizationManager<RequestAuthorizationContext> notUnderSupport(
            AuthorizationManager<RequestAuthorizationContext> allowed) {
        return (authentication, context) -> {
            Authentication current = authentication.get();
            boolean underSupport = current != null
                    && current.getAuthorities().stream()
                            .anyMatch(authority -> StaffRole.SUPPORT_AUTHORITY.equals(authority.getAuthority()));
            return underSupport ? new AuthorizationDecision(false) : allowed.authorize(authentication, context);
        };
    }

    /**
     * The account (ADR-0019) and the competition feature (ADR-0012, ADR-0013), with each staff route family mapped to
     * its permission (spec 007 FR-001a). Order matters: the first match wins.
     */
    private static void accountAndCompetitionRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize,
            AuthorizationManager<RequestAuthorizationContext> accountHolder) {
        String competition = ApiRoutes.COMPETITION;
        authorize
                // Every method, so a method the route lacks answers 405, not 401. Only POST is mapped, and its
                // controller verifies the Stripe signature.
                .requestMatchers(ApiRoutes.STRIPE_WEBHOOK)
                .permitAll()
                // The owner's account tools (research R8), above the account holder's rule, which would otherwise
                // match /account/admin. Every method, so PUT and PATCH answer 405 to the owner (#7032).
                .requestMatchers(ApiRoutes.ACCOUNT + "/admin", ApiRoutes.ACCOUNT + "/admin/**")
                .access(may(StaffPermission.ORGANISATION_MANAGE))
                .requestMatchers(ApiRoutes.ACCOUNT + "/**", ApiRoutes.REGISTRATION + "/**")
                .access(accountHolder)
                // No method restriction on these: Spring MVC serves HEAD through the GET handler.
                .requestMatchers(competition + "/*/eligible-division")
                .access(accountHolder)
                .requestMatchers(competition + "/admin/summary")
                .access(may(StaffPermission.MONEY_FIGURES))
                .requestMatchers(competition + "/admin/registration")
                .access(may(StaffPermission.SIGN_UP_VIEW))
                .requestMatchers(competition + "/admin", competition + "/admin/**")
                .access(may(StaffPermission.COMPETITION_VIEW))
                .requestMatchers(HttpMethod.GET, competition + "/*/registration")
                .access(may(StaffPermission.SIGN_UP_VIEW))
                .requestMatchers(HttpMethod.HEAD, competition + "/*/registration")
                .access(may(StaffPermission.SIGN_UP_VIEW))
                .requestMatchers(competition + "/*/registration", competition + "/*/registration/**")
                .access(may(StaffPermission.SIGN_UP_MANAGE))
                .requestMatchers(competition + "/*/team-merge", competition + "/*/division/*/result")
                .access(may(StaffPermission.RESULT_RECORD))
                .requestMatchers(HttpMethod.GET, competition, competition + "/**")
                .permitAll()
                .requestMatchers(
                        competition,
                        competition + "/*",
                        competition + "/*/publish",
                        competition + "/*/finish",
                        competition + "/*/cancel")
                .access(may(StaffPermission.COMPETITION_EDIT));
    }

    /**
     * The organisation and its locations (spec 007 slice 4). Admin routes come first: a public {@code GET
     * /organisation/**} would otherwise make {@code /organisation/admin} public. A manager may list locations; the
     * service shows them their own.
     */
    private static void organisationRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize) {
        authorize
                // Stripe Connect events (spec 007 slice 6): every method, so a method the route lacks answers 405. The
                // webhook verifies Stripe's signature; the internal route checks the platform service token. Both
                // trust only the event id and fetch the event from Stripe.
                .requestMatchers(ApiRoutes.STRIPE_CONNECT_WEBHOOK, ApiRoutes.INTERNAL_STRIPE_EVENTS)
                .permitAll()
                .requestMatchers(HttpMethod.GET, ApiRoutes.ORGANISATION + "/admin/location")
                .access(may(StaffPermission.LOCATION_VIEW))
                .requestMatchers(ApiRoutes.ORGANISATION + "/admin", ApiRoutes.ORGANISATION + "/admin/**")
                .access(may(StaffPermission.ORGANISATION_MANAGE))
                .requestMatchers(HttpMethod.GET, ApiRoutes.ORGANISATION)
                .permitAll();
    }

    /**
     * Checkout takes no token (a guest) or an account token (ADR-0019, research R10). A token that is not valid never
     * gets here (401), and any other principal, such as a staff member's, is refused rather than treated as a guest.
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
            AuthorizationManager<RequestAuthorizationContext> guestOrAccountHolder) {
        String orderAdmin = ApiRoutes.ORDER + "/admin";
        authorize
                .requestMatchers(ApiRoutes.PRODUCT + "/admin", ApiRoutes.PRODUCT + "/admin/**")
                .access(may(StaffPermission.SHOP_MANAGE))
                .requestMatchers(orderAdmin + "/summary", orderAdmin + "/dashboard")
                .access(may(StaffPermission.MONEY_FIGURES))
                .requestMatchers(orderAdmin + "/settings")
                .access(may(StaffPermission.ORGANISATION_MANAGE))
                .requestMatchers(orderAdmin + "/*/refund")
                .access(may(StaffPermission.REFUND))
                .requestMatchers(orderAdmin + "/*/dispatch")
                .access(may(StaffPermission.ORDER_DISPATCH))
                .requestMatchers(HttpMethod.GET, orderAdmin)
                .access(may(StaffPermission.ORDER_VIEW))
                .requestMatchers(HttpMethod.HEAD, orderAdmin)
                .access(may(StaffPermission.ORDER_VIEW))
                .requestMatchers(orderAdmin, orderAdmin + "/**")
                .hasAuthority(StaffRole.OWNER.authority())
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
     * The issuers, one filter chain (ADR-0012, ADR-0024): the organisation's staff issuer, the athlete tenant, and the
     * local account issuer where local sign-in is on. Any other token goes to the fallback decoder, which refuses it in
     * production; the integration tests supply one that understands their competitor tokens. A deleted account's tokens
     * are refused before any rule sees them (research R11).
     */
    private static JwtDecoder bearerDecoder(
            BjjEireProperties properties,
            JwtDecoder fallback,
            String staffIssuer,
            JwtDecoder staff,
            FeatureFlagService featureFlags,
            Clock clock,
            RevokedAccounts revokedAccounts) {
        BjjEireProperties.AccountAuth accountAuth = properties.accountAuth();
        BjjEireProperties.LocalSignIn localSignIn = properties.localSignIn();
        boolean accountsEnabled = accountsEnabled(featureFlags);
        return new RevocationCheckingJwtDecoder(
                new RoutingJwtDecoder(
                        fallback,
                        accountJwtDecoder(accountAuth, clock),
                        accountsEnabled ? accountAuth.issuerUri() : "",
                        localSignIn.enabled() ? LocalSignInTokens.decoder(localSignIn.secret(), clock) : null,
                        staffIssuer,
                        staff),
                accountIssuers(properties),
                revokedAccounts);
    }

    /** The fallback where no other decoder is configured: no token from an unknown issuer is ever accepted. */
    private static Jwt refuse(String token) {
        throw new BadJwtException("This token's issuer is not trusted here.");
    }

    /**
     * The account serves competitions and merch: either on sends account tokens to the account tenant (#7001,
     * ADR-0019). With both off they go to the fallback decoder, which refuses their issuer.
     */
    static boolean accountsEnabled(FeatureFlagService featureFlags) {
        return featureFlags.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous())
                || featureFlags.isEnabled(FeatureFlag.MERCH, FeatureFlagContext.anonymous());
    }

    /**
     * Staff tokens become a staff caller with the login's current role (ADR-0024). Every other token gets the athlete
     * mapping, which grants an account token {@code ROLE_ACCOUNT} and anything else nothing (ADR-0012).
     */
    @Bean
    Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter(
            BjjEireProperties properties,
            StaffTokens staffTokens,
            StaffTokenAuthentication staffAuthentication,
            KioskTokenAuthentication kioskAuthentication) {
        BjjEireProperties.AccountAuth accountAuth = properties.accountAuth();
        JwtAuthenticationConverter athlete = new JwtAuthenticationConverter();
        athlete.setJwtGrantedAuthoritiesConverter(
                new IssuerAwareAuthoritiesConverter(accountIssuers(properties), accountAuth.scope()));
        String staffIssuer = staffTokens.issuer();
        return jwt -> {
            if (jwt.getAudience() != null && jwt.getAudience().contains(KioskTokens.AUDIENCE)) {
                return kioskAuthentication.convert(jwt);
            }
            return staffIssuer.equals(jwt.getClaimAsString(JwtClaimNames.ISS))
                    ? staffAuthentication.convert(jwt)
                    : athlete.convert(jwt);
        };
    }

    /**
     * Issuers whose tokens are competitors: the account tenant, plus the local account issuer where local sign-in is on
     * (ADR-0014).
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
