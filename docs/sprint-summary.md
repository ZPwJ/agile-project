# Sprint summary and velocity (WF-1 / WF-2)

## API

`GET /api/analytics/sprints/{sprintId}/summary` returns HTTP 200 and a JSON report for one sprint. It requires a bearer JWT, as do the other application endpoints. No project ID or date filter is required. The report includes the project ID of the requested sprint.

| Field | Meaning |
|---|---|
| `sprintId`, `sprintName` | Identifier and name of the requested sprint. |
| `projectId` | Identifier of the project that owns the sprint. |
| `startDate`, `endDate` | Stored sprint dates, serialized as ISO 8601 date-times with an offset. Either can be `null` if unset. `startDate` can contain a date entered during planning. `endDate` is set at closure. |
| `initialIssueCount` | Number of `START` scope events for this sprint. Returns `null` if there are no such events, including for a planned sprint or an older sprint without start history. |
| `totalIssues` | Number of currently assigned issues for an unfinished sprint, or number of issues recorded at closure for a finished sprint. |
| `completedIssues`, `uncompletedIssues` | Counts of completed and uncompleted issues within `totalIssues`. |
| `velocity` | Sum of the estimates of completed issues. |
| `uncompletedEstimateSum` | Sum of the estimates of uncompleted issues. |
| `estimationUnit` | Always `STORY_POINTS`. |

Application errors contain `error`, `message`, and `status`.

| HTTP status | Error code | Condition |
|---|---|---|
| 400 | `VALIDATION_ERROR` | The path parameter cannot be parsed as an integer. The service also rejects a null identifier. |
| 404 | `SPRINT_NOT_FOUND` | The sprint does not exist. |
| 409 | `SPRINT_SNAPSHOT_NOT_FOUND` | The sprint is finished and has neither snapshot rows nor a marker confirming that its final scope was recorded. |

## Initial scope and sprint lifecycle

Starting a sprint through `PATCH /api/sprint/start/{id}` requires at least one assigned issue. A successful start sets the sprint to active and records one `START` event per assigned issue in the same transaction. Each event identifies the sprint and issue and records the estimate and event time. The summary counts only `START` events for the requested sprint. It does not derive the initial count from today's assignments or from the final snapshot.

| Operation | Effect on the report |
|---|---|
| `POST /api/sprint/{sprintID}/issue/{issueID}` | Assigns an issue from the same project. After start, the assignment records an `ADDED` event and affects the current scope. A missing or different issue project ID returns HTTP 409 with `ISSUE_PROJECT_MISMATCH` and leaves the assignment and scope history intact. |
| `DELETE /api/sprint/{sprintID}/issue/delete/{issueID}` | Detaches the issue. During an active sprint, this records a `REMOVED` event and affects the current scope. An unassigned issue or one assigned to another sprint returns HTTP 409 with `ISSUE_SPRINT_MISMATCH`. |
| `PATCH /api/sprint/project/{id}/stop` | Closes the project's active sprint and records its final scope. It can close a sprint after all its issues have been removed. |

Assignment to a finished sprint and attempts to restart it return HTTP 409 with `SPRINT_ALREADY_FINISHED`.

For example, a sprint starts with one issue and that issue is removed before closure. The finished summary returns `initialIssueCount: 1` and zero for `totalIssues`, both issue counts, and both point totals.

## Completion, estimates, and data sources

- **Completion.** Only `DONE` counts as completed. An issue without a status counts as uncompleted. For a finished sprint, the same classification is stored in each snapshot's `completed` flag.
- **Estimation.** The numeric value in `Issue.estimation` represents story points. A missing estimate contributes zero points to a sum. The issue still contributes to the appropriate count. The current model does not enforce a minimum or maximum estimate.
- **Planned or active sprint.** The service reads only the issues currently assigned to the requested sprint and uses their current status and estimate. An empty scope returns zero counts and point totals.
- **Finished sprint.** The service reads only snapshots for the requested sprint and uses the estimates and completion flags recorded at closure. Later edits or deletion of the original issues do not change these metrics. The report does not reconstruct the history of estimate edits within the sprint, and tasks removed before closure are outside the final scope.

## Implementation and database schema

| Component | Responsibility |
|---|---|
| `SprintAnalyticsRestController` | Handles the summary request and delegates to `SprintSummaryService`. |
| `SprintSummaryServiceImpl` | Looks up the sprint, counts initial scope events and computes the metrics from current issues or final snapshots. |
| `SprintSummaryDTOMapper` and `SprintSummaryDTO` | Combine sprint metadata and computed metrics into the JSON response. |
| `SprintServiceImpl.startSprint()` and `stopSprint()` | Record the initial scope at start and capture final metrics data at closure. |
| `SprintFinalSnapshotReader` | Reads final snapshot rows for summary and charts and distinguishes a recorded empty final scope from missing historical data. |

`stopSprint()` creates a `SprintIssueSnapshot` for each issue still assigned to the sprint before detaching the issues and resetting unfinished issues to `TO_DO`. Each row stores the sprint ID, issue ID and name, estimate, completion flag, status name, completion time when available, and snapshot time. Closure also sets `Sprint.endDate` and `Sprint.finalSnapshotRecordedAt` in the same transaction, including when there are no snapshot rows to insert.

The existing Hibernate schema update setting (`spring.jpa.hibernate.ddl-auto: update`) manages the `sprint_issue_snapshot` table and the `sprint.end_date` and `sprint.final_snapshot_recorded_at` columns at application startup. The initial count reuses the `sprint_scope_event` table. Older sprint records may have a null marker. Existing snapshot rows are sufficient to report those sprints. There is no backfill that reconstructs missing snapshots or start events.

**Current limitation in comparison and CSV.** A recorded empty final scope is supported by the individual summary. The comparison service still rejects an empty snapshot list even if the closure marker exists, so comparison and CSV can return HTTP 409 for a project containing such a sprint.

## Verification

Run the following with JDK 21 from the repository root:

```bash
mvn verify
```

- `SprintSummaryServiceTest` covers an empty sprint, uncompleted issues, missing estimates, sprint lookup errors, and reading final snapshots.
- `SprintAnalyticsRestControllerIntegrationTest` covers response fields and HTTP errors, sprint lifecycle and scope changes, isolation between sprints, final metrics after editing or deleting issues, and closing a sprint after removing its last issue.
- `SprintServiceTest` checks that starting a sprint without issues is rejected.

The project-wide JaCoCo report is generated at `target/site/jacoco/index.html`. The build enforces at least 75% instruction coverage of production code within the configured scope. The measurement excludes the application entry point, Spring configuration and Lombok-generated methods.

The verification run passed 237 tests with 86.17% instruction coverage (4,554 of 5,285 instructions).
