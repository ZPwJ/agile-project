package io.github.student.agile.user;

import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final int PROJECT_ID = 4;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getCurrentLoggedUser_readsClaimsFromJwtTest() {
        logIn(Map.of("preferred_username", "jdoe", "email", "jdoe@test.com", "given_name", "John", "family_name", "Doe"));

        UserDTO user = userService.getCurrentLoggedUser();

        assertEquals("jdoe", user.getUuid());
        assertEquals("jdoe@test.com", user.getEmail());
        assertEquals("John", user.getFirstName());
        assertEquals("Doe", user.getLastName());
    }

    @Test
    void getCurrentLoggedUser_usesUsernameWhenEmailMissingTest() {
        logIn(Map.of("preferred_username", "jdoe"));

        assertEquals("jdoe", userService.getCurrentLoggedUser().getEmail());
    }

    @Test
    void getCurrentLoggedUser_acceptsJwtAsPrincipalTest() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt(Map.of("preferred_username", "jdoe")), null));

        assertEquals("jdoe", userService.getCurrentLoggedUser().getUuid());
    }

    @Test
    void getCurrentLoggedUser_throwsWithoutAuthenticationTest() {
        assertThrows(IllegalStateException.class, () -> userService.getCurrentLoggedUser());
    }

    @Test
    void getCurrentLoggedUser_throwsWhenAuthenticationHasNoJwtTest() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("jdoe", null));

        assertThrows(IllegalStateException.class, () -> userService.getCurrentLoggedUser());
    }

    @Test
    void getUserByEmailAndUuidTest() {
        assertEquals("a@test.com", userService.getUserByEmail("a@test.com").getUuid());
        assertEquals("uuid-1", userService.getUserByUUID("uuid-1").getEmail());
    }

    @Test
    void getUserSafelyTest() {
        assertNull(userService.getUserSafely(null));
        assertEquals("uuid-1", userService.getUserSafely("uuid-1").getUuid());
    }

    @Test
    void isProjectOwnerTest() {
        logIn(Map.of("preferred_username", "owner"));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(Project.builder().projectOwner("owner").build()));

        assertTrue(userService.isProjectOwner(PROJECT_ID));
    }

    @Test
    void isProjectOwner_falseForOtherUserTest() {
        logIn(Map.of("preferred_username", "someone-else"));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(Project.builder().projectOwner("owner").build()));

        assertFalse(userService.isProjectOwner(PROJECT_ID));
    }

    @Test
    void isProjectOwner_throwsProjectDoesNotExistExceptionTest() {
        logIn(Map.of("preferred_username", "owner"));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> userService.isProjectOwner(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void isAnyProjectOwnerTest() {
        when(projectRepository.existsByProjectOwner("owner")).thenReturn(true);

        assertTrue(userService.isAnyProjectOwner("owner"));
    }

    @Test
    void getAllProjectUsersUUIDsTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(Project.builder().userIDs(Set.of("a", "b")).build()));

        assertEquals(Set.of("a", "b"), userService.getAllProjectUsersUUIDs(PROJECT_ID));
    }

    @Test
    void getAllProjectUsersUUIDs_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> userService.getAllProjectUsersUUIDs(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    private static void logIn(Map<String, Object> claims) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt(claims)));
    }

    private static Jwt jwt(Map<String, Object> claims) {
        return Jwt.withTokenValue("token").header("alg", "none").claims(c -> c.putAll(claims)).build();
    }
}
