
package io.github.student.agile.unit;

import io.github.student.agile.config.AuditAwareImpl;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AuditAwareImplTest {

    private UserService userService;
    private AuditAwareImpl auditorAware;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        userService = mock(UserService.class);
        auditorAware = new AuditAwareImpl(userService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnEmptyAuditorWhenAuthenticationIsMissing() {

        assertTrue(auditorAware.getCurrentAuditor().isEmpty());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldReturnEmptyAuditorForAnonymousAuthentication() {

        var authentication = new AnonymousAuthenticationToken(
                "anonymous-key",
                "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))
        );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        assertTrue(auditorAware.getCurrentAuditor().isEmpty());

        verifyNoInteractions(userService);
    }

    @Test
    void shouldReturnCurrentUserForJwtAuthentication() {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("sub", "demo-user")
                .claim("preferred_username", "demo-user")
                .build();

        var authentication = new JwtAuthenticationToken(
                jwt,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        when(userService.getCurrentLoggedUser())
                .thenReturn(UserDTO.builder()
                        .uuid("demo-user")
                        .build());

        assertEquals(
                Optional.of("demo-user"),
                auditorAware.getCurrentAuditor()
        );

        verify(userService).getCurrentLoggedUser();
    }
}
