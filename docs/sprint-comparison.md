# Project Sprint Comparison API (WF-5, WF-6)

Provides a project-wide comparison of sprints with issue counts and velocity, optional UTC date range filtering, and output fields ready for CSV export (WF-7).

## Endpoint & Query Parameters

`GET /api/analytics/projects/{projectId}/sprints/comparison`

Requires standard authentication, consistent with the rest of `/api/analytics/**`.

Optional query parameters (ISO-8601 `YYYY-MM-DD`, evaluated in UTC):
- `from` — start of the filter range (inclusive)
- `to` — end of the filter range (inclusive)

## Ordering & Date Filtering

- **Sorting:** results are always ordered by `startDate ASC` (with unscheduled `null` dates at the end), then by `sprintId ASC`.
- **No filters:** if both `from` and `to` are omitted, all sprints of the project are returned, including those without `startDate`.
- **Overlap rule:** when `from` and/or `to` is specified, a sprint matches if its date span overlaps `[from, to]`, meaning `sprintStart <= to` and `effectiveEnd >= from`.
- **Open sprints (`endDate == null`):**
    - if `active == true`, `effectiveEnd` is today's UTC date (or `sprintStart` if the sprint starts in the future);
    - if `active != true`, `effectiveEnd` falls back to `sprintStart`.
- **Missing start date:** sprints with `startDate == null` are skipped whenever a date filter is active.

## Metrics & Data Loading

- **Project isolation:** queries are scoped strictly to the requested `projectId`.
- **Data source:** closed sprints (`isDone == true`) read from `SprintIssueSnapshot`; open or planned sprints read from current `Issue` records.
- **Completion & estimation rules:** only issues with status `DONE` count as completed. Issues with `estimation == null` are still counted in issue totals and add `0` to `velocity` / `uncompletedEstimateSum` (unit: `STORY_POINTS`).
- **Zero-activity sprints:** sprints with no issues or zero velocity remain in the response.
- **Query performance (WNF-5):** snapshots and open-sprint issues are loaded in batch queries (`IN (...)` and `LEFT JOIN FETCH i.issueStatus`) instead of per-sprint lookups, avoiding N+1 queries.

## Response Format

A valid project with no matching sprints returns `200 OK` with `"sprints": []`.

```json
{
  "projectId": 1,
  "projectName": "Agile Analytics",
  "from": "2026-11-01",
  "to": "2026-12-31",
  "sprints": [
    {
      "projectId": 1,
      "sprintId": 10,
      "sprintName": "Sprint 1",
      "startDate": "2026-11-01T09:00:00Z",
      "endDate": "2026-11-10T18:00:00Z",
      "active": false,
      "isDone": true,
      "totalIssues": 3,
      "completedIssues": 2,
      "uncompletedIssues": 1,
      "velocity": 8,
      "uncompletedEstimateSum": 3,
      "estimationUnit": "STORY_POINTS"
    }
  ]
}
```

## Error Responses

Returned using the shared `ApiErrorResponse` structure (`error`, `message`, `status`):

- `404` (`PROJECT_NOT_FOUND`) — no project exists for the given `projectId`
- `400` (`INVALID_DATE_RANGE`) — `from` is later than `to`
- `400` (`VALIDATION_ERROR`) — malformed date parameter or non-numeric `projectId`
- `409` (`SPRINT_SNAPSHOT_NOT_FOUND`) — a closed sprint has no saved snapshot data and no recorded finalization timestamp (`finalSnapshotRecordedAt == null`)

## Notes & Constraints

- Date comparisons use full UTC calendar days rather than client time zones.
- Open sprints use current issue estimations; historical estimation changes are not tracked.
- Closed sprints finalized with an empty scope (`finalSnapshotRecordedAt != null`) remain in the comparison with zero metrics; legacy closed sprints created without recorded snapshot data (`finalSnapshotRecordedAt == null`) cannot be reconstructed and return `409`.

## Key Classes

- Controller: `ProjectAnalyticsRestController`
- Service: `SprintComparisonService`, `SprintComparisonServiceImpl`
- DTOs: `ProjectSprintComparisonDTO`, `SprintComparisonItemDTO`
- Batch repository methods: `SprintRepository.findAllByProjectId`, `IssueRepository.findAllBySprintIdInWithStatus`, `SprintIssueSnapshotRepository.findAllBySprintIdIn`
- Tests: `SprintComparisonServiceTest`, `ProjectAnalyticsRestControllerIntegrationTest`