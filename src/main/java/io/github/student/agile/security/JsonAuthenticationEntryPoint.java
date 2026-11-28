package io.github.student.agile.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.resource.dto.ApiErrorDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.AUTHENTICATION_REQUIRED;

/**
 * Returns HTTP 401 with the same {@link ApiErrorDTO} body as other errors.
 *
 * <p>Spring Security rejects unauthenticated requests (missing, invalid or expired token)
 * before they reach the controllers, so {@code ApiExceptionHandler} never sees them.</p>
 */
@Component
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ApiErrorDTO error = ApiErrorDTO.of(HttpStatus.UNAUTHORIZED, AUTHENTICATION_REQUIRED, request.getRequestURI());

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
