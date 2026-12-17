package com.bjjeire.api.web;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ApiProblems {
    private static final URI NOT_FOUND = ProblemTypes.NOT_FOUND;
    private static final URI VALIDATION = ProblemTypes.VALIDATION;

    /**
     * An academy that names a gym from the retired Irish directory (spec 006, #9013, #9014). Academies are typed names
     * only.
     */
    public static final String ACADEMY_GYM_RETIRED = "ACADEMY_GYM_RETIRED";

    private ApiProblems() {}

    /**
     * A 400 for a request that still names a directory gym as an academy.
     *
     * @param field PascalCase field path
     * @return the exception to throw
     */
    public static ResponseStatusException academyGymRetired(String field) {
        return validation(field, "The Irish directory has closed. Type the academy name instead.", ACADEMY_GYM_RETIRED);
    }

    public static ResponseStatusException notFound() {
        return problem(HttpStatus.NOT_FOUND, NOT_FOUND, "Resource Not Found", "The requested resource was not found.");
    }

    public static ResponseStatusException idMismatch() {
        ResponseStatusException exception = problem(
                HttpStatus.BAD_REQUEST,
                VALIDATION,
                "Validation Failed",
                "The id in the path does not match the id in the body.");
        exception
                .getBody()
                .setProperty(
                        "errors",
                        List.of(new ApiExceptionHandler.ValidationErrorDetail(
                                "Id", "The id in the path does not match the id in the body.", "ID_MISMATCH")));
        return exception;
    }

    /**
     * A 409 for a business rule. The type tells clients which rule refused the request.
     *
     * @param type a {@link ProblemTypes} URI
     * @param detail what the caller should do about it
     * @return the exception to throw
     */
    public static ResponseStatusException conflict(URI type, String detail) {
        return problem(HttpStatus.CONFLICT, type, "Conflict", detail);
    }

    /**
     * A 409 that also names the facts a client needs, such as the features a switch still needs.
     *
     * @param type a {@link ProblemTypes} URI
     * @param detail what the caller should do about it
     * @param properties extension values, for example {@code missing} or {@code impact}
     * @return the exception to throw
     */
    public static ResponseStatusException conflict(URI type, String detail, Map<String, Object> properties) {
        ResponseStatusException exception = conflict(type, detail);
        properties.forEach((key, value) -> exception.getBody().setProperty(key, value));
        return exception;
    }

    /**
     * A 400 for a rule that bean validation cannot express.
     *
     * @param field PascalCase field path, as in every other validation error
     * @param message what is wrong
     * @param errorCode stable code for clients
     * @return the exception to throw
     */
    public static ResponseStatusException validation(String field, String message, String errorCode) {
        ResponseStatusException exception = problem(
                HttpStatus.BAD_REQUEST,
                VALIDATION,
                "Validation Failed",
                "One or more validation errors occurred. Please see the 'errors' property for details.");
        exception
                .getBody()
                .setProperty(
                        "errors", List.of(new ApiExceptionHandler.ValidationErrorDetail(field, message, errorCode)));
        return exception;
    }

    /**
     * A 400 for a request that is malformed in a way bean validation does not cover, such as a bad webhook signature.
     *
     * @param detail what is wrong
     * @return the exception to throw
     */
    public static ResponseStatusException badRequest(String detail) {
        return problem(HttpStatus.BAD_REQUEST, ProblemTypes.BAD_REQUEST, "Bad Request", detail);
    }

    /**
     * A 403 for a resource that exists but belongs to someone else.
     *
     * @return the exception to throw
     */
    public static ResponseStatusException forbidden() {
        return problem(HttpStatus.FORBIDDEN, ProblemTypes.FORBIDDEN, "Forbidden", "This belongs to another account.");
    }

    /**
     * A 403 for a staff member acting on a record at a location outside their own (spec 007 FR-004, {@code #9102}).
     *
     * @return the exception to throw
     */
    public static ResponseStatusException forbiddenLocation() {
        ResponseStatusException exception = problem(
                HttpStatus.FORBIDDEN,
                ProblemTypes.FORBIDDEN,
                "Forbidden",
                "This belongs to a location you do not work at.");
        exception.getBody().setProperty("reason", FORBIDDEN_LOCATION);
        return exception;
    }

    /**
     * A 403 for a staff member whose role may call the route but not do this to the record (spec 007 FR-004).
     *
     * @param detail what the role may not do
     * @return the exception to throw
     */
    public static ResponseStatusException forbiddenRole(String detail) {
        ResponseStatusException exception = problem(HttpStatus.FORBIDDEN, ProblemTypes.FORBIDDEN, "Forbidden", detail);
        exception.getBody().setProperty("reason", FORBIDDEN_ROLE);
        return exception;
    }

    /** {@code reason} of a 403 refused by role (spec 007 FR-004). */
    public static final String FORBIDDEN_ROLE = "role";

    /** {@code reason} of a 403 refused by location (spec 007 FR-004). */
    public static final String FORBIDDEN_LOCATION = "location";

    /**
     * A 401 for credentials that are not valid: a one-time link, a passkey answer or a refresh token.
     *
     * @param detail what failed, without saying which part
     * @return the exception to throw
     */
    public static ResponseStatusException unauthorized(String detail) {
        return problem(HttpStatus.UNAUTHORIZED, ProblemTypes.UNAUTHORIZED, "Unauthorized", detail);
    }

    /**
     * A 502 for an upstream service the request needed and could not reach.
     *
     * @param type a {@link ProblemTypes} URI
     * @param detail what the caller should do about it
     * @return the exception to throw
     */
    public static ResponseStatusException badGateway(URI type, String detail) {
        return problem(HttpStatus.BAD_GATEWAY, type, "Bad Gateway", detail);
    }

    /**
     * A 503 for a capability that is switched on but not configured in this environment.
     *
     * @param detail what is missing
     * @return the exception to throw
     */
    public static ResponseStatusException serviceUnavailable(String detail) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, ProblemTypes.SERVICE_UNAVAILABLE, "Service Unavailable", detail);
    }

    /**
     * A 415 for an upload whose content is not a type the route accepts.
     *
     * @param type a {@link ProblemTypes} URI
     * @param detail what the caller may send instead
     * @return the exception to throw
     */
    public static ResponseStatusException unsupportedMediaType(URI type, String detail) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, type, "Unsupported Media Type", detail);
    }

    /**
     * A 413 for a body over a limit the route sets.
     *
     * @param detail the limit, so the caller can send something smaller
     * @return the exception to throw
     */
    public static ResponseStatusException payloadTooLarge(String detail) {
        return problem(HttpStatus.CONTENT_TOO_LARGE, ProblemTypes.PAYLOAD_TOO_LARGE, "Content Too Large", detail);
    }

    /**
     * A 429 for a per-caller limit a route keeps itself, with the same type and {@code Retry-After} header as the
     * request-rate limit.
     *
     * @param detail what was limited
     * @param retryAfterSeconds when the caller may try again, at least 1
     * @return the exception to throw
     */
    public static ResponseStatusException tooManyRequests(String detail, long retryAfterSeconds) {
        RetryAfterException exception = new RetryAfterException(Math.max(1, retryAfterSeconds), detail);
        exception.setType(ProblemTypes.RATE_LIMIT);
        exception.setTitle("API Rate Limit Exceeded");
        exception.getBody().setProperty("retryAfterSeconds", exception.retryAfterSeconds);
        return exception;
    }

    /** A 429 carrying {@code Retry-After}. */
    private static final class RetryAfterException extends ResponseStatusException {
        private static final long serialVersionUID = 1L;

        private final long retryAfterSeconds;

        RetryAfterException(long retryAfterSeconds, String detail) {
            super(HttpStatus.TOO_MANY_REQUESTS, detail);
            this.retryAfterSeconds = retryAfterSeconds;
        }

        @Override
        public org.springframework.http.HttpHeaders getHeaders() {
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.set(org.springframework.http.HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
            return headers;
        }
    }

    private static ResponseStatusException problem(HttpStatus status, URI type, String title, String detail) {
        ResponseStatusException exception = new ResponseStatusException(status, detail);
        exception.setType(type);
        exception.setTitle(title);
        return exception;
    }
}
