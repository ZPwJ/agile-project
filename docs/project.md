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
- `totalIssues`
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
