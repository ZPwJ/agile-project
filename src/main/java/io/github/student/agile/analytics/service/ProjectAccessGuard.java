package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Access rule of the analytics endpoints: only the owner and the members of a project (docs/analytics.md, section 4.5).
 */
@Component
@RequiredArgsConstructor
public class ProjectAccessGuard {

    private final UserService userService;

    public void ensureMember(Project project) {
        String user = userService.getCurrentLoggedUser().getUuid();
        if (user == null || !isOwnerOrMember(project, user)) {
            throw AnalyticsException.accessDenied();
        }
    }

    private boolean isOwnerOrMember(Project project, String user) {
        return user.equals(project.getProjectOwner())
                || project.getUserIDs() != null && project.getUserIDs().contains(user);
    }
}
