package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.http.HttpMethod.GET;

/**
 * Sends requests to a real servlet container, so the error passes through Spring Boot's
 * /error handling and the security filter chain, which MockMvc does not exercise.
 * The test application.yml replaces the main one, so the production setting
 * server.error.include-message=always is repeated here.
 */
@EnableAutoConfiguration
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        webEnvironment = RANDOM_PORT, properties = {"jwt.auth.converter.resource-id=agile-project-server",
        "server.error.include-message=always"})
class SprintComparisonHttpErrorTest {

    private static final String TOKEN = "token-for-member";

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private ObjectMapper objectMapper;
    @MockBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode(TOKEN)).thenReturn(Jwt.withTokenValue(TOKEN)
                .header("alg", "RS256").subject("member").claim("preferred_username", "member").build());
    }

    @ParameterizedTest(name = "[{index}] ?{0}")
    @CsvSource(delimiter = '|', value = {
            "from=abc                         | Invalid date 'from': 'abc'. Expected format YYYY-MM-DD",
            "from=2026-13-01                  | Invalid date 'from': '2026-13-01'. Expected format YYYY-MM-DD",
            "from=2026-02-30                  | Invalid date 'from': '2026-02-30'. Expected format YYYY-MM-DD",
            "from=                            | Invalid date 'from': ''. Expected format YYYY-MM-DD",
            "from=2026-11-01&from=2026-11-02  | Invalid date 'from': '2026-11-01,2026-11-02'. Expected format YYYY-MM-DD",
            "to=tomorrow                      | Invalid date 'to': 'tomorrow'. Expected format YYYY-MM-DD",
            "from=2026-12-01&to=2026-11-01    | 'from' (2026-12-01) must not be later than 'to' (2026-11-01)"})
    void invalidDateReturns400WithReadableMessage(String query, String message) throws Exception {
        ResponseEntity<String> response = get("/api/report/project/1/sprints?" + query);

        assertEquals(400, response.getStatusCode().value(), response.getBody());
        JsonNode body = objectMapper.readTree(response.getBody());
        assertEquals(400, body.get("status").asInt());
        assertEquals(message, body.get("message").asText());
        assertEquals("/api/report/project/1/sprints", body.get("path").asText());
    }

    @Test
    void invalidDateIsReportedBeforeLookingUpTheProject() {
        assertEquals(400, get("/api/report/project/-1/sprints?from=abc").getStatusCode().value());
        assertEquals(404, get("/api/report/project/-1/sprints?from=2026-11-01").getStatusCode().value());
    }

    @Test
    void nonNumericProjectIdReturns400() {
        ResponseEntity<String> response = get("/api/report/project/abc/sprints");

        assertEquals(400, response.getStatusCode().value(), response.getBody());
    }

    private ResponseEntity<String> get(String url) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(TOKEN);
        return rest.exchange(url, GET, new HttpEntity<>(headers), String.class);
    }
}
