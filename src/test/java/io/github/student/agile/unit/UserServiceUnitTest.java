package io.github.student.agile.unit;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.service.UserServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceUnitTest {

    @Mock
    private ProjectRepository projectRepository;

    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(projectRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Jwt jwt(String username, String email) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("preferred_username", username)
                .claim("given_name", "John")
                .claim("family_name", "Doe");
        if (email != null) {
            builder.claim("email", email);
        }
        return builder.build();
    }

    @Test
    void getCurrentLoggedUserReadsJwtClaims() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt("john", "john@doe.com")));

        UserDTO user = service.getCurrentLoggedUser();

        assertEquals("john", user.getUuid());
        assertEquals("john@doe.com", user.getEmail());
        assertEquals("John", user.getFirstName());
        assertEquals("Doe", user.getLastName());
    }

    @Test
    void getCurrentLoggedUserFallsBackToUsernameWhenEmailMissing() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt("john", null)));

        assertEquals("john", service.getCurrentLoggedUser().getEmail());
    }

    @Test
    void getCurrentLoggedUserReadsJwtFromPrincipal() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt("john", null), null));

        assertEquals("john", service.getCurrentLoggedUser().getUuid());
    }

    @Test
    void getCurrentLoggedUserThrowsWithoutAuthentication() {
        assertThrows(IllegalStateException.class, () -> service.getCurrentLoggedUser());
    }

    @Test
    void getCurrentLoggedUserThrowsWhenAuthenticationHasNoJwt() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "pass"));

        assertThrows(IllegalStateException.class, () -> service.getCurrentLoggedUser());
    }

    @Test
    void getUserByEmailBuildsUnknownUser() {
        UserDTO user = service.getUserByEmail("a@b.com");

        assertEquals("a@b.com", user.getUuid());
        assertEquals("a@b.com", user.getEmail());
        assertEquals("Unknown", user.getFirstName());
        assertEquals("Unknown", user.getLastName());
    }

    @Test
    void getUserByUuidBuildsUnknownUser() {
        UserDTO user = service.getUserByUUID("uuid-1");

        assertEquals("uuid-1", user.getUuid());
        assertEquals("uuid-1", user.getEmail());
    }

    @Test
    void getUserSafelyReturnsNullForNullUuid() {
        assertNull(service.getUserSafely(null));
    }

    @Test
    void getUserSafelyReturnsUserForUuid() {
        assertEquals("uuid-1", service.getUserSafely("uuid-1").getUuid());
    }

    @Test
    void isProjectOwnerReturnsTrueForOwner() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt("john", null)));
        Project project = new Project();
        project.setProjectOwner("john");
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));

        assertTrue(service.isProjectOwner(1));
    }

    @Test
    void isProjectOwnerReturnsFalseForOtherUser() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt("john", null)));
        Project project = new Project();
        project.setProjectOwner("someone-else");
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));

        assertFalse(service.isProjectOwner(1));
    }

    @Test
    void isProjectOwnerThrowsWhenProjectDoesNotExist() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt("john", null)));
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.isProjectOwner(1));
    }

    @Test
    void isAnyProjectOwnerDelegatesToRepository() {
        when(projectRepository.existsByProjectOwner("john")).thenReturn(true);

        assertTrue(service.isAnyProjectOwner("john"));
    }

    @Test
    void getAllProjectUsersUuidsReturnsProjectUsers() {
        Project project = new Project();
        project.setUserIDs(Set.of("a", "b"));
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));

        assertEquals(Set.of("a", "b"), service.getAllProjectUsersUUIDs(1));
    }

    @Test
    void getAllProjectUsersUuidsThrowsWhenProjectDoesNotExist() {
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getAllProjectUsersUUIDs(1));
    }
}