# Package Structure

All library classes are located below `de.frachtwerk.essencium.backend`. Applications use the same base package, so that component scanning picks up both (see [Architecture](index.md#modules)).

| Package         | Content                                                                                                                                                                                                                                                                                                                                                        |
| --------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `configuration` | Spring configuration: `WebSecurityConfig`, the access rules (`EssenciumEndpointAccess`, `EndpointAccessCustomizer`), method security, CORS, JPA naming, auditing, caching, scheduling, OpenAPI. `configuration.properties` holds the `@ConfigurationProperties` classes, `configuration.initialization` the [data initializers](components/initialization.md). |
| `controller`    | REST controllers for authentication (`/auth`), users, roles, rights, translations, API tokens, contact form, password reset and the Sentry proxy, plus the abstract base controllers. `controller.access` contains the ownership and property filter annotations ([Access](components/access.md)), `controller.advice` the exception handlers.                 |
| `model`         | Entities and base classes (`AbstractBaseModel`, the ID models, `AbstractBaseUser`, `Role`, `Right`, `Translation`, `SessionToken`, `ApiToken`), DTOs (`model.dto`), representations and assemblers (`model.representation`), exceptions and validators.                                                                                                        |
| `repository`    | Spring Data JPA repositories (`BaseRepository`, `BaseUserRepository`, …) and the filter specifications in `repository.specification` ([Specification](components/specification.md)).                                                                                                                                                                           |
| `security`      | JWT filter and provider, rights enums (`BasicApplicationRight`, `AdditionalApplicationRights`), brute force protection, LDAP context mapper, OAuth2 handlers (`security.oauth2`), permission evaluators (`security.permission`), authentication events.                                                                                                        |
| `service`       | Business logic: the abstract CRUD services (`AbstractCrudService`, `AbstractEntityService`, `AbstractUserService`), role, right, JWT, API token, token invalidation and mail services, translation import and export (`service.translation`).                                                                                                                  |
| `util`          | Static helpers (`EssenciumUserUtil`, `StringUtils`, `ConfigurationUtils`, `StreamUtils`), the scheduled cleanup of session tokens and expired API tokens (`EssenciumScheduler`) and the actuator info contributor.                                                                                                                                                                        |

## Built-in endpoints

| Path                                                                    | Controller                                                     |
| ----------------------------------------------------------------------- | -------------------------------------------------------------- |
| `/auth/token`, `/auth/renew`, `/auth/logout`, `/auth/oauth-registrations` | `AuthenticationController`                                   |
| `/v1/users/**`                                                          | `AbstractUserController` (subclass in the application)         |
| `/v1/roles/**`, `/v1/rights/**`                                         | `RoleController`, `RightController`                            |
| `/v1/api-tokens/**`                                                     | `ApiTokenController`                                           |
| `/v1/translations/**`                                                   | `TranslationController`                                        |
| `/v1/reset-credentials`, `/v1/set-password`                             | `ResetCredentialsController`                                   |
| `/v1/contact`                                                           | `ContactController`                                            |
| `/sentry/**`                                                            | `SentryProxyController`                                        |

To replace `AuthenticationController`, `ContactController`, `ResetCredentialsController`, `RightController`, `SentryProxyController` or `TranslationController` with your own, disable it by setting `essencium.overrides.auth-controller`, `.contact-controller`, `.reset-credentials-controller`, `.right-controller`, `.sentry-proxy-controller` or `.translation-controller` to `true`.

When springdoc is enabled (`springdoc.api-docs.enabled`, `springdoc.swagger-ui.enabled`; the development application enables both in the `development` profile), the OpenAPI document is at `/v3/api-docs` and Swagger UI at `/swagger-ui/index.html`. See [Swagger UI](../devguide/started/features/swagger.md).
