package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The retired Irish directory's routes (spec 006, #9004): every method answers 410 Gone, naming the closure, for one
 * release. Hidden from the published contract.
 *
 * <p>Delete in the next release (specs/006-retire-irish-directory/tasks.md T055), with the four {@link ApiRoutes}
 * constants and the {@code SecurityConfig} and {@code ReadOnlyModeFilter} entries, before sub-record 007 uses
 * {@code /api/v1/competition}.
 */
@Hidden
@RestController
public class RetiredDirectoryController {
    static final String TITLE = "The BJJ Éire directory has closed";
    static final String DETAIL = "Gyms, events and stores are no longer listed. See /competitions and /shop.";

    @RequestMapping({
        ApiRoutes.GYM,
        ApiRoutes.GYM + "/**",
        ApiRoutes.BJJ_EVENT,
        ApiRoutes.BJJ_EVENT + "/**",
        ApiRoutes.STORE,
        ApiRoutes.STORE + "/**",
        ApiRoutes.COMPETITION,
        ApiRoutes.COMPETITION + "/**"
    })
    public ResponseEntity<ProblemDetail> gone(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.GONE, DETAIL);
        problem.setType(ProblemTypes.DIRECTORY_CLOSED);
        problem.setTitle(TITLE);
        problem.setInstance(URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.GONE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
