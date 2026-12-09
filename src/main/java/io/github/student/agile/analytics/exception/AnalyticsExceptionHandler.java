package io.github.student.agile.analytics.exception;

import io.github.student.agile.analytics.dto.ApiErrorDTO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Clock;

/**
 * Limited to the analytics controllers, so the existing endpoints keep their behaviour.
 */
@RestControllerAdvice(basePackages = "io.github.student.agile.analytics")
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class AnalyticsExceptionHandler {

    private final Clock clock;

    @ExceptionHandler(AnalyticsException.class)
    public ResponseEntity<ApiErrorDTO> handle(AnalyticsException exception, HttpServletRequest request) {
        return build(exception.getStatus(), exception.getCode(), exception.getMessage(), request);
    }

    /** Code required by docs/analytics.md, section 4.5. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorDTO> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                          HttpServletRequest request) {
        String message = "Invalid value of parameter '" + exception.getName() + "'";
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request);
    }

    private ResponseEntity<ApiErrorDTO> build(HttpStatus status, String code, String message,
                                              HttpServletRequest request) {
        ApiErrorDTO error = ApiErrorDTO.builder()
                .timestamp(clock.instant())
                .status(status.value())
                .code(code)
                .message(message)
                .path(request.getRequestURI())
                .build();
        return ResponseEntity.status(status).body(error);
    }
}
