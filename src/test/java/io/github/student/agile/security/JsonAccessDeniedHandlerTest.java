package io.github.student.agile.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACCESS_DENIED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonAccessDeniedHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final JsonAccessDeniedHandler handler = new JsonAccessDeniedHandler(objectMapper);

    @Test
    void handle_returns403WithUniformErrorBody() throws Exception {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/analytics/sprints/7/report");
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        handler.handle(request, response, new AccessDeniedException("Access is denied for ROLE_client_user"));

        // then
        assertEquals(403, response.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, response.getContentType());

        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertTrue(body.hasNonNull("timestamp"));
        assertEquals(403, body.get("status").asInt());
        assertEquals("Forbidden", body.get("error").asText());
        assertEquals(ACCESS_DENIED, body.get("message").asText());
        assertEquals("/api/analytics/sprints/7/report", body.get("path").asText());
        assertFalse(response.getContentAsString().contains("ROLE_client_user"),
                "internal exception message must not be exposed");
    }
}
