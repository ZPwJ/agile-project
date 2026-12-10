
# Analytics demonstration data (WF-15)

## Overview

The optional `demo` Spring profile initializes a demonstration
project for sprint analytics.

The dataset contains:

- 1 demonstration project (Agile Analytics Demo),
- 3 sprints: finished, active and empty planned,
- 14 issues with different statuses and estimations,
- issues without estimation,
- 22 historical sprint events.

The initializer supports H2 and PostgreSQL databases.
Repeated sequential initialization for the same project owner
does not create duplicate demonstration projects.

## Running with Docker Compose

Create the local `.env` file from `.env.example` before starting the services (see [README.md](README.md)).
Do not commit passwords or client secrets.

Start the required services:

```bash
docker compose up -d app-db auth-db auth-server
docker compose build agile-server
docker compose stop agile-server
```

Start the application with the demonstration profile:

```bash
docker compose run --rm --service-ports \
  -e SPRING_PROFILES_ACTIVE=prod,demo \
  -e DEMO_OWNER_USERNAME=developer@agile.local \
  agile-server
```

For Windows PowerShell, use:

```powershell
docker compose run --rm --service-ports -e SPRING_PROFILES_ACTIVE=prod,demo -e DEMO_OWNER_USERNAME=developer@agile.local agile-server
```

The configured owner must correspond to an existing Keycloak
user to access the demonstration project through the API.

The application logs the generated project identifier.

The generated identifiers may differ between databases.
Sprint dates are relative to the first initialization.

## Swagger documentation

Swagger UI:

http://localhost:8081/swagger-ui/index.html

OpenAPI specification:

http://localhost:8081/api-docs

The analytics endpoints require JWT authentication.

## Available endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | /api/sprint/{sprintId}/report | Sprint metrics |
| GET | /api/sprint/{sprintId}/burndown | Burndown chart |
| GET | /api/sprint/{sprintId}/burnup | Burnup chart |
| GET | /api/scrum-project/{projectId}/sprint-comparison | Sprint comparison |
| GET | /api/scrum-project/{projectId}/sprint-comparison/csv | CSV export |

Sprint comparison supports optional date filters:
`from` and `to` in ISO format (YYYY-MM-DD).

## HTTP Client examples

Example requests are available in:

`client/http/client.http`

Configure credentials locally using
`http-client.private.env.json`.

Select the appropriate HTTP Client environment and execute
the access token request before running analytics requests.

Adjust the project and sprint identifiers to match the
generated demonstration data.

Do not commit private environment files or HTTP response logs
containing credentials or access tokens.

## Testing

Run the demonstration data integration tests:

```bash
mvn -Dtest=DemoDataInitializerTest test
```

Run the complete project verification:

```bash
mvn clean verify
```

## Returning to the standard profile

Stop the demonstration application using Ctrl+C.

Start the standard application:

```bash
docker compose up -d agile-server
```

Existing demonstration data remains in the database.
