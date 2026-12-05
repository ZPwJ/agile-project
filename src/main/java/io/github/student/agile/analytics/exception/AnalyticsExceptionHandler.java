package io.github.student.agile.analytics.exception;

import io.github.student.agile.analytics.dto.ApiErrorDTO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Clock;

/**
 * Limited to the analytics controllers, so the existing endpoints keep their behaviour.
 */
@RestControllerAdvice(basePackages = "io.github.student.agile.analytics")
@RequiredArgsConstructor
public class AnalyticsExceptionHandler {

    private final Clock clock;

    @ExceptionHandler(AnalyticsException.class)
    public ResponseEntity<ApiErrorDTO> handle(AnalyticsException exception, HttpServletRequest request) {
        ApiErrorDTO error = ApiErrorDTO.builder()
                .timestamp(clock.instant())
                .status(exception.getStatus().value())
                .code(exception.getCode())
                .message(exception.getMessage())
                .path(request.getRequestURI())
                .build();
        return ResponseEntity.status(exception.getStatus()).body(error);
    }
}
