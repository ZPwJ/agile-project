# Sprint analytics demo

Start PostgreSQL and Keycloak with the repository's Compose configuration. If another
application instance is listening on port 8081, stop it before starting the demo.
Create the repository-root `.env` from the template if it does not exist.
Docker Compose reads the database and Keycloak credentials from this file.

```bash
[ -f .env ] || cp .env.example .env
docker compose up -d --wait app-db auth-server
```

Create a dedicated PostgreSQL database once. If `agiledb_demo` already exists,
skip this command.

```bash
docker compose exec -T app-db createdb -U appuser agiledb_demo
```

Start the API locally with Java 21 and Maven, passing the database password
from `.env`:

```bash
export SPRING_DATASOURCE_PASSWORD=$(grep '^SPRING_DATASOURCE_PASSWORD=' .env | cut -d= -f2-)
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

The `demo` profile defaults to `jdbc:postgresql://localhost:5432/agiledb_demo`.
The application checks the database engine and connected database name before
initializing the schema. When overriding the JDBC URL, the target database must be named
`agiledb_demo`.
Spring Boot creates or updates the schema, loads the dictionaries, then loads the
demo project, sprints, issues and sprint events. The demo seed runs in a
transaction and uses fixed negative IDs outside the regular ID sequences.
Restart the API with the same profile to load the seed again. Existing demo rows
are preserved.
The default application and Maven test configurations use their regular SQL scripts.

## Explore the reports

Create the private JetBrains HTTP Client environment file if it does not exist:

```bash
[ -f client/http/http-client.private.env.json ] || cp client/http/http-client.private.env.json.example client/http/http-client.private.env.json
```

Under `dev` in the private file, set `clientSecret` from
`AUTH_SERVER_CLIENT_SECRET` and `demoPassword` from `AGILE_DEVELOPER_PASSWORD`
in `.env`. Use form-encoded values if the secret or password contains special
characters. Git ignores both the private file and `.env`.

Open [sprint-analytics-demo.http](../client/http/sprint-analytics-demo.http) in
the `dev` environment and run the token request first. If Keycloak is still
importing the realm, wait for it to finish before retrying. Then run the report
requests, or open [Swagger UI](http://localhost:8081/swagger-ui/index.html) and
use the same bearer token with **Authorize**.

Expected metrics for project `-110`:

| Sprint | Completed issues | Unfinished issues | Velocity | Remaining story points |
| --- | ---: | ---: | ---: | ---: |
| `-1101` | 2 | 1 | 5 | 8 |
| `-1102` | 1 | 0 | 2 | 0 |
| `-1103` | 0 | 1 | 0 | 13 |

Sprint `-1101` starts with three issues worth 8 points. An addition raises the scope
to 16 and a removal reduces it to 13. Completing a five-point issue and an
unestimated issue leaves 8 points. The inclusive date filter from 6 to 9 November
2026 returns the first two sprints in both JSON and CSV. The first sprint's
name demonstrates CSV escaping for commas and quotation marks.
