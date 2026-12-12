package com.bjjeire.api.config;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * Maps a validated athlete token to authorities (ADR-0012, ADR-0023).
 *
 * <p>A token from the account issuer is granted {@link #ACCOUNT_AUTHORITY} when it carries the account scope, and
 * nothing else. Its scopes and roles are never turned into authorities, so a member of the public cannot obtain a staff
 * right by naming a scope or role in their own tenant (#9133). Any other token is granted nothing: staff tokens are
 * mapped by the staff issuer ({@code staff.StaffTokenAuthentication}), and Microsoft work tokens are no longer accepted
 * (spec 007 slice 5).
 */
public final class IssuerAwareAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {
    /** Role name, for {@code hasRole}. */
    public static final String ACCOUNT_ROLE = "ACCOUNT";

    /** Authority granted to a signed-in competitor. */
    public static final String ACCOUNT_AUTHORITY = "ROLE_" + ACCOUNT_ROLE;

    private final JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();
    private final Set<String> accountIssuers;
    private final String accountScopeAuthority;

    public IssuerAwareAuthoritiesConverter(String accountIssuer, String accountScope) {
        this(accountIssuer == null ? Set.of() : Set.of(accountIssuer), accountScope);
    }

    /**
     * @param accountIssuers every issuer whose tokens are competitors: the account tenant, and where local sign-in is
     *     on, {@link LocalSignInTokens#ACCOUNT_ISSUER} (ADR-0014)
     * @param accountScope scope an account token must carry
     */
    public IssuerAwareAuthoritiesConverter(Set<String> accountIssuers, String accountScope) {
        this.accountIssuers = accountIssuers.stream()
                .map(String::trim)
                .filter(issuer -> !issuer.isEmpty())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        this.accountScopeAuthority = "SCOPE_" + accountScope;
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        if (!isAccountToken(jwt)) {
            return List.of();
        }
        boolean hasAccountScope = scopes.convert(jwt).stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(accountScopeAuthority::equals);
        return hasAccountScope ? List.of(new SimpleGrantedAuthority(ACCOUNT_AUTHORITY)) : List.of();
    }

    private boolean isAccountToken(Jwt jwt) {
        String issuer = jwt.getClaimAsString(JwtClaimNames.ISS);
        return issuer != null && accountIssuers.contains(issuer);
    }
}
