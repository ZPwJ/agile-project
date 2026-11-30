package io.github.student.agile.builder;

import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_EMAIL;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_FIRSTNAME;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_LASTNAME;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;

public class JwtBuilder {

    public static final String TOKEN_VALUE = "test-token";
    public static final String TOKEN_SUBJECT = "f3c1a2b4-0000-4000-8000-000000000001";
    public static final String RESOURCE_ID = "agile-project-server";

    public static Jwt.Builder createJwtBuilder() {
        return Jwt.withTokenValue(TOKEN_VALUE)
                .header("alg", "none")
                .subject(TOKEN_SUBJECT)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
    }

    public static Jwt createCurrentUserJwt() {
        return createJwtBuilder()
                .claim("preferred_username", CURRENT_USER_UUID)
                .claim("email", CURRENT_USER_EMAIL)
                .claim("given_name", CURRENT_USER_FIRSTNAME)
                .claim("family_name", CURRENT_USER_LASTNAME)
                .build();
    }

    public static Map<String, Object> createResourceAccess(String resourceId, List<String> roles) {
        return Map.of(resourceId, Map.of("roles", roles));
    }
}
