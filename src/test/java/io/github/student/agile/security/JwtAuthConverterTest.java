package io.github.student.agile.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.JwtBuilder.RESOURCE_ID;
import static io.github.student.agile.builder.JwtBuilder.TOKEN_SUBJECT;
import static io.github.student.agile.builder.JwtBuilder.createJwtBuilder;
import static io.github.student.agile.builder.JwtBuilder.createResourceAccess;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JwtAuthConverterTest {

    private JwtAuthConverter jwtAuthConverter;

    @BeforeEach
    void setUp() {
        jwtAuthConverter = new JwtAuthConverter();
        ReflectionTestUtils.setField(jwtAuthConverter, "resourceId", RESOURCE_ID);
    }

    @Test
    public void convert_usesPreferredUsernameAsPrincipalNameTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("preferred_username", CURRENT_USER_UUID)
                .build();

        //when
        AbstractAuthenticationToken authentication = jwtAuthConverter.convert(jwt);

        //then
        assertEquals(CURRENT_USER_UUID, authentication.getName());
    }

    @Test
    public void convert_fallsBackToSubjectWhenPreferredUsernameIsMissingTest() {

        //given
        Jwt jwt = createJwtBuilder().build();

        //when
        AbstractAuthenticationToken authentication = jwtAuthConverter.convert(jwt);

        //then
        assertEquals(TOKEN_SUBJECT, authentication.getName());
    }

    @Test
    public void convert_returnsJwtAuthenticationTokenHoldingGivenJwtTest() {

        //given
        Jwt jwt = createJwtBuilder().build();

        //when
        AbstractAuthenticationToken authentication = jwtAuthConverter.convert(jwt);

        //then
        JwtAuthenticationToken jwtAuthentication = assertInstanceOf(JwtAuthenticationToken.class, authentication);
        assertSame(jwt, jwtAuthentication.getToken());
    }

    @Test
    public void convert_mapsResourceRolesToPrefixedAuthoritiesTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("resource_access", createResourceAccess(RESOURCE_ID, List.of("sm", "dev")))
                .build();

        //when
        Set<String> authorities = authoritiesOf(jwtAuthConverter.convert(jwt));

        //then
        assertEquals(Set.of("ROLE_sm", "ROLE_dev"), authorities);
    }

    @Test
    public void convert_combinesScopeAuthoritiesWithResourceRolesTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("scope", "profile email")
                .claim("resource_access", createResourceAccess(RESOURCE_ID, List.of("po")))
                .build();

        //when
        Set<String> authorities = authoritiesOf(jwtAuthConverter.convert(jwt));

        //then
        assertEquals(Set.of("SCOPE_profile", "SCOPE_email", "ROLE_po"), authorities);
    }

    @Test
    public void convert_ignoresRolesOfOtherResourcesTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("resource_access", createResourceAccess("another-client", List.of("admin")))
                .build();

        //when
        Set<String> authorities = authoritiesOf(jwtAuthConverter.convert(jwt));

        //then
        assertTrue(authorities.isEmpty());
    }

    @Test
    public void convert_returnsNoRolesWhenResourceAccessClaimIsMissingTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("scope", "profile")
                .build();

        //when
        Set<String> authorities = authoritiesOf(jwtAuthConverter.convert(jwt));

        //then
        assertEquals(Set.of("SCOPE_profile"), authorities);
    }

    @Test
    public void convert_returnsNoRolesWhenResourceHasEmptyRoleListTest() {

        //given
        Jwt jwt = createJwtBuilder()
                .claim("resource_access", Map.of(RESOURCE_ID, Map.of("roles", List.of())))
                .build();

        //when
        Set<String> authorities = authoritiesOf(jwtAuthConverter.convert(jwt));

        //then
        assertTrue(authorities.isEmpty());
    }

    private Set<String> authoritiesOf(AbstractAuthenticationToken authentication) {
        return authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }
}
