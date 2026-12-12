package com.bjjeire.api.staff;

import com.bjjeire.api.common.StaffAccess;
import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** What a valid staff token becomes: the token, the current role's authorities, and the current access. */
public class StaffAuthentication extends JwtAuthenticationToken implements StaffAccess.Holder {
    private static final long serialVersionUID = 1L;

    private final transient StaffAccess access;

    public StaffAuthentication(Jwt jwt, Collection<? extends GrantedAuthority> authorities, StaffAccess access) {
        super(jwt, authorities, jwt.getSubject());
        this.access = access;
    }

    @Override
    public StaffAccess staffAccess() {
        return access;
    }
}
