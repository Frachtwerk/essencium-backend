# Local PostgreSQL with Docker

`docker/database/docker-compose.yml` in the repository starts PostgreSQL, pgAdmin and Mailpit for local development.

```bash
cd docker/database
docker compose up -d     # start
docker compose down      # stop; volumes are kept
docker compose down -v   # stop and delete the volumes
```

| Service    | Address                 | Credentials                         |
| ---------- | ----------------------- | ----------------------------------- |
| PostgreSQL | `localhost:5432`        | user `postgres`, password `postgres` |
| pgAdmin    | <http://localhost:5050> | `admin@admin.de` / `admin`          |
| Mailpit    | SMTP `localhost:1025`, web UI <http://localhost:8025> | accepts any credentials |

Connect with `psql -h localhost -p 5432 -U postgres` or the JDBC URL `jdbc:postgresql://localhost:5432/postgres`. In pgAdmin, register a server with host name `postgres` (the service name inside the Compose network), port `5432` and the PostgreSQL credentials above.

The development application's `postgres` profile expects the database `essencium` (`essencium-uuid` for the UUID application) with user and password `essencium`. Create them, or override `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.

The `development` profile sends all mails to Mailpit (`mail.host: localhost`, `mail.port: 1025`); read them in the web UI. Mailpit binds to `127.0.0.1` only.

```yaml
services:
  postgres:
    image: postgres:19
    environment:
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
    volumes:
      - local-postgres-db:/var/lib/postgresql
    healthcheck:
      test: [ "CMD-SHELL", "pg_isready" ]
      interval: 30s
      timeout: 15s
      retries: 3
      start_period: 30s
    ports:
      - "5432:5432"
    restart: unless-stopped

  pgadmin:
    image: dpage/pgadmin4
    environment:
      PGADMIN_DEFAULT_EMAIL: admin@admin.de
      PGADMIN_DEFAULT_PASSWORD: admin
    volumes:
      - local-pgadmin:/root/.pgadmin
      - local-pgadmin-data:/var/lib/pgadmin
    ports:
      - "5050:80"
    restart: unless-stopped

  mailpit:
    image: axllent/mailpit:v1.35
    environment:
      MP_SMTP_AUTH_ACCEPT_ANY: "true"
      MP_SMTP_AUTH_ALLOW_INSECURE: "true"
    ports:
      - "127.0.0.1:1025:1025"
      - "127.0.0.1:8025:8025"
    restart: unless-stopped

volumes:
  local-postgres-db:
  local-postgres-data:
  local-pgadmin:
  local-pgadmin-data:
```
