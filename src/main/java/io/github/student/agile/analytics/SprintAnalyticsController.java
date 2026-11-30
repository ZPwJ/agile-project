package io.github.student.agile.analytics;

import lombok.RequiredArgsConstructor;
<<<<<<< HEAD
import org.springframework.http.ResponseEntity;
=======
>>>>>>> origin/tasks/g1-l4-marta
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

<<<<<<< HEAD
import java.util.List;

@RestController
@RequestMapping("/api/analytics/sprints")
@RequiredArgsConstructor
public class SprintAnalyticsController {

    private final SprintAnalyticsService sprintAnalyticsService;

    @GetMapping("/{sprintId}/burnup")
    public ResponseEntity<List<BurnupPoint>> getBurnup(@PathVariable Integer sprintId) {
        return ResponseEntity.ok(sprintAnalyticsService.getBurnup(sprintId));
=======
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class SprintAnalyticsController {

    private final SprintAnalyticsService analyticsService;

    @GetMapping("/sprints/{sprintId}/report")
    public SprintReport getSprintReport(@PathVariable Integer sprintId) {
        return analyticsService.getSprintReport(sprintId);
>>>>>>> origin/tasks/g1-l4-marta
    }
}
