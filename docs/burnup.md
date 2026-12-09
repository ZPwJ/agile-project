# Sprint Burnup Data (WF-4)

## Purpose
The burnup endpoint returns ordered data points that a client can use to draw a burnup chart for a single sprint.
The backend does not render the chart.

## Endpoint
`GET /api/analytics/sprints/{sprintId}/burnup`

Requires an authenticated user (same as other analytics endpoints).

## Response
| Field | Type | Meaning |
|---|---|---|
| `sprintId` | integer | Identifier of the sprint. |
| `unit` | string | Unit of `completedWork` and `totalScope`. Currently always `STORY_POINTS`. |
| `scopeHistoryAvailable` | boolean | `true` if `totalScope` was calculated from recorded scope events (the sprint has a `START` event). `false` if the sprint has no `START` event (no or only partial history) and `totalScope` is a constant value. |
| `points` | array | Data points in chronological order (oldest first). Empty if the sprint has no known start. |
| `points[].timestamp` | string | Moment of the point, ISO-8601 in UTC, e.g. `2026-12-01T09:00:00Z`. |
| `points[].completedWork` | integer | Cumulative estimation of issues completed up to `timestamp`. Never decreases. |
| `points[].totalScope` | integer | Total estimation of the sprint scope at `timestamp`. Never negative. |

Example:
```json
{
  "sprintId": 20,
  "unit": "STORY_POINTS",
  "scopeHistoryAvailable": true,
  "points": [
    { "timestamp": "2026-12-01T09:00:00Z", "completedWork": 0, "totalScope": 8 },
    { "timestamp": "2026-12-02T00:00:00Z", "completedWork": 0, "totalScope": 8 },
    { "timestamp": "2026-12-03T00:00:00Z", "completedWork": 5, "totalScope": 8 },
    { "timestamp": "2026-12-03T12:00:00Z", "completedWork": 5, "totalScope": 8 }
  ]
}
```

## Errors
Errors use the common format (`error`, `message`, `status`).

| Case | Status | `error` |
|---|---|---|
| Sprint does not exist | 404 | `SPRINT_NOT_FOUND` |
| Finished sprint without issue snapshots | 409 | `SPRINT_SNAPSHOT_NOT_FOUND` |
| `sprintId` is not a number | 400 | - |

## Calculation rules

### Time axis
- The first point is the start of the sprint: the earliest `START` scope event, or `startDate` of the sprint if there is no `START` event.
- Next come the midnights (UTC) between the start and the end, one per day.
- The last point is the end of the sprint: `endDate` for a finished sprint, the current time for a sprint in progress.
- If the end would be before the start, the series has one point (the start).

### Completed work (`completedWork`)
- Sum of estimations of issues that are completed and whose completion moment is not after `timestamp`.
- The estimation of an issue is the one recorded in its latest `START` or `ADDED` scope event, so it is the same value that was added to `totalScope`. The current estimation of the issue (or the snapshot value for a finished sprint) is used only if the issue has no such event, or if the sprint has no `START` event.
- Only issues of the requested sprint are used: current issues for an unfinished sprint, snapshots for a finished one.
- An issue with no estimation counts as 0 points but still exists in the sprint.
- A completed issue without a completion date (old data) is counted only from the end of the sprint. A completion date is not invented.

### Total scope (`totalScope`)
- The scope is the sum of estimations of the issues that are in the sprint at `timestamp`, calculated from scope events (`SprintScopeEvent`) in chronological order.
- `START` and `ADDED` put an issue in the scope with the estimation recorded in the event. `REMOVED` takes the issue out with exactly the estimation that was added, not with the estimation stored on the `REMOVED` event.
- A `REMOVED` event of an issue that is not in the scope is ignored.
- The result is never negative, and an empty sprint has scope 0.
- If the sprint has no `START` scope event (no history, or only a partial one, e.g. `ADDED` after the sprint was started before history existed), `totalScope` is a constant equal to the sum of estimations of the sprint issues and `scopeHistoryAvailable` is `false`.

## Scope change policy
1. An issue added to a sprint in progress increases the scope from the moment it was added.
2. An issue removed from a sprint in progress decreases the scope from the moment it was removed, by the estimation it had added. Editing the estimation between adding and removing does not change this. A removed issue is not counted as completed work.
3. The estimation used for scope and for completed work is the estimation recorded in the latest `START` or `ADDED` event of the issue. Later estimation changes are not reconstructed.
4. An issue counts as completed no earlier than the moment it entered the scope (the latest `START` or `ADDED` event). A removed and re-added issue is treated as entering the scope at the re-add time, with the estimation of the re-add.
5. Scope events of other sprints are ignored.
6. If the sprint has no `START` event, scope events are not used at all: the scope is constant and completion moments are not shifted by `ADDED` events.

## Limitations
- The application does not store the history of estimation changes. An estimation edited after the issue entered the scope is ignored, so `completedWork` and `totalScope` always use the same value for an issue. Issues without a scope event use their current estimation.
- Sprints started before scope events were introduced have no `START` event (`scopeHistoryAvailable = false`), even if later `ADDED` or `REMOVED` events exist. Their chart shows a flat scope line.
- An issue deleted from the application while it was in an active sprint does not produce a `REMOVED` event, so its estimation stays in the scope. This is outside the burnup calculation.
- Points are calculated at day boundaries in UTC.

## Implementation map
| Element | File |
|---|---|
| Endpoint | `resource/controller/SprintBurnupRestController.java` |
| Service interface | `resource/service/SprintBurnupService.java` |
| Calculation logic | `resource/service/SprintBurnupServiceImpl.java` |
| Data source (shared with summary) | `resource/service/SprintAnalyticsDataProvider.java` |
| Response DTOs | `resource/dto/SprintBurnupDTO.java`, `resource/dto/BurnupPointDTO.java` |
| Unit tests | `service/SprintBurnupServiceTest.java` |
| Integration tests | `integration/SprintBurnupRestControllerIntegrationTest.java` |