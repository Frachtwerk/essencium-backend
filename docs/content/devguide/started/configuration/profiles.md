# Profiles

The library itself ships no `application*.yaml` and defines no profiles. The profiles below are defined in the development applications (`essencium-backend-development/src/main/resources`, and except for `debug_h2`, `mssql` and `sentry-debug` also in `essencium-backend-development-uuid`). Applications usually copy and adapt them.

| Profile        | Content                                                                                                                                                  |
| -------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `development`  | Debug logging, Swagger UI and API docs enabled, H2 console, stack traces in error responses, mail to Mailpit on `localhost:1025`, see [Local PostgreSQL with Docker](../deployment/database.md) |
| `h2`           | In-memory H2 database, schema from `ddl-auto: update`                                                                                                    |
| `postgres`     | PostgreSQL on `localhost:5432/essencium`, `ddl-auto: validate`, Flyway migrations from `classpath:migrations`                                            |
| `mssql`        | Microsoft SQL Server datasource (the development application does not include the driver)                                                               |
| `ldap`         | `app.auth.ldap.*` with example values, see [LDAP](../features/ldap.md)                                                                                   |
| `oauth`        | `app.auth.oauth.*` with example values and commented provider examples (Google, GitLab, Keycloak, Azure AD), see [OAuth 2](../features/oauth2.md)       |
| `local`        | Mail via a local SMTP server on port 1025, OAuth with example providers, API tokens allowed from all addresses                                          |
| `debug_h2`     | H2 with `ddl-auto: create` and SQL logging                                                                                                               |
| `sentry-debug` | Activates `SentryInfoLogger`, which sends a Sentry event with all JVM system properties at startup |

The values refer to `essencium-backend-development`; the UUID application differs in details, e.g. its `postgres` profile uses the database `essencium-uuid`, keeps `ddl-auto: update` and does not enable Flyway.

`application.yaml` activates `development, h2`. Override with `SPRING_PROFILES_ACTIVE`, e.g. `SPRING_PROFILES_ACTIVE=postgres`.
