# Sprint Burndown (WF-3)

## Purpose
The burndown endpoint returns ordered data points that a client can use to draw a burndown chart for a single sprint.
Each point shows the remaining work in story points. The backend does not render the chart and does not return the ideal line; the client can calculate it from the first point and the sprint dates.

## Endpoint
`GET /api/analytics/sprints/{sprintId}/burndown`

Requires an authenticated user (same as other analytics endpoints).

## Response
| Field | Type | Meaning |
|---|---|---|
| `sprintId` | integer | Identifier of the sprint. |
| `sprintName` | string | Name of the sprint. |
| `projectId` | integer | Identifier of the project. |
| `startDate` | string | `startDate` of the sprint, ISO-8601. |
| `endDate` | string | `endDate` of the sprint, ISO-8601. `null` for a sprint in progress. |
| `estimationUnit` | string | Unit of `remainingWork`. Currently always `STORY_POINTS`. |
| `historyComplete` | boolean | `true` if the points were calculated from recorded scope events. `false` if the scope history is missing or incomplete and only the first and the last point are returned (see Sprints without complete scope history). |
| `points` | array | Data points in chronological order (oldest first). |
| `points[].date` | string | Moment of the point, ISO-8601 in UTC, e.g. `2026-12-01T09:00:00Z`. |
| `points[].type` | string | `START`, `END_OF_DAY` or `CURRENT` (see Time axis). |
| `points[].remainingWork` | integer | Estimation of sprint issues that are in the sprint scope and not completed at `date`. Never negative (see Remaining work). |

Example (sprint in progress, request sent on `2026-12-03T12:00:00Z`; a 5-point issue was completed on `2026-12-02T10:00:00Z`, a 3-point issue is still in progress):
```json
{
  "sprintId": 20,
  "sprintName": "Sprint 1",
  "projectId": 10,
  "startDate": "2026-12-01T09:00:00Z",
  "endDate": null,
  "estimationUnit": "STORY_POINTS",
  "historyComplete": true,
  "points": [
    { "date": "2026-12-01T09:00:00Z", "type": "START", "remainingWork": 8 },
    { "date": "2026-12-02T00:00:00Z", "type": "END_OF_DAY", "remainingWork": 8 },
    { "date": "2026-12-03T00:00:00Z", "type": "END_OF_DAY", "remainingWork": 3 },
    { "date": "2026-12-03T12:00:00Z", "type": "CURRENT", "remainingWork": 3 }
  ]
}
```

## Errors
Errors use the common format (`error`, `message`, `status`).

| Case | Status | `error` |
|---|---|---|
| Sprint does not exist | 404 | `SPRINT_NOT_FOUND` |
| Sprint was not started (not active and not finished) | 409 | `SPRINT_NOT_STARTED` |
| Finished sprint without issue snapshots | 409 | `SPRINT_SNAPSHOT_NOT_FOUND` |
| `sprintId` is not a number | 400 | - |

`SPRINT_NOT_STARTED` is handled by `ApiExceptionHandler` (`SprintNotStartedException`).

## Data sources
- `Issue.completedAt` is set in `IssueServiceImpl.changeIssueStatus(...)` when an issue moves to `DONE`. It is copied to `SprintIssueSnapshot.completedAt` in `stopSprint()`.
- `SprintScopeEvent` records changes of the sprint scope:
  - `START` for every sprint issue in `startSprint()`,
  - `ADDED` in `addIssueToSprint()` when the sprint is active,
  - `REMOVED` in `deleteIssueFromSprint()` when the sprint is active and the issue belongs to it,
  - `REMOVED` in `IssueServiceImpl.deleteIssue()` when the deleted issue belongs to an active sprint.

  Each event stores the issue estimation at the moment of the event (`null` is stored as `0`).
- Time is taken from the `Clock` bean (`ClockConfiguration`, UTC).
- `SprintAnalyticsDataProvider` (shared with burnup, WF-4) returns the sprint, its issues and its scope events. A finished sprint uses snapshots, other sprints use current issue assignments.

## Database changes
The project does not use migration scripts. The schema is updated by Hibernate (`spring.jpa.hibernate.ddl-auto: update`) when the application starts, so no manual steps are needed.

| Table | Change |
|---|---|
| `issue` | New nullable column `completed_at`. |
| `sprint_issue_snapshot` | New nullable column `completed_at`. |
| `sprint_scope_event` | New table: `sprint_scope_eventid` (primary key, sequence `sprint_scope_event_seq`), `sprint_id`, `issue_id`, `type` (`START`, `ADDED`, `REMOVED`, stored as text), `estimation`, `occurred_at`. All columns are `NOT NULL`. |

