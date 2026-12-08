package io.github.student.agile.service;

import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintReportDTOMapper;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import io.github.student.agile.resource.service.SprintSummaryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithStatusAndEstimation;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_START_TIME;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityWithIssues;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.TO_DO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class SprintSummaryServiceTest {

    private static final Integer PROJECT_ID = 7;
    private static final Integer FIRST_SPRINT_ID = 3;
    private static final Integer SECOND_SPRINT_ID = 1;
    private static final Integer THIRD_SPRINT_ID = 2;
    private static final Integer NO_ESTIMATION = null;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Spy
    private SprintMetricsServiceImpl sprintMetricsService = new SprintMetricsServiceImpl(
            mock(SprintRepository.class),
            mock(SprintIssueEventRepository.class),
            mock(SprintReportDTOMapper.class));

    @Spy
    private SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @InjectMocks
    private SprintSummaryServiceImpl sprintSummaryService;

    @Test
    @DisplayName("given project that does not exist, when getting sprints summary, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenProjectDoesNotExist() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(false);

        Throwable thrown = catchThrowable(() -> sprintSummaryService.getProjectSprintsSummary(PROJECT_ID));

        assertThat(thrown).isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    @DisplayName("given sprint without issues, when getting sprints summary, then the sprint is listed with zero metrics")
    void shouldListSprintWithZeroMetricsWhenSprintHasNoIssues() {
        givenProjectSprints(createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(
                new SprintSummaryDTO(FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, null, null, 0, 0, 0));
    }

    @Test
    @DisplayName("given sprint with issues without estimation, when getting sprints summary, then velocity is zero")
    void shouldReturnZeroVelocityWhenIssuesHaveNoEstimation() {
        givenProjectSprints(createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of(
                createIssueEntityWithStatusAndEstimation(DONE, NO_ESTIMATION),
                createIssueEntityWithStatusAndEstimation(TO_DO, NO_ESTIMATION))));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).containsExactly(
                new SprintSummaryDTO(FIRST_SPRINT_ID, SPRINT_NAME, SPRINT_START_TIME, null, null, 1, 1, 0));
    }

    @Test
    @DisplayName("given sprints returned by repository in a given order, when getting sprints summary, then the summary keeps that order")
    void shouldKeepRepositoryOrderWhenProjectHasManySprints() {
        givenProjectSprints(
                createSprintEntityWithIssues(FIRST_SPRINT_ID, Set.of()),
                createSprintEntityWithIssues(SECOND_SPRINT_ID, Set.of()),
                createSprintEntityWithIssues(THIRD_SPRINT_ID, Set.of()));

        List<SprintSummaryDTO> summary = sprintSummaryService.getProjectSprintsSummary(PROJECT_ID);

        assertThat(summary).extracting(SprintSummaryDTO::id)
                .containsExactly(FIRST_SPRINT_ID, SECOND_SPRINT_ID, THIRD_SPRINT_ID);
    }

    private void givenProjectSprints(Sprint... sprints) {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(sprintRepository.findAllWithIssuesByProjectId(PROJECT_ID)).willReturn(List.of(sprints));
    }
}
