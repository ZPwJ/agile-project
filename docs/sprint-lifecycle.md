# Sprint lifecycle

A sprint goes through three states. Finished sprints are kept in the database so they can be used for reports and statistics.

```mermaid
stateDiagram-v2
    [*] --> Planned: POST /api/sprint
    Planned --> Active: PATCH /api/sprint/start/{id}
    Active --> Finished: PATCH /api/sprint/project/{id}/stop
    Planned --> [*]: DELETE /api/sprint/{id}
    Finished --> Finished: read-only
```

| State | `active` | `is_done` |
|---|---|---|
| Planned | `false` | `false` |
| Active | `true` | `false` |
| Finished | `false` | `true` |

## Dates

| Column (`sprint`) | Entity field | API field (`SprintDTO`) | Meaning | Set by |
|---|---|---|---|---|
| `start_date` | `startDate` | `startTime` | **Planned** start date | the user on create / update; if empty, filled with the start moment when the sprint is started |
| `started_at` | `startedAt` | `startedAt` (read-only) | Actual start | `startSprint` |
| `ended_at` | `endedAt` | `endedAt` (read-only) | Actual end | `stopSprint` |

- The names `start_date` / `startTime` were kept on purpose so the existing API does not change. They always mean the planned date. Use `started_at` for the actual start.
- `started_at` and `ended_at` are in **UTC**. They come from the injected `java.time.Clock` (`ClockConfiguration`, `Clock.systemUTC()`), never from the time zone of the machine running the application. Tests use a fixed UTC clock from `TestConfiguration`.
- `startedAt` and `endedAt` are ignored when sent in a create / update request.

### Sprints from before migration V2

`V2__sprint_actual_start_and_end.sql` adds `started_at` and `ended_at` **without backfill**. The planned date is not a reliable substitute for the actual start, so:

- a sprint that was already active when V2 was applied keeps `started_at = NULL`, also after it is stopped,
- sprints stopped before V2 do not exist (they used to be deleted).

Reports must treat `started_at = NULL` as "actual start unknown".

## Stopping a sprint

`PATCH /api/sprint/project/{id}/stop`:

1. Issues in status `DONE` are detached from the sprint.
2. Other issues are detached and moved back to `TO_DO` (they return to the backlog).
3. The sprint is kept with `active = false`, `is_done = true` and `ended_at` set to the current time.

Which issues were in the sprint at the end is not stored yet. It will be covered by the sprint history / event log task.

## Finished sprint is read-only

Every operation that changes a finished sprint throws `FinishedSprintModificationException` with the message `ExceptionMessages.FINISHED_SPRINT_IS_READ_ONLY`. The check runs right after the sprint is loaded, before any other validation.

| Operation | Endpoint | Finished sprint |
|---|---|---|
| start | `PATCH /api/sprint/start/{id}` | rejected |
| update | `PUT /api/sprint` | rejected |
| delete | `DELETE /api/sprint/{id}` | rejected |
| add issue | `POST /api/sprint/{sprintID}/issue/{issueID}` | rejected |
| remove issue | `DELETE /api/sprint/{sprintID}/issue/delete/{issueID}` | rejected |
| stop | `PATCH /api/sprint/project/{id}/stop` | not applicable, only the active sprint is stopped |
| change issue status | issue endpoints | already rejected, the sprint is not active |

A finished sprint cannot be restarted. If a sprint was stopped by mistake, create a new one.

There is no dedicated HTTP mapping for this exception yet, so the API currently answers with `500` and the message. Mapping it to a proper status is a separate task.

Finished sprints still count for sprint name uniqueness within a project (`existsByNameAndProject`).
