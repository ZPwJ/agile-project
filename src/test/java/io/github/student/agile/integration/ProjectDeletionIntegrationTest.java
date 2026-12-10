package io.github.student.agile.integration;

import io.github.student.agile.builder.ProjectBuilder;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.project.Backlog;
import io.github.student.agile.project.BacklogRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.user.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

// cascade from project through backlog to issues is a JPA mapping concern, so it needs a real database
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class ProjectDeletionIntegrationTest {

    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private IssueRepository issueRepository;
    @Autowired
    private BacklogRepository backlogRepository;
    @MockBean
    private UserService userService;

    @Test
    void deletingProjectDeletesIssuesOfItsBacklog() {
        Project project = ProjectBuilder.createProjectEntity();
        projectRepository.save(project);
        Issue issue = Issue.builder().name("Test name").build();
        issueRepository.save(issue);
        Backlog backlog = project.getBacklog();
        backlog.setIssues(new HashSet<>(Set.of(issue)));
        backlogRepository.save(backlog);

        projectRepository.deleteById(project.getId());

        assertEquals(0, issueRepository.count());
    }
}
