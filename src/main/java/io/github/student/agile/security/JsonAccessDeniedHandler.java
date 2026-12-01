package io.github.student.agile.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.resource.dto.ApiErrorDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACCESS_DENIED;

/**
 * Returns HTTP 403 with the same {@link ApiErrorDTO} body as other errors.
 *
 * <p>Role rules defined by request path in {@link SecurityConfig} (e.g. {@code /api/analytics/**}) reject
 * the request before it reaches the controllers, so {@code ApiExceptionHandler} never sees them.
 * {@code @PreAuthorize} rules are still translated by {@code ApiExceptionHandler}.</p>
 */
@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        ApiErrorDTO error = ApiErrorDTO.of(HttpStatus.FORBIDDEN, ACCESS_DENIED, request.getRequestURI());

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
