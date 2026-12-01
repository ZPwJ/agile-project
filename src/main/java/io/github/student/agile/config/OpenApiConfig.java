package io.github.student.agile.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Susie Project API", version = "v1",
                description = """
                        Scrum project management API: projects, backlog, sprints, issues and comments.
                        The Sprint analytics endpoints (/api/report/...) return the sprint report, velocity, \
                        burndown and burnup data, the sprint comparison and its CSV export. Story points are \
                        calculated from the sprint event log; times are ISO-8601 UTC. Errors use the format \
                        timestamp, status, error, message, path.
                        """),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Access token issued by Keycloak (realm agile-project), see README"
)
public class OpenApiConfig {
}