Existing rows are not changed: `completed_at` stays `null` for issues completed earlier, and sprints started earlier have no scope events or only part of them (see Sprints without complete scope history).

## Calculation rules

### Time axis
- The first point (`START`) is the start of the sprint: the earliest `START` scope event, or `startDate` of the sprint if there are no `START` events.
- Next come `END_OF_DAY` points at every midnight (UTC) between the start and the end. A point at midnight shows the state at the end of the previous day.
- The last point is the end of the sprint:
  - finished sprint: `endDate`, type `END_OF_DAY`,
  - sprint in progress: the current time, type `CURRENT`.
- If the end would be before the start, the series has one point (`START`).
- The time axis is the same as in the burnup chart, so both charts can be drawn together.

### Remaining work (`remainingWork`)
- Only issues with status `DONE` are completed.
- An issue is in the sprint scope at `date` if its last scope event up to `date` is `START` or `ADDED`.
- Each issue uses one estimation: the one recorded in the event that put it into the scope.
- An issue is completed at `date` if its `completedAt` is not after `date`.
- `remainingWork` = sum of the estimations of issues that are in the scope and not completed.
- An issue without estimation counts as `0` points.
- A sprint without estimated issues returns all points with `remainingWork = 0`.
- `remainingWork` is never negative. `Issue.estimation` is not validated and can be negative; if the sum is below `0`, `0` is returned.

## Scope change policy
1. An issue added to a sprint in progress increases the remaining work from the moment it was added.
2. An uncompleted issue removed from a sprint in progress decreases the remaining work from the moment it was removed.
3. Removing an issue that is already completed does not change the remaining work. The completion time of a removed issue is read from `Issue.completedAt`.
4. An issue added to the sprint with status `DONE` does not change the remaining work.
5. An issue removed and added again uses the estimation from the new `ADDED` event.
6. Completing an issue decreases the remaining work by the same estimation that it entered the scope with.
7. Scope changes before the sprint start do not create events and do not change the initial scope.
8. `DONE` is a final status, so reopening an issue is not supported.
9. Deleting an issue that belongs to an active sprint (`DELETE /api/issue/{id}`) is treated like removing it from the sprint: a `REMOVED` event is recorded, so rule 2 applies. Rule 3 does not apply, because the deleted issue has no `completedAt` any more (see Limitations).

## Sprints without complete scope history
- The scope history is complete when the sprint has a `START` scope event (the same rule as in the burnup chart, WF-4).
- The history is incomplete for:
  - sprints started before scope events were introduced (no events),
  - sprints that were in progress when scope events were introduced (`ADDED` or `REMOVED` events without the `START` events).
- For such sprints only two points are returned and `historyComplete` is `false`:
  - `START`: the sum of the estimations of all sprint issues,
  - the last point: the sum of the estimations of uncompleted sprint issues.
- The sprint issues are the current issue assignments (sprint in progress) or the snapshots (finished sprint). Issues added or removed during the sprint cannot be recognized, so the `START` value is an approximation of the initial scope. `historyComplete = false` tells the client about it.
- Intermediate points are not invented.

## Limitations
- The application does not store the history of estimation changes. Estimation edits during the sprint are not visible on the chart.
- Issues completed before `completedAt` was introduced have `completedAt = null`. They are counted as completed only at the last point.
- The application does not store a planned end date of the sprint. The actual `endDate` (the moment `stopSprint()` was called) is used.
- Day boundaries are calculated in UTC.
- Scope events do not store the completion time of an issue. A completed issue deleted from an active sprint (`DELETE /api/issue/{id}`) loses its `completedAt`, so it is counted as remaining work until the moment it was deleted.
- Only the presence of a `START` event is checked. An issue deleted from an active sprint before deleting issues recorded `REMOVED` events stays in the scope of that sprint, and `historyComplete` is still `true`.

## Implementation map
| Element | File |
|---|---|
| Endpoint | `resource/controller/SprintBurndownRestController.java` |
| Service interface | `resource/service/SprintBurndownService.java` |
| Calculation logic | `resource/service/SprintBurndownServiceImpl.java` |
| Data source (shared with burnup) | `resource/service/SprintAnalyticsDataProvider.java` |
| Scope history | `resource/domain/SprintScopeEvent.java`, `resource/repository/SprintScopeEventRepository.java` |
| Response DTOs | `resource/dto/SprintBurndownDTO.java`, `resource/dto/BurndownPointDTO.java`, `resource/dto/BurndownPointType.java` |
| Not started error | `exception/definition/SprintNotStartedException.java` |
| Unit tests | `service/SprintBurndownServiceTest.java` |
| Integration tests | `integration/SprintBurndownRestControllerIntegrationTest.java` |
