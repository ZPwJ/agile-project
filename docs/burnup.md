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
| `scopeHistoryAvailable` | boolean | `true` if `totalScope` was calculated from recorded scope events. `false` if the sprint has no scope events and `totalScope` is a constant value. |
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
- The first point is the start of the sprint: the earliest `START` scope event, or `startDate` of the sprint if there are no scope events.
- Next come the midnights (UTC) between the start and the end, one per day.
- The last point is the end of the sprint: `endDate` for a finished sprint, the current time for a sprint in progress.
- If the end would be before the start, the series has one point (the start).

### Completed work (`completedWork`)
- Sum of estimations of issues that are completed and whose completion moment is not after `timestamp`.
- Only issues of the requested sprint are used: current issues for an unfinished sprint, snapshots for a finished one.
- An issue with no estimation counts as 0 points but still exists in the sprint.
- A completed issue without a completion date (old data) is counted only from the end of the sprint. A completion date is not invented.

### Total scope (`totalScope`)
- Calculated from scope events (`SprintScopeEvent`): `START` and `ADDED` add the estimation, `REMOVED` subtracts it, from the moment of the event.
- The result is never negative.
- If the sprint has no scope events, `totalScope` is a constant equal to the sum of estimations of the sprint issues and `scopeHistoryAvailable` is `false`.

## Scope change policy
1. An issue added to a sprint in progress increases the scope from the moment it was added.
2. An issue removed from a sprint in progress decreases the scope from the moment it was removed. It is not counted as completed work.
3. The estimation used for scope is the estimation recorded in the event. Later estimation changes are not reconstructed.
4. An issue counts as completed no earliest than the moment it entered the scope (the latest `START` or `ADDED` event). A removed and re-added issue is treated as entering the scope at the re-add time.
5. Scope events of other sprints are ignored.

## Limitations
- The application does not store the history of estimation changes. `completedWork` uses the current estimation of an issue (or the snapshot value for a finished sprint), while `totalScope` uses the estimation from the scope event. If an estimation was edited after the event, the two values can differ slightly.
- Sprints started before scope events were introduced have no scope history (`scopeHistoryAvailable = false`). Their chart shows a flat scope line.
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