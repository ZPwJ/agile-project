# Sprint Analytics Notes (WF-1 / WF-2)

## Purpose
This document captures the key implementation decisions and assumptions introduced for sprint summary metrics and velocity calculation.

## API

- `GET /api/analytics/sprints/{sprintId}/summary` returns the sprint summary as JSON.
- `POST /api/sprint/{sprintID}/issue/{issueID}` assigns an issue to a sprint. The issue must have a project ID matching the sprint's project ID. A missing or different project ID results in HTTP 409 with `ISSUE_PROJECT_MISMATCH`. The rejected request leaves the issue assignment and sprint scope events unchanged.

- `DELETE /api/sprint/{sprintID}/issue/delete/{issueID}` removes an issue assigned to the specified sprint. An unassigned issue or an issue assigned to another sprint results in HTTP 409 with `ISSUE_SPRINT_MISMATCH`.

- Finished sprints reject issue assignments and requests to restart via `PATCH /api/sprint/start/{id}` with HTTP 409 and `SPRINT_ALREADY_FINISHED`.

## Implemented Changes

### 1) New summary service
- Added `SprintSummaryService` (`src/main/java/io/github/student/agile/resource/service/SprintSummaryService.java`)
- Added `SprintSummaryServiceImpl` (`src/main/java/io/github/student/agile/resource/service/SprintSummaryServiceImpl.java`)

Service input:
- `sprintId` (`Integer`)

Service output:
- `SprintSummaryDTO`

### 2) New summary DTO
- Added `SprintSummaryDTO` (`src/main/java/io/github/student/agile/resource/dto/SprintSummaryDTO.java`)

Current fields:
- `sprintId`
- `sprintName`
- `projectId`
- `startDate` and `endDate` — ISO 8601 date-time strings with an offset, or `null` when the date is unavailable.
- `initialIssueCount` — number of issues recorded in `START` events. Returns `null` before the sprint starts or when no start events were recorded.
- `totalIssues` — current issue count for an open sprint or issue count at closure for a finished sprint.
- `completedIssues`
- `uncompletedIssues`
- `velocity`
- `uncompletedEstimateSum`
- `estimationUnit` — `STORY_POINTS`.

### 3) Sprint domain update
- Added `endDate` to `Sprint` entity (`src/main/java/io/github/student/agile/resource/domain/Sprint.java`)
- Set `endDate = ZonedDateTime.now()` when stopping sprint in `SprintServiceImpl.stopSprint(...)`

## Business Rules and Assumptions

### Completion rule
- Only issues with status `DONE` are considered completed.

### Estimation unit
- `Issue.estimation` is treated as numeric **story points**.
- No min/max estimation range is enforced at this stage.

### Missing estimation
- `estimation == null` does not break calculations.
- Null estimation contributes `0` points to all sums.
- Issues without estimation are still counted in issue totals.

### Velocity rule
- `velocity` = sum of `estimation` for sprint issues with status `DONE`.
- Non-completed issues do not affect velocity.

### Uncompleted estimation rule
- `uncompletedEstimateSum` = sum of `estimation` for sprint issues that are not `DONE`.

### Estimation data sources
- Open sprint reports use the current estimates of assigned issues.
- Finished sprint reports use estimates saved at closure. The application does not reconstruct changes to individual estimates during the sprint.

### Completed Sprint Snapshot
- `SprintIssueSnapshot` stores sprintId, issueId, issueName, estimation, completed flag, status name and snapshot time.
- Snapshots are created in `stopSprint()` before issues are detached from the sprint and before unfinished issues are reset to `TO_DO`.
- `SprintFinalSnapshotReader` supplies final snapshots to the summary service and the chart data provider.
- Sprint closure records `finalSnapshotRecordedAt` in the same transaction as the issue snapshots, including when the final scope is empty. The summary returns zero final metrics for a recorded empty scope, and chart data retains the scope events.
- Older sprints with snapshot rows remain reportable. If a completed sprint has neither snapshot rows nor the marker, the API returns HTTP 409 with `SPRINT_SNAPSHOT_NOT_FOUND`.
- Hibernate adds the nullable marker column through the project's existing schema update configuration. Existing rows keep a null marker.
- Estimation values in snapshots are preserved for reporting even if an issue is edited or deleted later.

## API errors

Handled application errors include the JSON fields `error`, `message`, and `status`.

| HTTP status | Error code | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Required identifier supplied to the service is null. |
| 404 | `SPRINT_NOT_FOUND` | The requested sprint does not exist. |
| 409 | `SPRINT_SNAPSHOT_NOT_FOUND` | A finished sprint has neither final snapshot rows nor a marker confirming that the final scope was recorded. |
| 409 | `ISSUE_PROJECT_MISMATCH` | The issue has no project ID or belongs to a different project than the sprint. |
| 409 | `ISSUE_SPRINT_MISMATCH` | The issue is unassigned or assigned to a different sprint. |
| 409 | `SPRINT_ALREADY_FINISHED` | An issue assignment or restart was requested for a finished sprint. |

Spring MVC returns HTTP 400 for a non-integer sprint ID in the summary URL.

## Tests

Run `mvn verify` with JDK 21. The JaCoCo report is generated at `target/site/jacoco/index.html`.

The unit and integration tests cover velocity for empty sprints, unfinished issues and missing estimates, summary errors, a scope change after sprint start, and closing a sprint after removing its last issue. The assignment test verifies that rejecting an issue from another project preserves both its assignment and the sprint's scope events.

The sprint lifecycle integration test covers creating and updating a sprint, assigning issues, starting and closing it, and reading the final report after a task estimate changes. It also checks that the finished sprint is excluded from the planned sprint list.

Additional integration tests verify that updating an issue to `DONE` changes the velocity of its own sprint and that deleting a planned sprint detaches its issues and makes the summary unavailable.

The verification run passed 131 tests. JaCoCo reported 76.98% instruction coverage for the full production code in the report (2,913 of 3,784 instructions).
