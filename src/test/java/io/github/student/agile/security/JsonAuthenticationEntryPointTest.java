package io.github.student.agile.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.AUTHENTICATION_REQUIRED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonAuthenticationEntryPointTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final JsonAuthenticationEntryPoint entryPoint = new JsonAuthenticationEntryPoint(objectMapper);

    @Test
    void commence_returns401WithUniformErrorBody() throws Exception {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sprint/active/1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        entryPoint.commence(request, response,
                new InsufficientAuthenticationException("Full authentication is required to access this resource"));

        // then
        assertEquals(401, response.getStatus());
        assertEquals("Bearer", response.getHeader(HttpHeaders.WWW_AUTHENTICATE));
        assertEquals(MediaType.APPLICATION_JSON_VALUE, response.getContentType());

        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertTrue(body.hasNonNull("timestamp"));
        assertEquals(401, body.get("status").asInt());
        assertEquals("Unauthorized", body.get("error").asText());
        assertEquals(AUTHENTICATION_REQUIRED, body.get("message").asText());
        assertEquals("/api/sprint/active/1", body.get("path").asText());
        assertFalse(response.getContentAsString().contains("Full authentication"),
                "internal exception message must not be exposed");
    }
}
