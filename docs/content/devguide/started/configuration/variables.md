# Variables

Properties read by Essencium. All of them can also be set as environment variables using Spring's relaxed binding, e.g. `app.auth.jwt.issuer` as `APP_AUTH_JWT_ISSUER`. Spring Boot properties (datasource, JPA, server, logging) are not repeated here.

The complete configuration of the development application is in [`essencium-backend-development/src/main/resources/application.yaml`](https://github.com/Frachtwerk/essencium-backend/blob/main/essencium-backend-development/src/main/resources/application.yaml).

## Minimal Configuration

The application fails to start without these values:

```yaml
app:
  domain: localhost
  url: http://localhost:8098
  default-logout-redirect-url: http://localhost:3000/login
  allowed-logout-redirect-urls:
    - http://localhost:3000/*
  auth:
    jwt:
      issuer: Example GmbH
      cleanup-interval: 3600

essencium:
  init:
    roles:
      - name: USER
        description: User
        protected: true
        default-role: true
```

In addition, the `mail.*` sections must be present, see [Mail](../features/mail.md).

## Application (`app.*`)

| Property                           | Default | Description                                                                                                                              |
| ---------------------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| `app.domain`                       | -       | Required. Domain of the refresh token cookie.                                                                                            |
| `app.url`                          | -       | Required. Public base URL; allowed CORS origin of `POST /auth/renew`. The development application also uses it as OpenAPI server URL.   |
| `app.default-logout-redirect-url`  | -       | Required. Redirect target of `POST /auth/logout` if the request has no `redirectUrl` parameter.                                          |
| `app.allowed-logout-redirect-urls` | -       | Required, not empty. Allowed logout redirect targets. An entry without `*` must match exactly. An entry with `*` is used as a regular expression after replacing `*` with `.*`, so `.` and other regex characters keep their regex meaning. If the target is not allowed, the logout happens without redirect. |

## JWT and Sessions (`app.auth.jwt.*`)

Tokens are signed with a key per session that is stored in the database; there is no global signing secret.

| Property                                     | Default   | Description                                                                                         |
| -------------------------------------------- | --------- | --------------------------------------------------------------------------------------------------- |
| `app.auth.jwt.issuer`                        | -         | Required. `iss` claim, checked on validation. Changing it invalidates issued tokens.                |
| `app.auth.jwt.access-token-expiration`       | `900`     | Access token lifetime in seconds.                                                                   |
| `app.auth.jwt.refresh-token-expiration`      | `2592000` | Refresh token lifetime in seconds; also `Max-Age` of the refresh token cookie.                      |
| `app.auth.jwt.max-session-expiration-time`   | `86400`   | The cleanup job deletes session tokens whose expiration lies more than this many seconds in the past. |
| `app.auth.jwt.cleanup-interval`              | -         | Required. Interval of the cleanup job in seconds. The Java field has the default `3600`, but `EssenciumScheduler` reads the property through a placeholder without default, so startup fails if it is not set. |
| `app.auth.jwt.default-api-token-expiration`  | `2592000` | Validity of an API token created without `validUntil`, in seconds. See [API Tokens](../features/api-tokens.md). |

## Local Login (`app.security.*`)

| Property                            | Default | Description                                                                                                                       |
| ----------------------------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `app.security.min-password-strength` | `4`     | Minimum [zxcvbn](https://github.com/dropbox/zxcvbn) score (0–4) of passwords validated with `@StrongPassword`.                     |
| `app.security.max-failed-logins`     | `10`    | Failed logins after which the user's `loginDisabled` flag is set. A successful login resets the counter.                         |

The development applications use `min-password-strength: 3`.

## Other Namespaces

| Namespace                         | Page                                                                 |
| --------------------------------- | -------------------------------------------------------------------- |
| `app.cors.*`                      | [CORS Configuration](../../cors-configuration.md)                    |
| `app.auth.token.*`                | [API Tokens](../features/api-tokens.md)                              |
| `app.auth.ldap.*`                 | [LDAP](../features/ldap.md)                                          |
| `app.auth.oauth.*`, `spring.security.oauth2.client.*` | [OAuth 2](../features/oauth2.md)                 |
| `mail.*`                          | [Mail](../features/mail.md)                                          |
| `sentry.*`                        | [Sentry](../features/sentry.md)                                      |

## Initial Roles and Users (`essencium.init.*`)

Roles and users are created or updated on every start by `DefaultRoleInitializer` and `DefaultUserInitializer`. To replace these initializers, see [Data Initialization](../../../architecture/components/initialization.md).

```yaml
essencium:
  init:
    roles:
      - name: USER
        description: User
        rights:
          - USER_READ
        protected: true
        default-role: true
    users:
      - first-name: Admin
        last-name: User
        username: admin@example.com
        password: changeme
        roles:
          - ADMIN
```

Roles (`essencium.init.roles[]`):

| Key            | Default         | Description                                                    |
| -------------- | --------------- | -------------------------------------------------------------- |
| `name`         | `ADMIN`         | Role name.                                                     |
| `description`  | `Administrator` |                                                                |
| `rights`       | empty           | Names of rights. Unknown names are ignored.                    |
| `protected`    | `true`          | Protected roles cannot be changed or deleted through the API.  |
| `default-role` | `false`         | Role assigned to new users. Exactly one role must have `true`. |

- Startup fails with `IllegalStateException` if no role or more than one role is marked `default-role`.
- An `ADMIN` role is always added. If no configured role contains all rights of `BasicApplicationRight`, they are added to `ADMIN`.
- Existing roles with the same name are updated. Roles created by an earlier configuration that are no longer configured lose their protected flag, so they can be deleted.

Users (`essencium.init.users[]`): `username` (the e-mail address), `first-name`, `last-name` and `roles` are required; other keys (e.g. `password`, `locale`, or fields of the application's user DTO such as `mobile`) are set through the DTO's setters. Keys may be written in kebab case or camel case.

- If no user with that e-mail exists, it is created. Without `password`, a random password is set and the new-user mail with a password reset link is sent.
- If the user exists, the configured roles are added to its roles and the other fields are updated. The password is never changed.
- Initial passwords are not checked against `min-password-strength`.

## JPA Naming (`essencium.jpa.*`)

| Property                               | Default          | Description                                                                                 |
| -------------------------------------- | ---------------- | ------------------------------------------------------------------------------------------- |
| `essencium.jpa.camel-case-to-underscore` | not set        | Unless set to `false`, Essencium registers a snake_case physical naming strategy that applies the two properties below. |
| `essencium.jpa.table-prefix`           | `FW_`            | Prefix of all table names.                                                                  |
| `essencium.jpa.table-names-upper-case` | `true`           | Upper-case table names, e.g. `FW_USER`.                                                     |
| `essencium.jpa.ignore-case-strategy`   | `DATABASE_UPPER` | `IgnoreCaseStrategy` of specification-arg-resolver for case-insensitive filters.            |
| `essencium.jpa.char-escaper`           | `DISABLED`       | `CharEscaper` of specification-arg-resolver for `LIKE` wildcards in filters.                |

!!! warning

    With `camel-case-to-underscore: false` the naming strategy is not registered at all: Spring Boot's default naming applies and `table-prefix` and `table-names-upper-case` have no effect. Changing any of these properties for an existing database changes the expected table names.

## Disabling Built-in Controllers (`essencium.overrides.*`)

Setting one of these to `true` removes the built-in controller, so the application can map its own implementation to the same paths. Default for all: `false`.

| Property                                           | Controller                                       |
| -------------------------------------------------- | ------------------------------------------------ |
| `essencium.overrides.auth-controller`              | `AuthenticationController` (`/auth`)             |
| `essencium.overrides.contact-controller`           | `ContactController` (`/v1/contact`)              |
| `essencium.overrides.reset-credentials-controller` | `ResetCredentialsController` (`/v1/reset-credentials`, `/v1/set-password`) |
| `essencium.overrides.right-controller`             | `RightController` (`/v1/rights`)                 |
| `essencium.overrides.sentry-proxy-controller`      | `SentryProxyController` (`/sentry`)              |
| `essencium.overrides.translation-controller`       | `TranslationController` (`/v1/translations`)     |

## Error Responses (`essencium.error.*`)

| Property                    | Default                 | Description                                                                                            |
| --------------------------- | ----------------------- | ------------------------------------------------------------------------------------------------------ |
| `essencium.error.urn-prefix` | `urn:frachtwerk:error:` | Prefix of the `type` of `ProblemDetail` error responses, followed by the error code. Validated at startup. |
