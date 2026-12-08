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

### 2. Configure local environment

Create a local `.env` file from the example. In PowerShell, run:

```powershell
Copy-Item .env.example .env
```

The example values are intended only for local development. The application
database password must be the same in `POSTGRES_PASSWORD` and
`SPRING_DATASOURCE_PASSWORD`. The authentication database password must be the
same in `AUTH_DB_POSTGRES_PASSWORD` and `KC_DB_PASSWORD`. Keep
`AUTH_SERVER_CLIENT_SECRET` in sync with the client secret in
`infrastructure/auth-server/realm-export.json`.

The root `.env` file is ignored by Git. Do not use the example passwords outside
local development. Docker Compose reads `.env` automatically; running Spring
Boot directly from an IDE does not load this file automatically. For an IDE
launch, set `SPRING_DATASOURCE_PASSWORD` in the run configuration to the same
value as `POSTGRES_PASSWORD` in `.env`.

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

Use these local-only accounts to request tokens from Keycloak:

| Username | Password |
|---|---|
| `admin@agile.local` | `admin123` |
| `developer@agile.local` | `dev123` |

These credentials are defined in the development realm export and must not be
used in a deployed environment.

## Sprint charts

`GET /api/analytics/burnup/sprint/{sprintId}` returns chronologically ordered
burnup points. `unit` is `estimationPoints`; each point's `timestamp` is an ISO
8601 timestamp, `completed` is the cumulative estimated work completed by that
time, and `totalScope` is the total estimated work in the sprint. Both numeric
values use the unit declared by `unit`.

The chart uses the sprint scope snapshot recorded when the sprint starts
(`scopePolicy: "snapshotAtSprintStart"`). Issues added to or removed from the
sprint later, and later estimate changes, are not represented as historical
scope changes. Completion history is available only for sprints with recorded
burndown history (`historyAvailable`); an unstarted sprint returns no points.

`GET /api/analytics/project/{projectId}/sprints` returns reports for every sprint
belonging to the specified project. Results are ordered by start date from
oldest to newest; sprints without a start date are listed last, with sprint ID
breaking ties. Each item includes the sprint ID and name, optional start and end
dates, completed and incomplete issue counts, and `sumVelocityDone` (the sum of
estimates for completed issues). Empty sprints are included with zero counts and
zero velocity. A project that does not exist returns HTTP `404` (`Project not
found`).

The endpoint accepts optional `startDateFrom` and `startDateTo` query parameters
in `YYYY-MM-DD` format, for example
`GET /api/analytics/project/1/sprints?startDateFrom=2025-01-01&startDateTo=2025-01-31`.
These bounds are inclusive and filter by the sprint's **start date** (calendar
dates interpreted in UTC), not by its end date or by whether the sprint overlaps
the requested range. Sprints without a start date are excluded when either bound
is supplied. Either bound may be used on its own; when both are supplied,
`startDateFrom` must not be later than `startDateTo`, otherwise the API returns
HTTP `400` with a clear error message. A non-positive project ID or malformed
date is also rejected with HTTP `400`.
