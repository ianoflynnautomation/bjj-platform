package com.bjjeire.api.staff;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.StaffAccess;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Records every request an operator makes under a support grant, allowed or not (spec 007 FR-006, #9106). Runs after
 * the bearer token is authenticated. The entry's entity type is the method and path; the query string is left out.
 */
public class SupportRequestAudit extends OncePerRequestFilter {
    private static final int MAX_PATH = 300;

    private final AuditRecorder auditRecorder;

    public SupportRequestAudit(AuditRecorder auditRecorder) {
        this.auditRecorder = auditRecorder;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<StaffAccess> access = StaffAccess.current();
        if (access.isPresent() && access.get().support()) {
            String path = request.getRequestURI();
            if (path.length() > MAX_PATH) {
                path = path.substring(0, MAX_PATH);
            }
            auditRecorder.record(
                    AuditAction.SupportRequest,
                    request.getMethod() + " " + path,
                    access.get().supportGrantId(),
                    1);
        }
        chain.doFilter(request, response);
    }
}
