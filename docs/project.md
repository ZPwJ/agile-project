# Sprint Analytics Notes (WF-1 / WF-2)

## Purpose
This document captures the key implementation decisions and assumptions introduced for sprint summary metrics and velocity calculation.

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
- `startDate`
- `endDate`
- `initialIssueCount` — number of issues recorded in `START` events. Returns `null` before the sprint starts or when no start events were recorded.
- `totalIssues` — current issue count for an open sprint or issue count at closure for a finished sprint.
- `completedIssues`
- `uncompletedIssues`
- `velocity`
- `uncompletedEstimateSum`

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

### Data source limitation
- Calculations use current data snapshot.
- Historical estimation changes are not tracked and therefore are not reconstructed.

### Completed Sprint Snapshot
- `SprintIssueSnapshot` stores sprintId, issueId, issueName, estimation, completed flag, status name and snapshot time.
- Snapshots are created in `stopSprint()` before issues are detached from the sprint and before unfinished issues are reset to `TO_DO`.
- `SprintSummaryService` uses snapshots for closed sprints and current issue assignments for active or unfinished sprints.
- Sprint closure records `finalSnapshotRecordedAt` in the same transaction as the issue snapshots, including when the final scope is empty. The summary returns zero final metrics for a recorded empty scope, and chart data retains the scope events.
- Older sprints with snapshot rows remain reportable. If a completed sprint has neither snapshot rows nor the marker, the API returns HTTP 409 with `SPRINT_SNAPSHOT_NOT_FOUND`.
- Hibernate adds the nullable marker column through the project's existing schema update configuration. Existing rows keep a null marker.
- Estimation values in snapshots are preserved for reporting even if an issue is edited or deleted later.

## API Error Handling
- `ApiExceptionHandler` provides a consistent JSON error format for handled API exceptions.
- `SprintNotFoundException` is returned as HTTP 404 with error code `SPRINT_NOT_FOUND`.
- `NullIdentifierException` is returned as HTTP 400 with error code `VALIDATION_ERROR`.
- Error responses contain `error`, `message`, and `status`.

## Current Error Handling in Service
- `sprintId == null` -> `NullIdentifierException` -> HTTP 400
- Sprint not found -> `SprintNotFoundException` -> HTTP 404

## Open Items
- Add/update tests for summary service and edge cases.
- Verify the global error format with integration tests.
