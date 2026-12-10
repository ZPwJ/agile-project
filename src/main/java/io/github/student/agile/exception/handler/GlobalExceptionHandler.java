package io.github.student.agile.exception.handler;

import io.github.student.agile.exception.definition.BusinessRuleViolationException;
import io.github.student.agile.exception.definition.ConflictException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.exception.dto.ApiError;
import io.github.student.agile.exception.dto.ApiError.FieldViolation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

/**
 * Translates exceptions into predictable JSON error responses ({@link ApiError}).
 * Standard Spring MVC exceptions (bad JSON, type mismatch, missing parameter, 405, 415, ...)
 * are handled by {@link ResponseEntityExceptionHandler} and rendered in the same format.
 * Lowest precedence, so that module specific advices (e.g. analytics) are consulted first.
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String INTERNAL_ERROR_MESSAGE = "Unexpected error occurred";
    static final String INVALID_REQUEST_MESSAGE = "Request is invalid";
    static final String ACCESS_DENIED_MESSAGE = "Access denied";

    // ---------- domain exceptions ----------

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage(), request, null);
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ApiError> handleInvalidDateRange(InvalidDateRangeException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", ex.getMessage(), request, null);
    }

    @ExceptionHandler({InvalidRequestException.class, NullIdentifierException.class})
    public ResponseEntity<ApiError> handleInvalidRequest(RuntimeException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", ex.getMessage(), request, null);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CONFLICT", ex.getMessage(), request, null);
    }

    @ExceptionHandler(BusinessRuleViolationException.class)
    public ResponseEntity<ApiError> handleBusinessRule(BusinessRuleViolationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "BUSINESS_RULE_VIOLATION", ex.getMessage(), request, null);
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiError> handleForbiddenOperation(ForbiddenOperationException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), request, null);
    }

    // ---------- validation / security ----------

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        List<FieldViolation> details = ex.getConstraintViolations().stream()
                .map(v -> new FieldViolation(lastNode(v.getPropertyPath().toString()), v.getMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", INVALID_REQUEST_MESSAGE, request, details);
    }

    /** Thrown by @PreAuthorize inside controllers; without this it would be swallowed by the catch-all as a 500. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", ACCESS_DENIED_MESSAGE, request, null);
    }

    // ---------- catch-all ----------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        // details only in the server log, never in the response
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", INTERNAL_ERROR_MESSAGE, request, null);
    }

    // ---------- Spring MVC exceptions ----------

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        List<FieldViolation> details = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new FieldViolation(e.getField(), e.getDefaultMessage()))
                .toList();
        ApiError body = apiError(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", INVALID_REQUEST_MESSAGE, path(request), details);
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex,
                                                             Object body,
                                                             HttpHeaders headers,
                                                             HttpStatusCode statusCode,
                                                             WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        if (status.is5xxServerError()) {
            log.error("Server error on {}", path(request), ex);
        }
        String code = status == HttpStatus.BAD_REQUEST ? "INVALID_REQUEST"
                : status.is4xxClientError() ? status.name() : "INTERNAL_ERROR";
        String message = status.is4xxClientError() ? status.getReasonPhrase() : INTERNAL_ERROR_MESSAGE;
        // standard messages of Spring exceptions can leak class names / parser internals, so only the reason phrase is exposed
        return new ResponseEntity<>(apiError(status, code, message, path(request), null), headers, status);
    }

    // ---------- helpers ----------

    private ResponseEntity<ApiError> build(HttpStatus status, String code, String message,
                                           HttpServletRequest request, List<FieldViolation> details) {
        return ResponseEntity.status(status).body(apiError(status, code, message, request.getRequestURI(), details));
    }

    private static ApiError apiError(HttpStatus status, String code, String message,
                                     String path, List<FieldViolation> details) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, path, details);
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest ? servletRequest.getRequest().getRequestURI() : null;
    }

    private static String lastNode(String propertyPath) {
        int idx = propertyPath.lastIndexOf('.');
        return idx >= 0 ? propertyPath.substring(idx + 1) : propertyPath;
    }
}
