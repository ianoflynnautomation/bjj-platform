package com.bjjeire.api.config;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.web.ProblemTypes;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Component
@Order(20)
@RequiredArgsConstructor
public class ReadOnlyModeFilter extends OncePerRequestFilter {
    private static final Set<String> ALLOWED_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final BjjEireProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // Competition, merch, account, organisation and spec 010 routes, and Stripe Connect events, are governed by
        // their own rules, not by read-only mode (ADR-0013, ADR-0016, ADR-0025, ADR-0032).
        if (!properties.readOnlyMode().enabled()
                || ALLOWED_METHODS.contains(request.getMethod())
                || ApiRoutes.isCompetitionFeaturePath(request.getRequestURI())
                || ApiRoutes.isMerchFeaturePath(request.getRequestURI())
                || ApiRoutes.isAccountFeaturePath(request.getRequestURI())
                || ApiRoutes.isOrganisationFeaturePath(request.getRequestURI())
                || ApiRoutes.isPaymentEventPath(request.getRequestURI())
                || ApiRoutes.isSwitchableFeaturePath(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.METHOD_NOT_ALLOWED,
                "The API is currently in read-only mode. Write operations are disabled.");
        problem.setTitle("Method Not Allowed");
        problem.setType(ProblemTypes.METHOD_NOT_ALLOWED);

        response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
        response.setHeader("Allow", "GET, HEAD, OPTIONS");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
