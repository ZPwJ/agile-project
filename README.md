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
- [API Documentation](#api-documentation)
- [Useful URLs](#useful-urls)
- [Project Structure](#project-structure)
- [Security Notes](#security-notes)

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

### 2. Start the application

Run the following command from the repository root:

```bash
docker compose -f compose.yaml up --build
```

Docker Compose builds and starts the application services and their database containers.

To run the stack in the background:

```bash
docker compose -f compose.yaml up --build -d
```

### 3. Verify the services

Once the services have started, the main endpoints are:

| Service | URL |
|---|---|
| Resource server | [http://localhost:8081](http://localhost:8081) |
| Authentication server | [http://localhost:8080](http://localhost:8080) |
| OpenAPI UI | [http://localhost:8081/docs.html](http://localhost:8081/docs.html) |
| OpenAPI specification | [http://localhost:8081/api-docs](http://localhost:8081/api-docs) |

The API may require authentication for protected endpoints.

### 4. Stop the application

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

The realm

## Database Migrations

The database schema is managed by [Flyway](https://documentation.red-gate.com/fd). Migrations live in `src/main/resources/db/migration` and run automatically when the application starts.

| Migration | Content |
|---|---|
| `V1__baseline.sql` | Schema of the existing domain model and the dictionary data (`issue_status`, `issue_type`, `issue_priority`) |
| `V2__sprint_actual_start_and_end.sql` | Columns `sprint.started_at` and `sprint.ended_at` with the actual start and end of a sprint. `sprint.start_date` remains the **planned** start date. No backfill: sprints started before V2 keep `started_at = NULL`. |

Rules:

- Hibernate runs with `spring.jpa.hibernate.ddl-auto: validate`. It never changes the schema; it only checks that the entities match it.
- Every schema change is a new file `V<next-number>__<description>.sql`. Never edit a migration that has already been merged.
- Databases created before Flyway was introduced are marked as version 1 on the first start (`spring.flyway.baseline-on-migrate: true`), so `V1` is skipped there and only later migrations are applied.
- Unit and integration tests use an in-memory H2 database with `create-drop` and Flyway disabled. `FlywayBaselineMigrationTest` runs the migrations on H2 in PostgreSQL mode to check that they apply cleanly and match the entity model.

To start from a clean database:

```bash
docker compose -f compose.yaml down -v
docker compose -f compose.yaml up --build
```

## Sprint Charts (Burndown / Burnup)

Data for drawing burndown and burnup charts of a sprint (WF-3, WF-4). The backend returns data points only; it does not render charts.

| Endpoint | Returns |
|---|---|
| `GET /api/sprints/{id}/burndown` | Remaining work per sprint day |
| `GET /api/sprints/{id}/burnup` | Cumulative completed work and total scope per sprint day |

Example burndown response:

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "date": "2026-01-01", "remaining": 8 },
    { "date": "2026-01-02", "remaining": 6 },
    { "date": "2026-01-03", "remaining": 3 }
  ]
}
```

Example burnup response (same sprint):

```json
{
  "sprintId": 7,
  "unit": "STORY_POINTS",
  "historyAvailable": true,
  "points": [
    { "date": "2026-01-01", "completed": 0, "totalScope": 8 },
    { "date": "2026-01-02", "completed": 5, "totalScope": 11 },
    { "date": "2026-01-03", "completed": 8, "totalScope": 11 }
  ]
}
```

### Calculation rules

The charts are calculated from the sprint issue event log (`sprint_issue_event`), not from the current state of issues, so they show what really happened during the sprint.

| Event | Effect from the day it occurred |
|---|---|
| `SCOPE_AT_START` | The issue is part of the initial scope |
| `ADDED` | The issue joins the scope (scope grows) |
| `REMOVED` | The issue leaves the scope; if it was completed, its points also leave the completed work |
| `COMPLETED` | The issue's points count as completed work |

- **Days:** one point per day, from the day of the actual start (`started_at`) to the day of the actual end (`ended_at`), or to today for an active sprint. Days are calendar days in **UTC**. Each point describes the state at the **end** of that day. Points are always in chronological order.
- **Unit:** story points (`Issue.estimation`). An issue without estimation counts as **0 points**; it never causes an error.
- **Points of an issue** are its estimation at the moment it entered the sprint (`SCOPE_AT_START` / `ADDED`), so changing the estimation later does not rewrite the chart.
- **Completed** = sum of points of issues in the scope that reached `DONE`. `DONE` is the only final status and an issue cannot leave it.
- **Total scope** = sum of points of all issues in the scope on that day.
- **Remaining** = total scope − completed, never negative.
- **Issues of other sprints** are never included: events are always read by sprint id.

### Missing data

| Situation | Response |
|---|---|
| Sprint does not exist | `404` with a readable error body (`ProblemDetail`: `status`, `detail`) from the global error handler |
| Sprint not started yet | `200` with an empty `points` list |
| Sprint started before the event log existed (no events) | `200` with `"historyAvailable": false` and points with zero values. The history of such sprints is not stored, so it is **not** reconstructed or estimated |
| Sprint without estimated issues | `200` with all values equal to `0` |

All events of a sprint are loaded with a single query (`findAllBySprintIdOrderByOccurredAtAscIdAsc`), regardless of the number of issues.
