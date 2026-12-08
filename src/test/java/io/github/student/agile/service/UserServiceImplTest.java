package io.github.student.agile.service;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.builder.JwtBuilder.createCurrentUserJwt;
import static io.github.student.agile.builder.JwtBuilder.createJwtBuilder;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_EMAIL;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_FIRSTNAME;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_LASTNAME;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_EMAIL;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    private static final Integer PROJECT_ID = 7;
    private static final String UNKNOWN = "Unknown";

    @Mock
    private ProjectRepository projectRepository;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(projectRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void getCurrentLoggedUser_mapsJwtClaimsToUserTest() {

        //given
        authenticate(createCurrentUserJwt());

        //when
        UserDTO actual = userService.getCurrentLoggedUser();

        //then
        assertEquals(CURRENT_USER_UUID, actual.getUuid());
        assertEquals(CURRENT_USER_EMAIL, actual.getEmail());
        assertEquals(CURRENT_USER_FIRSTNAME, actual.getFirstName());
        assertEquals(CURRENT_USER_LASTNAME, actual.getLastName());
    }

    @Test
    public void getCurrentLoggedUser_usesUsernameAsEmailWhenEmailClaimIsMissingTest() {

        //given
        authenticate(createJwtBuilder()
                .claim("preferred_username", CURRENT_USER_UUID)
                .build());

        //when
        UserDTO actual = userService.getCurrentLoggedUser();

        //then
        assertEquals(CURRENT_USER_UUID, actual.getUuid());
        assertEquals(CURRENT_USER_UUID, actual.getEmail());
        assertNull(actual.getFirstName());
        assertNull(actual.getLastName());
    }

    @Test
    public void getCurrentLoggedUser_readsJwtFromAuthenticationPrincipalTest() {

        //given
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(createCurrentUserJwt(), "n/a"));

        //when
        UserDTO actual = userService.getCurrentLoggedUser();

        //then
        assertEquals(CURRENT_USER_UUID, actual.getUuid());
        assertEquals(CURRENT_USER_EMAIL, actual.getEmail());
    }

    @Test
    public void getCurrentLoggedUser_throwsWhenAuthenticationIsMissingTest() {

        //given
        SecurityContextHolder.clearContext();

        //when
        Exception exception = assertThrows(IllegalStateException.class, () -> userService.getCurrentLoggedUser());

        //then
        assertEquals("Current authentication is not available", exception.getMessage());
    }

    @Test
    public void getCurrentLoggedUser_throwsWhenAuthenticationDoesNotContainJwtTest() {

        //given
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

        //when
        Exception exception = assertThrows(IllegalStateException.class, () -> userService.getCurrentLoggedUser());

        //then
        assertEquals("Current authentication does not contain a JWT", exception.getMessage());
    }

    @Test
    public void getUserByEmail_returnsUserIdentifiedByEmailTest() {

        //when
        UserDTO actual = userService.getUserByEmail(SECOND_USER_EMAIL);

        //then
        assertEquals(SECOND_USER_EMAIL, actual.getUuid());
        assertEquals(SECOND_USER_EMAIL, actual.getEmail());
        assertEquals(UNKNOWN, actual.getFirstName());
        assertEquals(UNKNOWN, actual.getLastName());
    }

    @Test
    public void getUserByUUID_returnsUserIdentifiedByUUIDTest() {

        //when
        UserDTO actual = userService.getUserByUUID(SECOND_USER_UUID);

        //then
        assertEquals(SECOND_USER_UUID, actual.getUuid());
        assertEquals(SECOND_USER_UUID, actual.getEmail());
        assertEquals(UNKNOWN, actual.getFirstName());
        assertEquals(UNKNOWN, actual.getLastName());
    }

    @Test
    public void getUserSafely_returnsUserForGivenUUIDTest() {

        //when
        UserDTO actual = userService.getUserSafely(SECOND_USER_UUID);

        //then
        assertEquals(SECOND_USER_UUID, actual.getUuid());
    }

    @Test
    public void getUserSafely_returnsNullForNullUUIDTest() {

        //when
        UserDTO actual = userService.getUserSafely(null);

        //then
        assertNull(actual);
    }

    @Test
    public void isProjectOwner_returnsTrueForProjectOwnerTest() {

        //given
        authenticate(createCurrentUserJwt());
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(createProjectEntity()));

        //when
        boolean actual = userService.isProjectOwner(PROJECT_ID);

        //then
        assertTrue(actual);
    }

    @Test
    public void isProjectOwner_returnsFalseForOtherUserTest() {

        //given
        authenticate(createCurrentUserJwt());
        Project project = createProjectEntity();
        project.setProjectOwner(SECOND_USER_UUID);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        //when
        boolean actual = userService.isProjectOwner(PROJECT_ID);

        //then
        assertFalse(actual);
    }

    @Test
    public void isProjectOwner_throwsWhenProjectDoesNotExistTest() {

        //given
        authenticate(createCurrentUserJwt());
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> userService.isProjectOwner(PROJECT_ID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void isAnyProjectOwner_returnsRepositoryResultTest() {

        //given
        when(projectRepository.existsByProjectOwner(CURRENT_USER_UUID)).thenReturn(true);
        when(projectRepository.existsByProjectOwner(SECOND_USER_UUID)).thenReturn(false);

        //when, then
        assertTrue(userService.isAnyProjectOwner(CURRENT_USER_UUID));
        assertFalse(userService.isAnyProjectOwner(SECOND_USER_UUID));
    }

    @Test
    public void getAllProjectUsersUUIDs_returnsProjectMembersTest() {

        //given
        Project project = createProjectEntity();
        project.getUserIDs().add(SECOND_USER_UUID);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        //when
        Set<String> actual = userService.getAllProjectUsersUUIDs(PROJECT_ID);

        //then
        assertEquals(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID), actual);
    }

    @Test
    public void getAllProjectUsersUUIDs_throwsProjectDoesNotExistsExceptionTest() {

        //given
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> userService.getAllProjectUsersUUIDs(PROJECT_ID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    private void authenticate(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
