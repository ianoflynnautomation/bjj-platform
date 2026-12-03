package com.bjjeire.api.web;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.validator.engine.HibernateConstraintViolation;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler {
    private static final Map<String, String> ANNOTATION_ERROR_CODES = Map.of(
            "NotBlank", "FIELD_REQUIRED",
            "NotEmpty", "FIELD_REQUIRED",
            "NotNull", "NOT_NULL",
            "Size", "MAX_LENGTH_EXCEEDED",
            "Min", "VALUE_OUT_OF_RANGE",
            "Max", "VALUE_OUT_OF_RANGE",
            "Pattern", "INVALID_FORMAT",
            "ValidObjectId", "INVALID_FORMAT");

    public record ValidationErrorDetail(String field, String message, String errorCode) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ValidationErrorDetail> errors = exception.getBindingResult().getAllErrors().stream()
                .map(ApiExceptionHandler::toValidationError)
                .toList();

        return ResponseEntity.badRequest().body(validationProblem(errors, request));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        List<ValidationErrorDetail> errors = exception.getConstraintViolations().stream()
                .map(violation -> new ValidationErrorDetail(
                        pascalCasePath(violation.getPropertyPath().toString()),
                        violation.getMessage(),
                        dynamicErrorCode(violation)))
                .toList();

        return ResponseEntity.badRequest().body(validationProblem(errors, request));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        List<ValidationErrorDetail> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(error -> toValidationError(result, error)))
                .toList();

        return ResponseEntity.badRequest().body(validationProblem(errors, request));
    }

    /** A required query parameter left out, such as {@code email} on the organiser's account lookup. Was a 500. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        List<ValidationErrorDetail> errors = List.of(new ValidationErrorDetail(
                pascalCasePath(exception.getParameterName()),
                "The " + exception.getParameterName() + " query parameter is required.",
                "FIELD_REQUIRED"));
        return ResponseEntity.badRequest().body(validationProblem(errors, request));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
        detail.setType(ProblemTypes.BAD_REQUEST);
        detail.setTitle("Bad Request");
        attachTraceId(detail, request);
        return ResponseEntity.badRequest().body(detail);
    }

    /** A body that is not JSON, or holds a value its field cannot take, such as an unknown enum name. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        // The parser's message can quote the request; it stays in the log.
        log.debug("Unreadable request body", exception);
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "The request body is missing, is not valid JSON, or holds a value of the wrong type.");
        detail.setType(ProblemTypes.BAD_REQUEST);
        detail.setTitle("Bad Request");
        attachTraceId(detail, request);
        return ResponseEntity.badRequest().body(detail);
    }

    /** A body sent as anything but JSON: text, XML or a form. Was a 500 with an errorId. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "The request body must be JSON, sent as Content-Type application/json.");
        detail.setType(ProblemTypes.BAD_REQUEST);
        detail.setTitle("Bad Request");
        attachTraceId(detail, request);
        return ResponseEntity.badRequest().body(detail);
    }

    /**
     * An upload over {@code spring.servlet.multipart.max-file-size}, the hard cap above the 5 MB photo limit. Tomcat
     * closes the connection after this reply, so a client may see a reset instead.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadTooLarge(
            MaxUploadSizeExceededException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONTENT_TOO_LARGE, "The file is too large. Send one of at most 5 MB.");
        detail.setType(ProblemTypes.PAYLOAD_TOO_LARGE);
        detail.setTitle("Content Too Large");
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(detail);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.METHOD_NOT_ALLOWED, "This route does not support " + exception.getMethod() + ".");
        detail.setType(ProblemTypes.METHOD_NOT_ALLOWED);
        detail.setTitle("Method Not Allowed");
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(exception.getHeaders())
                .body(detail);
    }

    @ExceptionHandler({NoSuchElementException.class, NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ProblemDetail> handleNotFound(Exception exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        detail.setType(ProblemTypes.NOT_FOUND);
        detail.setTitle("Resource Not Found");
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(detail);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleUnauthorized(
            AuthenticationException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Authentication is required and has failed or has not yet been provided.");
        detail.setType(ProblemTypes.UNAUTHORIZED);
        detail.setTitle("Unauthorized");
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(detail);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(AccessDeniedException exception, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "You do not have permission to perform this action.");
        detail.setType(ProblemTypes.FORBIDDEN);
        detail.setTitle("Forbidden");
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(detail);
    }

    @ExceptionHandler({DuplicateKeyException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ProblemDetail> handleConflict(Exception exception, HttpServletRequest request) {
        String detail = exception instanceof OptimisticLockingFailureException
                ? "The resource was modified by someone else. Reload it and retry."
                : "A resource with this id already exists.";
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail);
        problem.setType(ProblemTypes.CONFLICT);
        problem.setTitle("Conflict");
        attachTraceId(problem, request);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(
            ResponseStatusException exception, HttpServletRequest request) {
        ProblemDetail detail = exception.getBody();
        attachTraceId(detail, request);
        return ResponseEntity.status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .body(detail);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
        String errorId = UUID.randomUUID().toString();
        log.error("Unhandled API exception. Error ID: {}", errorId, exception);
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred. Please contact support with Error ID: " + errorId + ".");
        detail.setType(ProblemTypes.INTERNAL);
        detail.setTitle("Internal Server Error");
        detail.setProperty("errorId", errorId);
        attachTraceId(detail, request);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(detail);
    }

    private static ProblemDetail validationProblem(List<ValidationErrorDetail> errors, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more validation errors occurred. Please see the 'errors' property for details.");
        detail.setType(ProblemTypes.VALIDATION);
        detail.setTitle("Validation Failed");
        detail.setProperty("errors", errors);
        attachTraceId(detail, request);
        return detail;
    }

    private static ValidationErrorDetail toValidationError(
            ParameterValidationResult result, MessageSourceResolvable error) {
        if (error instanceof ObjectError objectError) {
            return toValidationError(objectError);
        }

        String parameterName = result.getMethodParameter().getParameterName();
        String field = pascalCasePath(parameterName != null ? parameterName : "");
        String[] codes = error.getCodes();
        String annotation = codes != null && codes.length > 0 ? codes[codes.length - 1] : "";
        return new ValidationErrorDetail(
                field, error.getDefaultMessage(), ANNOTATION_ERROR_CODES.getOrDefault(annotation, annotation));
    }

    private static ValidationErrorDetail toValidationError(ObjectError error) {
        String field = error instanceof org.springframework.validation.FieldError fieldError
                ? pascalCasePath(fieldError.getField())
                : error.getObjectName();
        return new ValidationErrorDetail(field, error.getDefaultMessage(), errorCode(error));
    }

    private static String errorCode(ObjectError error) {
        try {
            String dynamicCode = dynamicErrorCode(error.unwrap(ConstraintViolation.class));
            if (dynamicCode != null && !dynamicCode.isEmpty()) {
                return dynamicCode;
            }
        } catch (IllegalArgumentException ignored) {
            // Not a bean-validation error; fall through to the Spring code.
        }

        String springCode = error.getCode();
        if (springCode == null) {
            return "";
        }
        return ANNOTATION_ERROR_CODES.getOrDefault(springCode, springCode);
    }

    private static String dynamicErrorCode(ConstraintViolation<?> violation) {
        HibernateConstraintViolation<?> hibernateViolation = violation.unwrap(HibernateConstraintViolation.class);
        String payload = hibernateViolation.getDynamicPayload(String.class);
        return payload != null ? payload : "";
    }

    private static String pascalCasePath(String path) {
        StringBuilder result = new StringBuilder(path.length());
        boolean startOfSegment = true;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            result.append(startOfSegment ? Character.toUpperCase(c) : c);
            startOfSegment = c == '.';
        }
        return result.toString();
    }

    private static void attachTraceId(ProblemDetail detail, HttpServletRequest request) {
        detail.setInstance(java.net.URI.create(request.getRequestURI()));
        SpanContext spanContext = Span.current().getSpanContext();
        String traceId = spanContext.isValid() ? spanContext.getTraceId() : request.getRequestId();
        detail.setProperty("traceId", traceId);
    }
}
