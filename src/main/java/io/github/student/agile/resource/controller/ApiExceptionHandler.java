package io.github.student.agile.resource.controller;

import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.dto.ApiErrorDTO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.LocalDate;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACCESS_DENIED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_PARAMETER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.UNEXPECTED_ERROR;

/**
 * Translates exceptions into the uniform {@link ApiErrorDTO} response.
 *
 * <p>Standard Spring MVC exceptions (invalid parameter type, malformed JSON, missing parameter,
 * unsupported HTTP method, failed validation, ...) are handled by {@link ResponseEntityExceptionHandler}
 * with their usual status codes; {@link #handleExceptionInternal} only replaces the response body.</p>
 *
 * <p>Every response has an explicit {@code Content-Type: application/json}, so the error is returned as JSON
 * whatever the request's {@code Accept} header is (e.g. {@code Accept: text/csv} for the CSV export);
 * without it Spring could not write {@link ApiErrorDTO} for such a request.</p>
 *
 * <p>401 is produced by Spring Security before this handler is reached (see {@code SecurityConfig}).</p>
 */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorDTO> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorDTO> handleBusinessRule(BusinessRuleException ex, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiErrorDTO> handleForbidden(ForbiddenOperationException ex, HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    /** Thrown by {@code @PreAuthorize} when the user lacks the required role. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorDTO> handleAccessDenied(HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, ACCESS_DENIED, request);
    }

    /**
     * Invalid client input. Only our own exceptions are mapped here: a generic {@link IllegalArgumentException}
     * thrown by a library would expose internal details and indicates a server bug, so it ends up as 500.
     */
    @ExceptionHandler({InvalidRequestException.class, NullIdentifierException.class})
    public ResponseEntity<ApiErrorDTO> handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    /** Any other exception: details go to the server log only. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorDTO> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(@NonNull Exception ex, @Nullable Object body,
                                                             @NonNull HttpHeaders headers,
                                                             @NonNull HttpStatusCode statusCode,
                                                             @NonNull WebRequest request) {
        String path = request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : null;
        if (statusCode.is5xxServerError()) {
            log.error("Unexpected error on {}", path, ex);
        }
        ApiErrorDTO error = ApiErrorDTO.of(statusCode, resolveMessage(ex, body, statusCode), path);
        // Keep headers set by Spring (e.g. Allow for 405), only the body type is forced
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        return new ResponseEntity<>(error, responseHeaders, statusCode);
    }

    private static String resolveMessage(Exception ex, @Nullable Object body, HttpStatusCode statusCode) {
        if (statusCode.is5xxServerError()) {
            return UNEXPECTED_ERROR;
        }
        if (ex instanceof MethodArgumentNotValidException validationException) {
            return validationException.getBindingResult().getFieldErrors().stream()
                    .map(ApiExceptionHandler::describe)
                    .collect(Collectors.joining("; "));
        }
        // Spring's default ("Failed to convert 'from' with value: ...") does not tell the client the expected format
        if (ex instanceof MethodArgumentTypeMismatchException mismatch
                && LocalDate.class.equals(mismatch.getRequiredType())) {
            return INVALID_DATE_PARAMETER.formatted(mismatch.getName());
        }
        if (body instanceof ProblemDetail problemDetail && problemDetail.getDetail() != null) {
            return problemDetail.getDetail();
        }
        // Some Spring exceptions (e.g. missing parameter, unsupported method) pass no body, but carry their own detail
        if (body == null && ex instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null) {
            return errorResponse.getBody().getDetail();
        }
        return HttpStatus.valueOf(statusCode.value()).getReasonPhrase();
    }

    private static String describe(FieldError fieldError) {
        return fieldError.getField() + ": " + fieldError.getDefaultMessage();
    }

    private static ResponseEntity<ApiErrorDTO> error(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiErrorDTO.of(status, message, request.getRequestURI()));
    }
}
