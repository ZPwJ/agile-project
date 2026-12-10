# agile Project

**A Scrum project management web application** for organizing product backlogs, planning sprints, tracking work on a Kanban board, and managing project collaboration with secure, role-based access control.

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-Backend-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/PostgreSQL-Database-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL" />
  <img src="https://img.shields.io/badge/Docker-Containerized-2496ED?logo=docker&logoColor=white" alt="Docker" />
  <img src="https://img.shields.io/badge/OpenAPI-API%20Documentation-6BA539?logo=openapiinitiative&logoColor=white" alt="OpenAPI" />
</p>

---

## Table of Contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Prerequisites](#prerequisites)
- [Getting Started](#getting-started)
- [Authentication](#authentication)
- [Database Migrations](#database-migrations)
- [Sprint Analytics](#sprint-analytics)
- [Testing and Coverage](#testing-and-coverage)

## Overview

Agile Project provides a centralized workspace for managing Scrum projects, from maintaining the product backlog to tracking sprint execution.

The application separates business API responsibilities from authentication and authorization, using dedicated services and PostgreSQL databases for application and identity data.

## Features

- **Product Backlog Management** — Organize and maintain the work planned for a project.
- **Sprint Planning** — Manage sprints and their associated backlog items.
- **Kanban Board** — Visualize sprint work and track progress through a board-style interface.
- **Project Management** — Organize projects and their related resources.
- **Issue Management** — Create and manage issues throughout the development workflow.
- **Comments** — Support collaboration through issue-related discussions.
- **Role-Based Access Control** — Protect resources using a separate authentication and authorization server.
- **REST API** — Expose application functionality through a documented HTTP API.
- **OpenAPI Documentation** — Explore endpoints and authorize API requests using JWT bearer tokens.

## Architecture

The application consists of a resource server, a dedicated authentication server, and separate PostgreSQL databases.

```mermaid
flowchart TB
    User["User / API Client"]
    Docs["OpenAPI UI"]
    Auth["Keycloak :8080"]
    API["Agile Resource Server<br/>REST API :8081"]
    AppDB[("Application PostgreSQL")]
    AuthDB[("Authentication PostgreSQL")]

    User --> API
    User --> Auth
    Docs --> API
    Docs -. "Obtain JWT" .-> Auth
    API -. "Validate access token" .-> Auth
    API --> AppDB
    Auth --> AuthDB
```

### Components

| Component | Responsibility | Local endpoint |
|---|---|---|
| `agile-server` | Spring Boot resource server and REST API | `http://localhost:8081` |
| `auth-server` | Authentication and authorization infrastructure | `http://localhost:8080` |
| Application PostgreSQL | Stores application data | Internal Docker network |
| Authentication PostgreSQL | Stores authentication-related data | Internal Docker network |

The services and databases are orchestrated through Docker Compose.

### Package structure

The code in `io.github.student.agile` is split by feature, not by layer. Each package holds the entity, repository, service, controller, DTOs and mappers of one feature:

| Package | Contents |
|---|---|
| `issue` | issues, their Envers audit history (`issue_aud`) and issue endpoints |
| `sprint` | sprints and sprint endpoints |
| `analytics` | sprint report, burndown, burnup, comparison and CSV export |
| `project` | projects, backlogs and project members |
| `comment` | issue comments |
| `commitment` | Definition of Done rules |
| `dictionary` | issue types, statuses and priorities |
| `user` | current user and user lookup |
| `common` | shared base entity (`Auditable`), utilities and `common.exception` (API errors and their handler) |
| `config`, `security` | Spring configuration (auditing, OpenAPI, Keycloak JWT) |

Classes are package-private by default. `public` stays only on what another package uses: entities in relations, repositories and services called from other features, DTOs those services return, and exceptions.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend runtime |
| Spring Boot | Backend application framework |
| PostgreSQL | Relational database |
| Docker | Containerization |
| Docker Compose | Local multi-service orchestration |
| JWT / Bearer Authentication | API request authentication |
| OpenAPI | REST API documentation |

*The stack above reflects the technologies identified in the project configuration. Additional frameworks and libraries may be present in the individual modules.*

## Prerequisites

Before starting, ensure you have:

- [Docker](https://docs.docker.com/get-docker/)
- [Docker Compose](https://docs.docker.com/compose/)

**Java 21 is only required if you want to run the Spring Boot module directly on your machine rather than inside Docker.**

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd agile-project
```

Replace `<repository-url>` with the URL of your Git repository.

### 2. Configure the environment

`compose.yaml` reads passwords from a `.env` file in the repository root (ignored by Git). Create it with:

```dotenv
POSTGRES_PASSWORD=agile
SPRING_DATASOURCE_PASSWORD=agile
AUTH_DB_POSTGRES_PASSWORD=auth
KC_DB_PASSWORD=auth
KEYCLOAK_ADMIN_PASSWORD=admin
AUTH_SERVER_CLIENT_SECRET=agile-project-secret
SONAR_DB_PASSWORD=sonar
```

- `POSTGRES_PASSWORD` and `SPRING_DATASOURCE_PASSWORD` must be equal (application database).
- `AUTH_DB_POSTGRES_PASSWORD` and `KC_DB_PASSWORD` must be equal (Keycloak database).
- `AUTH_SERVER_CLIENT_SECRET` must match the client secret in `infrastructure/auth-server/realm-export.json` (`agile-project-secret`).
- The values above are local development defaults only.

### 3. Start the application

Run the following command from the repository root:

```bash
docker compose -f compose.yaml up --build
```

Docker Compose builds and starts the application services and their database containers.

To run the stack in the background:

```bash
docker compose -f compose.yaml up --build -d
```

### 4. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server | [http://localhost:8081](http://localhost:8081) |
| Authentication server | [http://localhost:8080](http://localhost:8080) |
| OpenAPI UI | [http://localhost:8081/docs.html](http://localhost:8081/docs.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

The API may require authentication for protected endpoints.

### 5. Stop the application

```bash
docker compose -f compose.yaml down
```

To remove the containers and associated Compose-managed volumes, use:

```bash
docker compose -f compose.yaml down -v
```

**Warning:** The `-v` option removes associated volumes and can permanently delete locally stored database data.

## Authentication

Agile Project uses a separate authentication and authorization server to issue access tokens for protected API requests.

### Realm configuration

The authentication server imports its initial realm configuration from:

```text
infrastructure/auth-server/realm-export.json
```

The imported configuration defines the following realm and client:

| Setting | Value |
|---|---|
| Realm | `agile-project` |
| Client ID | `agile-project-server` |
| Token endpoint | `http://localhost:8080/realms/agile-project/protocol/openid-connect/token` |

### Sample accounts

The realm export creates two users:

| Username | Password |
|---|---|
| `admin@agile.local` | `admin123` |
| `developer@agile.local` | `dev123` |

## Database Migrations

Database schema and initial dictionary data (`issue_status`, `issue_type`, `issue_priority`) are managed by **Flyway** (`src/main/resources/db/migration`).

- Hibernate runs with `spring.jpa.hibernate.ddl-auto: validate` (schema changes must be added as new Flyway SQL migrations, e.g. `V2__...`, `V3__...`).
- For local Docker runs via `compose.yaml`, provide required database and Keycloak credentials in a local `.env` file (ignored by Git).
- For unit/integration tests running on in-memory H2 (`src/test/resources/application.yml`), Flyway is disabled (`spring.flyway.enabled: false`) and Hibernate uses `create-drop`.

## Sprint Analytics

### Dates and times

Timestamps in JSON responses (`startDate`, `endDate`, `closedAt`) are ISO-8601 strings with a UTC offset, such as `2026-11-17T09:00:00+01:00`. The offset can differ between environments, so convert timestamps to the same instant before comparing them. The `timestamp` field in error responses is always in UTC, with milliseconds and a `Z` suffix (`2026-12-09T10:15:30.123Z`).

Chart points (`date` in burndown and burnup) and the `from` and `to` filters are plain dates in `YYYY-MM-DD` format, with no time or zone.

CSV exports write timestamps in the same format as JSON, such as `2026-11-17T09:00:00+01:00`. An empty field means the date is not set.

### Sprint report

`GET /api/analytics/sprints/{sprintId}/report` returns a summary of one sprint:

```json
{
  "id": 7,
  "name": "Sprint 3",
  "projectId": 1,
  "startDate": "2026-11-17T09:00:00+01:00",
  "endDate": "2026-12-01T16:30:00+01:00",
  "initialIssueCount": 5,
  "doneCount": 4,
  "notDoneCount": 2,
  "velocity": 21,
  "remainingEstimation": 8,
  "unit": "STORY_POINTS"
}
```

| Field | Meaning |
|---|---|
| `initialIssueCount` | issues in the sprint at `startDate` |
| `doneCount` / `notDoneCount` | issues in the sprint at its end, split by status |
| `velocity` | sum of estimations of done issues |
| `remainingEstimation` | sum of estimations of issues not done |
| `unit` | estimation unit used in the project (`STORY_POINTS` or `HOURS`) |

Errors: unknown sprint → `404`, non-numeric id → `400` (body: `status`, `message`, `timestamp`).

### Report rules

- **Done** means status `DONE` only; every other status counts as not done.
- **Estimation unit:** issue estimations use `{ "value": 5, "unit": "STORY_POINTS" }` (`STORY_POINTS` or `HOURS`); the first estimated issue in a project sets the unit for the entire project and cannot be mixed later.
- **Issues without estimation** are counted in `doneCount` / `notDoneCount` but add `0` points.
- **Source of data:** the report is computed from Hibernate Envers audit history (`issue_aud` and `revinfo` — every change of an issue's sprint, status or estimation creates a revision).
  - Start state = each issue's latest revision at or before `startDate`.
  - End state = latest revision at or before `closedAt` for a closed sprint, or now for an active one.
- **Closing a sprint** (`stopSprint`) stores its closing moment in `sprint.closed_at`. Unfinished issues moved back to the backlog at that moment still count as `notDone`.
- **Scope changes during the sprint:** issues added after the start are counted in the result but not in `initialIssueCount`; issues removed before closing are not counted at all.
- **Estimation changes after closing** do not change the report of a closed sprint (estimations are taken from audit history at `closedAt`).
- **Sprints without history** (data from before migration `V5`, when Envers auditing replaced manual `issue_history` without migrating legacy rows) are reported from the issues currently assigned to the sprint, and `initialIssueCount` equals their number.
- **Planned start date:** if `startDate` was set before the sprint was actually started, the start state is taken at that planned date.

### Burndown

`GET /api/analytics/sprints/{sprintId}/burndown` returns data for a burndown chart:

```json
{
  "unit": "STORY_POINTS",
  "points": [
    { "date": "2026-11-17", "remaining": 21 },
    { "date": "2026-11-18", "remaining": 16 }
  ]
}
```

Rules:

- `remaining` = sum of estimations of issues that are in the sprint and not `DONE` (equivalent to start − done, adjusted by scope changes). It is never below `0`; issues without estimation add `0`.
- The first point (day of `startDate`) is the **start point**: the state at `startDate` taken from Envers audit history (`issue_aud`). Each following day shows the state at the end of that day.
- One point per day, up to `endDate`, or up to today if the sprint has no `endDate` or is still running before it. A closed sprint ends at `closedAt`.
- **Scope changes** (`addIssueToSprint` / `deleteIssueFromSprint`) change `remaining` from the day of the change onward. Unfinished issues moved back to the backlog on close still count on the last day.
- Sprint not started (no `startDate`) → empty `points`. Sprint without history (data from before `V5`) → flat line equal to the sum of current estimations.
- Unknown sprint → `404`, non-numeric id → `400`.

### Burnup

`GET /api/analytics/sprints/{sprintId}/burnup` returns data for a burnup chart:

```json
{
  "unit": "STORY_POINTS",
  "points": [
    { "date": "2026-11-17", "completed": 0, "totalScope": 21 },
    { "date": "2026-11-18", "completed": 5, "totalScope": 21 },
    { "date": "2026-11-19", "completed": 8, "totalScope": 29 }
  ]
}
```

| Field | Meaning |
|---|---|
| `completed` | sum of estimations of `DONE` issues of this sprint, cumulative up to that day |
| `totalScope` | sum of estimations of all issues in the sprint on that day (done and not done) |

Rules:

- **Only issues of this sprint** are counted. An issue assigned to another sprint (or moved there) does not affect the result.
- **Days** are the same as in the burndown (shared code): the first point is the start point (state at `startDate`), each following day shows the state at the end of that day; the last day is `endDate`, today, or `closedAt` for a closed sprint.
- **`totalScope` comes from Envers audit history (`issue_aud`)**, so it includes scope changes: issues added with `addIssueToSprint` raise it from the day of the change, issues removed with `deleteIssueFromSprint` lower it from that day. Unfinished issues moved back to the backlog on close still count on the last day.
- `completed` grows as issues become `DONE`. It is computed from the state of each day, so it would drop only if a done issue was reopened or removed from the sprint. Issues without estimation add `0`; neither value is ever below `0`.
- `completed + remaining` (from the burndown) always equals `totalScope` for the same day.
- **No history** (sprint with data from before migration `V5`): the scope over time is unknown, so `totalScope` is `null` in every point. `completed` is then a flat line equal to the sum of estimations of the currently `DONE` issues of the sprint, because completion dates are unknown.
- Sprint not started (no `startDate`) → empty `points`. Unknown sprint → `404`, non-numeric id → `400`.

### Sprint comparison

`GET /api/analytics/projects/{projectId}/sprint-comparison?from=YYYY-MM-DD&to=YYYY-MM-DD` returns a chronological comparison of sprints in a project:

~~~json
{
  "projectId": 1,
  "totalVelocity": 34,
  "averageVelocity": 17.0,
  "sprints": [
    {
      "sprintId": 7,
      "sprintName": "Sprint 3",
      "startDate": "2026-11-17T09:00:00+01:00",
      "endDate": "2026-12-01T16:30:00+01:00",
      "closedAt": "2026-12-01T16:30:00+01:00",
      "active": false,
      "isDone": true,
      "initialIssueCount": 5,
      "doneCount": 4,
      "notDoneCount": 1,
      "totalIssues": 5,
      "velocity": 21,
      "remainingEstimation": 3,
      "unit": "STORY_POINTS",
      "completionRate": 80.0
    }
  ]
}
~~~

| Field | Meaning |
|---|---|
| `sprints` | project sprints sorted chronologically by `startDate` (sprints without `startDate` last) |
| `totalVelocity` | sum of `velocity` across all returned sprints |
| `averageVelocity` | mean `velocity` across returned sprints (`0.0` when `sprints` is empty) |
| `totalIssues` | `doneCount + notDoneCount` for a given sprint |
| `completionRate` | `(doneCount / totalIssues) * 100` (`0.0` when `totalIssues == 0`) |

Rules:

- **Date filtering (`from`, `to`):** both parameters are optional ISO dates (`YYYY-MM-DD`). When at least one filter is provided, sprints without `startDate` are excluded and only sprints that overlap `[from, to]` (inclusive) are returned. A sprint runs from the day of its `startDate` to the day of its `closedAt`, or of its `endDate` if it was not closed; with neither, it covers only its start day. For example, a sprint from 2026-11-25 to 2026-12-05 is returned for `from=2026-12-01`.
- Unknown project → `404`, `from > to` or invalid date format → `400`.
- Performance: the sprints of a project are loaded in one query, and the issue audit history in one query per sprint, never one per issue. The response time grows with the number of sprints in the project, which is fine for typical projects with tens of sprints.

### CSV export

- `GET /api/analytics/sprints/{sprintId}/report/export?format=csv` downloads a CSV report for a single sprint (`Content-Type: text/csv;charset=UTF-8`, `Content-Disposition: attachment; filename="sprint-{sprintId}-report.csv"`).
- `GET /api/analytics/projects/{projectId}/sprint-comparison/export?from=YYYY-MM-DD&to=YYYY-MM-DD&format=csv` downloads a CSV table comparing sprints in a project (`Content-Disposition: attachment; filename="project-{projectId}-sprint-comparison.csv"`).

Rules:

- `format` defaults to `csv`; any other value returns `400`.
- The comparison export has the columns `sprintId,sprintName,projectId,startDate,endDate,closedAt,active,isDone,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,estimationUnit,completionRate`, one row per sprint, in the same order as the JSON comparison.
- `from` and `to` filter the export the same way as `/sprint-comparison`. A project with no matching sprints gives a file with the header row only.
- Values containing commas, quotes, or newlines are escaped according to RFC 4180.
- Unknown sprint / project → `404`, `from > to` → `400`.

## Testing and Coverage

Tests run on in-memory H2 and need neither Docker nor the `.env` file:

```bash
./mvnw verify
```

`verify` runs all unit and integration tests, generates the JaCoCo report and enforces the coverage threshold. `./mvnw test` runs tests only and skips the coverage check.

- **Report:** `target/site/jacoco/index.html` (also `jacoco.xml` and `jacoco.csv` in the same folder).
- **Threshold:** `jacoco:check` in `pom.xml` fails the build when **instruction coverage** of the whole project (`BUNDLE`) drops below **75%**.
- **Scope:** production classes in `src/main/java`, except the packages `config` (auditing, OpenAPI) and `security` (Keycloak JWT setup). They hold Spring configuration only, with no project logic, and are excluded in the JaCoCo plugin configuration in `pom.xml`.
- **Result:** 157 tests, 0 failures; instruction coverage **80.6%** (3484 / 4323 instructions).
