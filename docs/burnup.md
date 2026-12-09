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
- Sum of estimations of issues that are completed and whose completion moment is not