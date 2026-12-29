# Changelog

## Version `4.2.0-SNAPSHOT`

### 🌟 Features

### 🐞 Bug Fixes

- `GET /auth/oauth-registrations` and the logout of OAuth2 users no longer fail for a client registration without a matching `provider` entry or if the `registration` or `provider` section is missing; the global defaults and the given redirect URL are used.
- `PATCH /v1/users/me` accepts `null` to clear a nullable field. It failed with a `NullPointerException` before.

### 🧹 Refactoring

- Nullness is declared with [JSpecify](https://jspecify.dev) instead of Jakarta `@NotNull`, `jakarta.annotation.Nullable` and Lombok `@NonNull` (#380). All packages except those with entities, DTOs, representations and configuration properties are `@NullMarked`, and NullAway reports violations as compiler warnings. Jakarta annotations remain where they are evaluated at runtime: entities, DTOs, configuration properties and controller parameters. See [MIGRATION.md](MIGRATION.md).

### 🔨 Dependency Upgrades

## Version `4.1.0`

### 🌟 Features

- Applications can extend or override the default access rules (protected, public and optionally authenticated endpoints) by registering `EndpointAccessCustomizer` beans, e.g. to protect endpoints outside `/v1/**`. Security configuration and OpenAPI documentation both use the customized rules. A rule for `GET` also applies to `HEAD`, removing a default rule fails if it does not exist, and all rules, including the defaults, are relative to a configured servlet path (`spring.mvc.servlet.path`). See the [security docs](docs/pages/architecture/components/security.mdx#customizing-the-access-rules).

### 🐞 Bug Fixes

- Compatibility with Spring Boot 4.2 / Spring Security 7.2:
    - `DelegatingPermissionEvaluator` is now `@Primary`. Spring Security 7.2 autowires a single `PermissionEvaluator` into its method security configuration and failed to start with `NoUniqueBeanDefinitionException` because of the three candidate beans. `hasPermission()` keeps using `DelegatingPermissionEvaluator` via the expression handler in `MethodSecurityConfig`, so its behavior is unchanged.
    - `NoopPermissionEvaluator` is no longer a Spring bean (⚠️ breaking change ⚠️ for projects injecting it). See [MIGRATION.md](MIGRATION.md).
    - Removed `@NotNull` from the `compareTo` parameter of `Translation` and `TranslationDto`. Bean Validation forbids constraints on parameters of overriding methods; with classmate 1.8.0 (Spring Boot 4.2) Hibernate Validator detects this and rejected every insert of a `Translation` with `HV000151`.
    - Removed `spring.mvc.pathmatch.matching-strategy: ant_path_matcher` from the development applications and the configuration docs. Spring Boot 4.2 removed `ANT_PATH_MATCHER`; the default `PathPatternParser` is used instead.
- With a servlet path (`spring.mvc.servlet.path`, e.g. `/api`), the default access rules did not match: `/v1/**` did not match `/api/v1/**`, so these requests were excluded from Spring Security. Tokens were ignored (authenticated requests to Essencium endpoints failed with 401), and endpoints without method security were accessible without login. The access rules and the access-token-only paths (`/v1/users/me`, `/v1/api-tokens`) are now relative to the servlet path.
- Token renewal works below a context path (`server.servlet.context-path`) or a servlet path. The refresh token cookie had the fixed path `/auth/renew`, so browsers did not send it to e.g. `/ctx/api/auth/renew`, and the refresh token was only accepted for the exact request URI `/auth/renew`. Both now include the context path and the servlet path.
- `POST /v1/set-password` validates its request body: a missing or empty reset token and a password that violates `@StrongPassword` are rejected with 400. See [MIGRATION.md](MIGRATION.md).
- `DelegatingPermissionEvaluator` returns `false` for a `null` target instead of throwing a `NullPointerException`.
- The OpenAPI spec no longer marks public endpoints (`/auth/token`, `/auth/oauth-registrations`, `/sentry/**`, `GET /v1/translations/**`, `/v1/reset-credentials`, `/v1/set-password`) as requiring the global security requirement, and documents `/v1/contact` with optional authentication. `POST /auth/renew` and `POST /auth/logout` keep the bearer requirement because their controller checks the token. Security configuration and documentation now share the same rules (`EssenciumEndpointAccess`).
- The OpenAPI schema of `RoleDto.rights` is an array of unique strings instead of untyped objects.

### 🔨 Dependency Upgrades

- Upgraded org.springframework.boot:spring-boot-starter-parent from 4.1.2 to 4.2.1 (Spring Framework 7.1.1, Spring Security 7.2.1, Spring Data 2026.1.1, Hibernate ORM 7.4.18, Hibernate Validator 9.1.6, Jackson 3.1.9, Flyway 12.11.0, Micrometer 1.18.1, classmate 1.8.0). See [MIGRATION.md](MIGRATION.md).
- Upgraded io.sentry:sentry-spring-boot-4 from 8.62.0 to 8.69.0
- Upgraded net.kaczmarzyk:specification-arg-resolver from 4.1.0 to 4.2.1 (`@Spec` gained a `description()` attribute; implemented in `SimpleSpecFactory`)
- Upgraded org.postgresql:postgresql from 42.7.14 to 42.7.15
- Upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 3.2.0 to 3.3.0
- Upgraded com.diffplug.spotless:spotless-maven-plugin from 3.10.4 to 3.12.0
- Upgraded org.codehaus.mojo:build-helper-maven-plugin from 3.6.2 to 3.9.0
- Upgraded org.sonarsource.scanner.maven:sonar-maven-plugin from 5.8.0.7211 to 5.9.0.7382
- Upgraded org.codehaus.mojo:flatten-maven-plugin from 1.8.0 to 1.10.1
- Upgraded org.apache.maven.plugins:maven-surefire-plugin and maven-failsafe-plugin from 3.6.1 to 3.7.0
- Upgraded org.wiremock.integrations:wiremock-spring-boot from 4.4.3 to 4.4.5

### 🧪 Example and Demo Data

- Upgraded postgres from 18 to 19 in the docker-compose files for the demo application and the database container. This is a ⚠️ breaking change ⚠️ for local development and CI workflows that rely on the database container, as the data directory is not compatible between major versions.

## Version `4.0.2`

### 🌟 Features

### 🐞 Bug Fixes

- Maps unknown sort or filter properties to HTTP-Status 400 instead of 500
- User emails are now normalized (trimmed, lower case) on every insert and update, not only on creation. Previously PUT and PATCH could store mixed-case emails, which allowed case-variant duplicates and broke the login. See [MIGRATION.md](MIGRATION.md).

### 🔨 Dependency Upgrades

- Upgraded org.springframework.boot:spring-boot-starter-parent from 4.1.1 to 4.1.2
- Upgraded io.sentry:sentry-spring-boot-4 from 8.54.0 to 8.62.0
- Upgraded com.h2database:h2 from 2.4.240 to 2.5.252
- Upgraded org.postgresql:postgresql from 42.7.13 to 42.7.14
- Upgraded com.diffplug.spotless:spotless-maven-plugin from 3.10.1 to 3.10.2
- Upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 3.1.0 to 3.2.0
- Upgraded org.wiremock.integrations:wiremock-spring-boot from 4.2.3 to 4.4.3

## Version `4.0.1`

### 🌟 Features

### 🐞 Bug Fixes

- fixed dockerfiles coping non-existing folders during ci run.

### 🔨 Dependency Upgrades

- Upgraded org.springframework.boot:spring-boot-starter-parent from 4.1.0 to 4.1.1
- Upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 3.0.3 to 3.1.0
- Upgraded io.sentry:sentry-spring-boot-4 from 8.50.1 to 8.54.0
- Upgraded com.diffplug.spotless:spotless-maven-plugin from 3.9.0 to 3.10.1

## Version `4.0.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- **Spring Boot 4**
    - changed from `org.hibernate:hibernate-jpamodelgen` to `hibernate-processor`
    - changed from `org.springframework.boot:spring-boot-starter-aop` to `spring-boot-starter-aspectj`
    - Removal of the `layertools` jarmode in Spring Boot 4.1 (https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes#layertools-support). Switched to the `tools` jarmode provided by Spring Boot. All layer-extraction invocations in the Dockerfiles, CI workflows, build scripts, and docs now use `java -Djarmode=tools -jar *.jar extract --layers --destination ./extracted`. As a consequence of the `tools` extraction layout — **not** because `org.springframework.boot.loader.launch.JarLauncher` was deprecated (that class still exists in Spring Boot 4) — the runtime entrypoint now starts the extracted application jar directly (`java -jar *.jar`), matching Spring Boot's official recommended Dockerfile. See `MIGRATION.md` for details.
    - Migrated the remaining Jackson 2 usage to Jackson 3. Spring Boot 4 ships Jackson 2 support only in a deprecated form and defaults to Jackson 3 (`tools.jackson.*`, provided via `spring-boot-starter-jackson`).
- Excluded sensitive rights from API tokens. Creating an API token that requests any of the `AdditionalApplicationRights` (`API_DEVELOPER`, `API_TOKEN`, `API_TOKEN_ADMIN`, `SESSION_TOKEN_ADMIN`) is now rejected unconditionally, so a long-lived, non-interactive credential can no longer carry token- or session-management rights. Downstream projects can deny additional rights via `app.auth.token.excluded-rights`. Note: `ApiTokenService` gained a constructor parameter (`AppTokenProperties`) — a ⚠️ breaking change ⚠️ for downstream projects that subclass or instantiate it directly.
- Replaced command-line `-DskipTests` with `-Dmaven.test.skip=true` across all Dockerfiles, CI workflows, and build scripts. Spring Boot 4.1's Maven plugin no longer honors `-DskipTests` for skipping (test) AOT processing and only reacts to the `maven.test.skip` property (https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes).
- Javadoc on all configuration properties has been updated

### 🐞 Bug Fixes

- Fixed the `ProblemDetail` exception handling returning `500` for framework errors. The `@ExceptionHandler(Exception.class)` catch-all in `GlobalExceptionHandler` swallowed everything without a more specific handler, so `AccessDeniedException` (from `@Secured`) and the Spring MVC exceptions (type mismatch, unsupported method, unsupported media type, …) all became `500`. `GlobalExceptionHandler` now extends `ResponseEntityExceptionHandler` and maps `AccessDeniedException` explicitly (`403` authenticated, `401` anonymous). The catch-all moved to `FallbackExceptionHandler`, which runs last, so Spring again resolves a wrapped exception to its specific handler.
- Fixed `ResponseStatusException` reasons and missing-cookie messages bypassing `spring.web.error.include-message`; both now go through `ProblemDetailFactory`. New `ErrorCode`s `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `PAYLOAD_TOO_LARGE` and `UNSUPPORTED_MEDIA_TYPE` replace the removed `RESPONSE_STATUS_EXCEPTION`.
- `essencium.error.urn-prefix` is validated at startup instead of throwing inside the exception handler.
- Fixed the error code of an exception that carries only a status. A `ResponseStatusException` with 401, 403 or 409 reported `INVALID_INPUT` while `AUTHENTICATION_FAILED`, `FORBIDDEN` and the new `CONFLICT` existed unused, so a failed login and a rejected input were indistinguishable by `type`. The mapping now lives in `ErrorCode.forStatus` and is shared with the fallback advice; unmapped 4xx report the new `CLIENT_ERROR` instead of `INVALID_INPUT`.
- Fixed a status declared via `@ResponseStatus` on an exception class becoming 500. `ExceptionHandlerExceptionResolver` runs before `ResponseStatusExceptionResolver`, so the catch-all matched first and the annotation was never read; `FallbackExceptionHandler` now reads it, including from a cause.
- Fixed `ResponseStatusException` without a reason producing `detail: "404 NOT_FOUND"` — the status prefix of `getMessage()`. Such a response now carries the configured generic detail.
- Fixed `fieldErrors` being gated on `include-message`; they are binding errors and now follow `include-binding-errors`, which was previously read by nothing.
- Errors raised in the security filter chain are `problem+json` too. `JwtAuthenticationFailureHandler` and `JwtTokenAuthenticationFilter` wrote via `sendError`, which dispatches to Boot's `/error` and produces a different body — this affected a missing or expired token, the most common client-facing error.
- `InternalAuthenticationServiceException` (authentication backend unreachable) no longer passes as an unlogged 401; it yields 500 and is logged at ERROR.
- `GlobalExceptionHandler.handleExceptionInternal` no longer bypasses `createResponseEntity`, skips a committed response or drops `MessageSource` resolution of the framework's problem details.
- 4xx responses are logged at DEBUG and access denials at INFO; previously only 5xx left a trace.
- Fixed all Docker builds failing with `Unsupported jarmode 'layertools'` on Spring Boot 4. The `tools` jarmode requires the explicit `--layers` flag to reproduce the `dependencies/`, `spring-boot-loader/`, `snapshot-dependencies/`, and `application/` layer directories that the Dockerfiles `COPY` from; without it the extraction produces a non-layered layout and the build fails at the `COPY` step.
- Fixed the runtime images failing to start with `Could not find or load main class org.springframework.boot.loader.launch.JarLauncher`. `JarLauncher` is not deprecated, but unlike `layertools` the `tools` jarmode extracts the application as a thin runnable jar (with a manifest `Class-Path`) and leaves the `spring-boot-loader/` layer empty, so `JarLauncher` is no longer on the classpath in this layout. The container entrypoints now run the application jar directly with `java -jar *.jar`.
- Fixed `Dockerfile-builder` failing at `mvn dependency:resolve-plugins` because the multi-module parent POM, `.mvn/`, and `license-header.txt` were not part of the build context. It now copies the reactor root and builds via `mvn -pl … -am`, matching the CI build.
- Made all mail templates (`ResetTokenMessage`, `NewUserMessage`, `NewLoginMessage`, `ContactMessage`, `Header`, `Footer`) null-safe by adding FreeMarker default operators (`!`) to every `${…}` interpolation. Previously a missing/null branding value threw a `freemarker.core.InvalidReferenceException`, which — because mail delivery is `@Async` and the send methods catch `TemplateException` — was only logged and swallowed, so the mail silently never arrived. This notably affected the reset-token and new-user mails, whose templates were the only ones dereferencing `${mailBranding.textColor}`; the login mail rendered fine because it never touches that field. Colors fall back to sensible defaults (`#00b5d6` / `#ffffff`) to keep the inline CSS valid.
- Restricted the `/v1/api-tokens` endpoints to access tokens only (added to `ACCESS_TOKEN_ONLY_URLS`). Managing API tokens while authenticated with an API token linked the new token to the synthetic token principal (`<user>-api-token-<id>`) instead of a real user, persisting an unresolvable row that broke `GET /v1/api-tokens/all` for every admin. API tokens are now rejected on these endpoints before anything is stored, and the `ApiTokenAssembler` additionally tolerates an unresolvable `linkedUser` so a single orphaned row can no longer fail the whole listing.
- Fixed API tokens inheriting the `exp` of the user token they were created with, which made them expire within the access token lifetime instead of at their configured `validUntil`. Claim names registered by RFC 7519 (`iss`, `sub`, `aud`, `exp`, `nbf`, `iat`, `jti`) are excluded when `additionalClaims` are added to a token, so they keep the values set by the token service. `sub` was affected in the same way, so an API token carries its own username (`<user>-api-token-<id>`) instead of the creating user's e-mail address; as `sub` is used as the authenticated principal, this also changes `createdBy` and `updatedBy` for entities written through an API token and is a ⚠️ breaking change ⚠️ for downstream projects matching on those columns. See `MIGRATION.md` for details.
- Fixed `PATCH` requests being able to overwrite an entity's `id`, `updatedBy`, and `updatedAt`, in addition to the already-protected `createdBy`/`createdAt`. `AbstractEntityService.patchPreProcessing` now strips all of these fields from the request map before applying it via reflection, regardless of what the client sends. The protected field set is exposed via the new overridable `getPatchProtectedFieldNames()` so subclasses can protect additional fields. This is a ⚠️ breaking change ⚠️ for downstream projects/clients that relied on setting these fields through `PATCH`. See `MIGRATION.md` for details.
- Consolidated user field protection into that same mechanism: `AbstractUserService` now protects `source` and `passwordResetToken` via `getPatchProtectedFieldNames()`, replacing the separate `AbstractUserController.PROTECTED_USER_FIELDS` constant and its request-map filtering, which have both been removed. Since the check moved from the controller into the service, it applies to every caller of `userService.patch(...)` — notably `DefaultUserInitializer` can no longer set `source` on an existing user via `essencium.init.users[].source`. Behavior of `PATCH /v1/users/{id}` is unchanged; this is a ⚠️ breaking change ⚠️ only for subclasses referencing `PROTECTED_USER_FIELDS`. See `MIGRATION.md` for details.

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.14 to 4.1.0
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.17 to 3.1.0
- upgraded net.kaczmarzyk:specification-arg-resolver from 3.4.0 to 4.1.0
- upgraded io.sentry:sentry-spring-boot-4 from 8.43.0 to 8.53.0 (previously io.sentry:sentry-spring-boot-starter-jakarta was renamed to io.sentry:sentry-spring-boot-4)
- upgraded org.wiremock.integrations:wiremock-spring-boot from 4.2.1 to 4.2.2
- replaced `com.cosium.code:git-code-format-maven-plugin` with `com.diffplug.spotless:spotless-maven-plugin` 3.8.0 across all modules. Spotless enforces Google Java Format, no wildcard imports, import ordering, and the LGPL-3.0 license header. `mvn spotless:apply` formats; `mvn verify` (and the dedicated CI job) fails on violations. No git hook is required, though `mvn spotless:install-git-pre-push-hook` installs an optional pre-push hook.
- upgraded org.postgresql:postgresql from 42.7.12 to 42.7.13

## Version `3.4.1`

### 🌟 Features

### 🐞 Bug Fixes

- Respect the `include-message` configuration in error responses: the message is controlled by `ErrorProperties.IncludeAttribute` (`always`, `never`, `on_param`) instead of always being included. Superseded by the `ProblemDetail` migration above — the setting now lives at `spring.web.error.include-message` and gates `detail` and `fieldErrors`.
- Re-enabled `org.hibernate.orm:hibernate-jpamodelgen` and `org.springframework.boot:spring-boot-configuration-processor` as annotation processors for the project. This allows IDEs to recognize and provide code completion for JPA metamodel classes and Spring Boot configuration properties. Prior to version 3.4.0, these two annotation processors were picked up implicitly via classpath detection. With version 3.4.0, an explicit `annotationProcessorPaths` configuration was added to the `maven-compiler-plugin` (initially only listing Lombok). Once `annotationProcessorPaths` is set, Maven no longer scans the dependency classpath for processors and only runs those explicitly listed, which effectively disabled the JPA metamodel and configuration metadata generation. Both processors are now declared explicitly so they run again.

### 🔨 Dependency Upgrades

## Version `3.4.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- Add explicit exception handlers for NotAllowedExceptions, DuplicateResourceExceptions, and InvalidInputExceptions
- Enhanced Refresh Token Logic:
    - Refresh tokens now only include minimal claims (issuer, subject, issuedAt, and expiration) to avoid exceeding size constraints (e.g., browser cookie limits).
    - Additional user-specific claims (e.g., firstName, lastName, uid, etc.) are excluded for refresh tokens.
- Add boolean switches to turn on/off mail delivery:
    - `mail.new-user-mail.enabled` (default: `true`)
    - `mail.reset-token-mail.enabled` (default: `true`)
    - `mail.contact-mail.enabled` (default: `true`)
    - `mail.new-login-mail.enabled` (default: `true`)
- Switched to eclipse-temurin:26-jre-alpine-3.23 as base image for docker image (demo application)
- Add `@BatchSize(size = 20)` to `AbstractBaseUser.roles`, `Role.rights`, and `ApiToken.rights`. Loading a page of 20 users now generates approximately 3 queries instead of 23 (N+1 fix; exact counts vary by environment). No action required – relationships remain EAGER, only the query strategy changes.
- Additional checks for API token access:
    - **IP-based**: If configured, requests authenticating via API token must arrive from a whitelisted address or must have been routed via a predefined reverse proxy or API gateway.
        - `app.token.allowed-ip-addresses` consumes a list of IP addresses or CIDR ranges of trusted request origins (IPv4 & IPv6). By default it's defined as an empty collection, which allows all IP origins.
        - `app.token.trusted-proxies` consumes a list of IP addresses or CIDR ranges of trusted reverse proxies. When configured, the client IP is resolved by checking the `X-Forwarded-For` header and skipping any addresses that match `trusted-proxies`.
    - **Pre-Shared Secret** (PSK-based): Clients must include a custom header `X-API-Token-PSK` (default, can be set via `app.token.preshared-secret-header-name`) with the value of a configured PSK (`app.token.preshared-secrets`, empty and disabled by default) in their requests. If the header is missing or the value does not match, access is denied with `403 Forbidden`.
- Enforce refresh token usage:
    - `REFRESH` tokens are only accepted on `/auth/renew`.
    - `REFRESH` token must match the `refreshToken` cookie.
- Return explicit auth error responses in JWT filter:
    - `403 Forbidden` for API token policy violations (IP whitelist / PSK / client IP resolution).
    - `401 Unauthorized` for all other authentication failures.
- Removed unused `RIGHT_UPDATE` right.
- From version 3.4.0 onwards, `net.kaczmarzyk:specification-arg-resolver` offers [character escaping support](https://github.com/tkaczmarzyk/specification-arg-resolver/tree/master#character-escaping-support). A newly introduced environment variable, `essencium.jpa.char-escaper`, can be used to control how special characters are escaped in LIKE-based specifications. By default, character escaping is disabled (`CharEscaper.DISABLED`)) to maintain the existing behavior. Any configuration must be specified as an environment variable as follows:

    ```yaml
    essencium:
      jpa:
        char-escaper:
          escape-character: "\\"
          characters-to-escape:
            - "%"
            - "_"
    ```

- Due to a change in Sentry, the custom `Feedback` class can no longer be used. Essencium will now rely on the implementation of `io.sentry.protocol.Feedback`. As a result, the class `de.frachtwerk.essencium.backend.model.Feedback` has been renamed to `de.frachtwerk.essencium.backend.model.SentryFeedback` and marked as deprecated. see (MIGRATION.md)[./MIGRATION.md] for further Information.
    - The previous endpoint `POST /sentry/feedback` now only supports the new format.
    - Until the in-house implementation is completely removed, the old format will still be accepted at the endpoint `POST /sentry/feedback`.

### 🐞 Bug Fixes

- Prevent validation error handling from crashing when a validation error has no arguments.
- fix: add missing `@Transactional` to `@Modifying` queries in `ApiTokenRepository` and `SessionTokenRepository` to ensure proper transaction handling.
- Removed unnecessary `@Transactional` annotations from methods in EssenciumScheduler.
- `POST /v1/users/{id}/terminate` now enforces ownership-based access control (`testAccess(spec)`) before fetching the target user, matching the pattern already used by `update`, `patch`, and `delete`. Previously, any user with `USER_UPDATE` could terminate sessions of any other user even when `@RestrictAccessToOwnedEntities` was configured.
- Fix predictable anti-enumeration delay generation by using SecureRandom instead of Random
- Fix resource leak when creating resource bundle translation files and preserve translation file exception causes.
- handle ClassCastException for numeric type conversions in BaseEssenciumUserDetails

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.11 to 3.5.14
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.30.0 to 8.43.0
- upgraded org.wiremock.integrations:wiremock-spring-boot from 4.0.8 to 4.2.1
- upgraded com.fasterxml.jackson:jackson-bom from 2.21.1 to 2.21.3
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.15 to 2.8.17
- upgraded net.kaczmarzyk:specification-arg-resolver from 3.2.2 to 3.4.0
- removed spring-boot-properties-migrator from dependencies

## Version `3.3.2` HOTFIX

### 🌟 Features

### 🐞 Bug Fixes

- change constructor visibility to protected in EssenciumUserUtil

### 🔨 Dependency Upgrades

## Version `3.3.1`

### 🌟 Features

- For consistency reasons, the utility class `UserUtil` has been renamed to `EssenciumUserUtil`. This change does not affect the functionality of the class, but it may require adjustments in the codebase if `UserUtil` was used directly.
- Added additional Methods in `EssenciumUserUtil` such as:
    - `getUserDetailsFromAuthenticationOrThrow(String reasonString)` - retrieves the `EssenciumUserDetails` from the current authentication context or throws an exception with the given reason-string if not available.
    - `hasAllRoles(EssenciumUserDetails<ID> userDetails, String... roles)` - checks if the user has all of the specified roles.
    - `hasOneOfRoles(EssenciumUserDetails<ID> userDetails, String... roles)` - checks if the user has at least one of the specified roles.
    - `getUserLocale()` - retrieves the locale of the user from the `EssenciumUserDetails`. If no locale is set, it returns the default locale.

### 🐞 Bug Fixes

- initialize rights set in Role class to avoid null pointer exceptions

### 🔨 Dependency Upgrades

- override com.fasterxml.jackson.core:jackson-core to version 2.21.1 (Spring Boot BOM uses version 2.19.4 which has some known vulnerabilities, see GHSA-72hv-8253-57qq)
- override org.apache.commons:commons-lang3 to version 3.20.0 (Spring Boot BOM uses version 3.17.0 which has some known vulnerabilities, see CVE-2024-47554)

## Version `3.3.0`

see (MIGRATION.md)[./MIGRATION.md] for further Information

### 🌟 Features

- Add `BaseEssenciumUserDetails` as common interface for `EssenciumUserDetails` and `BaseUserDetails`.
- Added automatic **type conversion for PATCH requests**: String values are now automatically converted to the target field type (primitives, date/time types, UUID, URL, URI, enums)
- **API-Token**: API tokens enable persistent, programmatic API access with defined rights.
    - `ApiToken` entity with status management, expiration tracking, and rights-based authorization
    - Token invalidation on user, role, or right modifications (API and session tokens)
    - Removed `API_DEVELOPER` from `BasicApplicationRights`
    - New rights in `AdditionalApplicationRights` (not assigned to any role by default):
        - `API_DEVELOPER` - Access to developer endpoints
        - `API_TOKEN` - Manage own API tokens
        - `API_TOKEN_ADMIN` - Manage all API tokens
        - `SESSION_TOKEN_ADMIN` - Manage all session tokens
    - REST endpoints at `/v1/api-tokens` for CRUD operations
    - Configurable token expiration (`app.auth.jwt.default-api-token-expiration`, default: 30 days)
- Added `UserUtil` for basic Operations on EssenciumUserDetails (renamed to `EssenciumUserUtil` in version `3.3.1` for consistency reasons)
    - getting EssenciumUserDetails-Implementation from Auth-Context
    - Role-checks
    - Right-checks
- For consistency reasons, the paths `GET “/v1/users/me/token` and `DELETE ”/v1/users/me/token/{id}` have been changed to `GET “/v1/users/me/tokens` and `DELETE ”/v1/users/me/tokens/{id}` (see AbstractUserController). No adjustment is required in the backend, but this change may result in a ⚠️ breaking change ⚠️ in the frontend.
- Login via OAuth for disabled users is not permitted any more

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.8 to 3.5.11
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.27.1 to 8.30.0
- upgraded net.sf.okapi.lib:okapi-lib-xliff2 from 1.47.0 to 1.48.0
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.14 to 2.8.15
- upgraded org.apache.maven.plugins:maven-surefire-plugin from 3.5.4 to 3.5.5
- upgraded org.apache.maven.plugins:maven-failsafe-plugin from 3.5.4 to 3.5.5
- upgraded org.apache.maven.plugins:maven-dependency-plugin from 3.9.0 to 3.10.0
- upgraded org.apache.maven.plugins:maven-source-plugin from 3.3.1 to 3.4.0
- upgraded org.sonatype.central:central-publishing-maven-plugin from 0.9.0 to 0.10.0

## Version `3.2.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- **Complete CORS Configuration Overhaul**: Replaced the simple `app.cors.allow: true/false` configuration with a comprehensive, fine-grained CORS configuration system. This provides much better control over security and flexibility for different deployment scenarios. **Migration required** - see [MIGRATION.md](MIGRATION.md).
    - **Removed**: `app.cors.allow` property (old on/off switch)
    - **New configuration properties**:
        - `app.cors.allowed-origins` - List of specific allowed origins (e.g., `https://app.example.com`)
        - `app.cors.allowed-origin-patterns` - List of origin patterns with wildcard support (e.g., `https://*.example.com`, `*`)
        - `app.cors.allow-credentials` - Enable/disable credentials (default: `true`)
        - `app.cors.allowed-methods` - HTTP methods to allow (default: all standard methods)
        - `app.cors.allowed-headers` - Headers to allow (default: `*`)
        - `app.cors.exposed-headers` - Headers to expose to client (default: `Authorization`)
        - `app.cors.max-age` - Preflight cache duration in seconds (default: `3600`)
    - **Environment variables**: All properties can be configured via environment variables (e.g., `APP_CORS_ALLOWED_ORIGINS`, `APP_CORS_ALLOWED_ORIGIN_PATTERNS`)
    - **Default configuration**: Pre-configured for local development with `localhost:3000`, `localhost:5173`, and `localhost:8098`
    - **Documentation**: Added detailed guides in [CORS_CONFIG.md](CORS_CONFIG.md) and [CORS_EXAMPLES.md](CORS_EXAMPLES.md)
- Added automatic **type conversion for PATCH requests**: String values are now automatically converted to the target field type (primitives, date/time types, UUID, URL, URI, enums)

### 🐞 Bug Fixes

- Fixes an issue with UUID primary keys in EssenciumUserDetailsType

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.6 to 3.5.8
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.23.0 to 8.27.1
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.13 to 2.8.14
- upgraded org.wiremock.integrations:wiremock-spring-boot from 3.10.6 to 4.0.8

## Version `3.1.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- Remapped configuration properties `essencium-backend.overrides.*` to `essencium.overrides.` to be consistent with the usual pattern. see [MIGRATION.md](MIGRATION.md))
- Renamed `InitProperties` to `EssenciumInitProperties` to be consistent with the usual pattern.
- Removed `phone` and `mobile` fields from AbstractBaseUser. It has been shown that these fields have never been needed, or at least not in this form, and are therefore obsolete. If an application requires such fields, they must be implemented in the respective project itself.
- As part of the harmonisation of class names, the class `UserDto` has been renamed to `BaseUserDto`. It can still be used directly or extended.
- The `UserProperties` class, which defined the format of the environment variables for user initialisation, has been removed. Instead, the `essencium.init.users` property now accepts a map in which all fields of a user class can be used as keys.

```yaml
essencium:
  init:
    users:
      - firstName: Admin # Camel case notation (as commonly used in class implementation)
        lastName: User
        username: devnull@frachtwerk.de
        password: adminAdminAdmin
        roles:
          - ADMIN
          - USER
        mobile: "+491234567890"
      - first-name: User # Hyphenated notation (as commonly used in environment variables -> converted internally to camel case notation)
        last-name: User
        username: devnull_user@frachtwerk.de
        password: userUserUser
        roles:
          - USER
```

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.22.0 to 8.23.0
- upgraded net.kaczmarzyk:specification-arg-resolver from 3.2.1 to 3.2.2

## Version `3.0.2`

### 🌟 Features

### 🐞 Bug Fixes

- Resolves an issue at application startup where all session tokens stored in the database were deleted. This occurred because the inheritance of `DataInitializer` was not properly checked within the surrounding aspect. With this release, if a call to `BaseUserRepository.*save*()`, `RoleRepository.*save*()`, or `RightRepository.*save*()` is made from a class within a package `initialization` that also inherits `de.frachtwerk.essencium.backend.configuration.initialization.DataInitializer`, the call is ignored. All other calls to `BaseUserRepository.*save*()`, `RoleRepository.*save*()`, or `RightRepository.*save*()` will continue to invalidate the associated SessionTokens (see version `3.0.0`).

### 🔨 Dependency Upgrades

- upgraded com.h2database:h2 from 2.3.232 to 2.4.240 (for testing & development)
- upgraded com.cosium.code:git-code-format-maven-plugin from 5.3 to 5.4
- upgraded com.cosium.code:google-java-format from 5.3 to 5.4

## Version `3.0.1`

### 🌟 Features

- removed deprecated methods finally (deprecated since version `2.5.0`)
    - `GET /v1/users/me/role"`
    - `GET /v1/users/me/role/rights"`
    - `RoleService -> getById(@NotNull final String id)`
    - `RoleService -> create(Role role)`
    - `RoleService -> update(@NotNull final String name, @NotNull final Role entity)`
    - `RoleService -> getRole(@NotNull final String roleName)`

### 🐞 Bug Fixes

- Fix the ClassCastException error that occurs when Long values are used as custom claims and then retrieved.

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.21.1 to 8.22.0.

## Version `3.0.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- migrated to `EssenciumUserDetails` as the default authentication user type
- updated `JwtAuthenticationToken` to return `EssenciumUserDetails<ID>` instead of `User`
- changed all `getPrincipal()` usages to return `EssenciumUserDetails<ID>`
- updated `UserController` and `UserService` to support new authentication user type
- added support for custom claims via `getAdditionalClaims()` in `User` entity
- removed `nonce` column from `FW_USER` table

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.19.1 to 8.21.1
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.10 to 2.8.13
- upgraded net.kaczmarzyk:specification-arg-resolver from 3.1.1 to 3.2.1
    - new optional env-parameter `essencium.jpa.ignore-case-strategy` (default `net.kaczmarzyk.spring.data.jpa.domain.IgnoreCaseStrategy.DATABASE_UPPER`)
      ```yaml
      essencium:
        jpa:
          ignore-case-strategy: database_upper # `database_lower`, `application` (deprecated and not recommended by library provider, see https://github.com/tkaczmarzyk/specification-arg-resolver?tab=readme-ov-file#in-version-v320)
      ```
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.5 to 3.5.6

## Version `2.12.0`

### 🌟 Features

- Add endpoint `POST /auth/logout` to terminate current Session
    - Deletes currently used SessionToken
    - redirects to `defaultLogoutRedirectUrl` set via `AppProperties` (`app.default-logout-redirect-url`, see [MIGRATION.md](MIGRATION.md))
    - Redirection can be overwritten by QueryParam `redirectUrl` (`POST /auth/logout?redirectUrl=https...`)
    - redirect Urls have to be whitelisted in `allowedLogoutRedirectUrls` (`app.allowed-logout-redirect-urls`). This list of Strings is defaulting to an empty list. Ensure `defaultLogoutRedirectUrl` is listed here. Regex-Matching using `*` is supported.
    - Any redirection is overridden for OAuth users by the value of `OAuth2ClientRegistrationProperties.ClientProvider#logoutUri`.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.5.4 to 3.5.5
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.18.0 to 8.19.1
- upgraded io.jsonwebtoken:jjwt.version from 0.12.6 to 0.13.0
- upgraded org.wiremock.integrations:wiremock-spring-boot from 3.10.0 to 3.10.6
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.8 t0 2.8.10

## Version `2.11.0`

⚠️ **Breaking Change** ⚠️

### 🌟 Features

- **Java 21**
- `ProxyAuthCodeTokenClient` – i.e. the theoretical possibility that the application contacts the authentication provider via a defined web proxy – has been removed. The implementation had no effect on the behavior of the OAuth client.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.4.5 to 3.5.4
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.13.2 to 8.18.0

## Version `2.10.3`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.5.0 to 8.13.2
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.8.5 to 2.8.6

## Version `2.10.2`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 8.4.0 to 8.5.0
- upgraded org.springframework.boot:spring-boot-starter-parent from `3.4.3` to `3.4.4`

## Version `2.10.1`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from `3.4.1` to `3.4.3`
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from `2.8.3` to `2.8.5`
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from `7.20.1` to `8.4.0`
- upgraded org.wiremock.integrations:wiremock-spring-boot from `3.6.0` to `3.9.0`
- upgraded net.kaczmarzyk:specification-arg-resolver from `3.1.0` to `3.1.1`

## Version `2.10.0`

### 🌟 Features

- switched from `com.github.tomakehurst.wiremock-standalone` to `org.wiremock.integrations:wiremock-spring-boot` for testing
- removed `commons-logging:commons-logging` from library (see [MIGRATION.md](MIGRATION.md))
- removed `jakarta.xml.bind:jakarta.xml.bind-api` from library (see [MIGRATION.md](MIGRATION.md))
- removed `org.glassfish.jaxb:jaxb-runtime` from library (see [MIGRATION.md](MIGRATION.md))
- removed `CheckedMailException` and replaced it with `MailException` & logging of the exception instead of throwing it. (see [MIGRATION.md](MIGRATION.md))
- updated license year to 2025

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from `3.3.5` to `3.4.1`
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.6.0 to 2.8.3
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.16.0 to 7.20.1

## Version `2.9.0`

### 🌟 Features

- The signature of the method `convertDtoToEntity` has been extended to include an `Optional<OUT> currentEntityOpt`, which contains the already persistent entity in the case of an update request. This can be used to carry out any necessary transfers of values from the database or validations. (see [MIGRATION.md](MIGRATION.md))
- refactor: `AbstractUserController` now extends `AbstractAccessAwareController`

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.3.3 to 3.3.5
- upgraded org.wiremock:wiremock-standalone from 3.9.1 to 3.9.2
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.14.0 to 7.16.0
- upgraded net.sf.okapi.lib:okapi-lib-xliff2 from 1.46.0 to 1.47.0

## Version `2.8.0`

### 🌟 Features

- `BasicRepresentation` can be used to create slim representations of entities. `BasicRepresentation` is very well suited for filling embedded objects or lists of objects in other representations.
- Each Controller now has a `GET .../basic` endpoint that returns a List of BasicRepresentations of the entity. Filtering via Specifications is possible
- `AbstractUserController` can now filter users by using a substring of an email.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.12.0 to 7.14.0
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.5.2.Final to 6.6.0.Final
- upgraded commons-logging:commons-logging from 1.3.3 to 1.3.4
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.3.2 to 3.3.3

## Version `2.7.0`

### 🌟 Features

- `AbstractUserController` now allows to test access to specific database entries before executing the actual request. This is done by using the `testAccess(<Specification>)` method provided by the `AbstractUserService`. This functionality has already been implemented and tested in the `AbstractAccessAwareController`.
- The role mapping and signup behavior can now be configured individually for each OAuth provider.

### 🐞 Bug Fixes

- Prevent NullPointerException in OAuth2SuccessHandler/AbstractUserService when OAuth-mapped internal role is not found
- Avoid calling DaoAuthenticationProvider on every request, which calls BCryptPasswordEncoder every time and causes performance problems.

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.3.0 to 3.3.2
- upgraded io.jsonwebtoken:jjwt-api from 0.12.5 to 0.12.6
- upgraded io.jsonwebtoken:jjwt-impl from 0.12.5 to 0.12.6
- upgraded io.jsonwebtoken:jjwt-jackson from 0.12.5 to 0.12.6
- upgraded org.wiremock:wiremock-standalone from 3.6.0 to 3.9.0
- upgraded com.unboundid:unboundid-ldapsdk from 7.0.0 to 7.0.1
- upgraded commons-logging:commons-logging from 1.3.2 to 1.3.3
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.10.0 to 7.12.0
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.5.0 to 2.6.0

## Version `2.6.0`

### 🌟 Features

- Updating the roles of a user or deleting a hole user object is only allowed, if after the request a user with at least one admin role remains in the system. (see [MIGRATION.md](MIGRATION.md))
- LDAP-Authentication - Enable Group Subtree Search, introduced environment variable `APP_AUTH_LDAP_GROUP_SEARCH_SUBTREE` (see [MIGRATION.md](MIGRATION.md))

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.6.0 to 7.10.0
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.2.4 to 3.3.0
- upgraded org.flywaydb:flyway-core and org.flywaydb:flyway-database-postgresql from 10.11.0 to 10.15.0
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.4.4.Final to 6.5.2.Final
- upgraded org.wiremock:wiremock-standalone from 3.5.3 to 3.6.0
- upgraded commons-logging:commons-logging from 1.3.1 to 1.3.2
- upgraded jakarta.servlet:jakarta.servlet-api from 6.0.0 to 6.1.0

## Version `2.5.14`

### 🌟 Features

- revert `The FallbackResourceResolver has been removed. URL paths that do not exist are no longer responded to with a DefaultSuccessPage.`

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded com.nulab-inc:zxcvbn from 1.8.2 to 1.9.0

## Version `2.5.13`

### 🌟 Features

- Documentation and messages on password security improved
- The FallbackResourceResolver has been removed. URL paths that do not exist are no longer responded to with a DefaultSuccessPage.
- Make JPA-Table-Name-Style configurable, Allow disabling Upper-Case-Table-Names. Default is Upper-Case-Table-Names.

### 🐞 Bug Fixes

- Boolean logic for parsing OIDC attributes corrected. Last name and first name were not correctly separated and assigned.
- Deletion of obsolete rights failed on application start if the right was assigned to a role
- NotAllowedException during RightInitialization (see [MIGRATION.md](MIGRATION.md))
- An expired but still existing SessionToken throws an Internal Server Error (HTTP 500)
- Role-Initialization failed if no default role was defined in the application.yaml

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.2.3 to 3.2.4
- upgraded com.unboundid:unboundid-ldapsdk from 6.0.11 to 7.0.0
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.3.0 to 2.5.0
- upgraded org.flywaydb:flyway-core from 10.9.1 to 10.10.0 (demo-application)
- upgraded org.flywaydb:flyway-database-postgresql from 10.9.1 to 10.10.0 (demo-application)

## Version `2.5.12`

### 🌟 Features

- OAuth2:
    - added Support for additional redirect URI after successful login
    - added `allowed-redirect-urls` to `application.yaml` to define allowed redirect URLs
    - fixed name mapping for OAuth2-Users

### 🐞 Bug Fixes

- prevent clearing the roles of a user during patch update

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.4.0 to 7.6.0
- upgraded org.eclipse.angus:jakarta.mail from 2.0.2 to 2.0.3

## Version `2.5.11`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.2.2 to 3.2.3
    - previously pinned org.springframework.security:spring-security-core to 6.2.2 due to CVE-2024-22234, now unpinned
    - previously pinned ch.qos.logback:logback-classic and ch.qos.logback:logback-core to 1.5.0, now unpinned
- upgraded org.wiremock:wiremock-standalone from 3.4.1 to 3.4.2
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.3.0 to 7.4.0

## Version `2.5.10`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.postgresql:postgresql from 42.7.1 to 42.7.2 (solving CVE-2024-1597)
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.4.3.Final to 6.4.4.Final
- upgraded org.flywaydb:flyway-core from 10.7.1 to 10.8.1
- upgraded org.flywaydb:flyway-database-postgresql from 10.7.1 to 10.8.1
- upgraded org.wiremock:wiremock-standalone from 3.3.1 to 3.4.1
- upgraded ch.qos.logback:logback-classic from 1.4.14 to 1.5.0
- upgraded ch.qos.logback:logback-core from 1.4.14 to 1.5.0
- pinned org.springframework.security:spring-security-core to 6.2.2 due to CVE-2024-22234, will be unpinned as soon as a new version of spring-boot-starter-parent is available

## Version `2.5.9`

### 🌟 Features

### 🐞 Bug Fixes

- NullPointerException in DefaultRightInitializer when right description is null

### 🔨 Dependency Upgrades

## Version `2.5.8`

### 🌟 Features

### 🐞 Bug Fixes

- time interval for deleting expired tokens

### 🔨 Dependency Upgrades

## Version `2.5.7`

### 🌟 Features

### 🐞 Bug Fixes

- Role-Update fails in DefaultUserInitializer using UUID Model

### 🔨 Dependency Upgrades

## Version `2.5.6`

### 🌟 Features

### 🐞 Bug Fixes

- duplicate violation during User-Initialization

### 🔨 Dependency Upgrades

- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.2.0 to 7.3.0
- upgraded org.flywaydb:flyway-core from 10.6.0 to 10.7.1
- upgraded org.flywaydb:flyway-database-postgresql from 10.6.0 to 10.7.1
- upgraded io.jsonwebtoken:jjwt-api from 0.12.3 to 0.12.4
- upgraded io.jsonwebtoken:jjwt-impl from 0.12.3 to 0.12.4
- upgraded io.jsonwebtoken:jjwt-jackson from 0.12.3 to 0.12.4
- upgraded com.cosium.code:git-code-format-maven-plugin from 5.1 to 5.3
- upgraded com.cosium.code:google-java-format from 5.1 to 5.3
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.4.2.Final to 6.4.3.Final

## Version `2.5.5`

### 🌟 Features

- The set of Rights inside RoleDto can either be a set of Strings or a Set of (Right-)Objects.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.jsonwebtoken:jjwt-api from 0.12.3 to 0.12.4
- upgraded io.jsonwebtoken:jjwt-impl from 0.12.3 to 0.12.4
- upgraded io.jsonwebtoken:jjwt-jackson from 0.12.3 to 0.12.4
- upgraded org.apache.httpcomponents.client5:httpclient5 from 5.3 to 5.3.1

## Version `2.5.4`

### 🌟 Features

- Multi-Language-Support for Error-Messages

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.springframework.boot:spring-boot-starter-parent from 3.2.1 to 3.2.2
    - :warning: Due to a changed error handling of `HandlerMethodValidationException` on the part of Spring Boot, the notes in the migration guide must be observed. See [MIGRATION.md](MIGRATION.md) for more information.

## Version `2.5.3`

### 🌟 Features

### 🐞 Bug Fixes

- fix overwriting password during user initialization

### 🔨 Dependency Upgrades

## Version `2.5.2`

### 🌟 Features

- re-implementation of `DefaultRoleInitializer.getAdditionalRoles` to allow role initialization during development

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.5.1`

### 🌟 Features

- Removed deprecated `Model.class`
- Removed deprecated `NativeIdModel.class`
- Removed deprecated `InvalidCredentialsException.class`. Use one of the known subclasses of AuthenticationException instead. See https://docs.spring.io/spring-security/site/docs/current/api/org/springframework/security/core/AuthenticationException.html
- Removed deprecated `UnauthorizedException.class`. Use one of the known subclasses of AuthenticationException instead. See https://docs.spring.io/spring-security/site/docs/current/api/org/springframework/security/core/AuthenticationException.html
- Removed deprecated `CurrentUserController.class` which forwarded all requests to `/v1/me/*` to `/v1/users/me/*` for backward compatibility reasons.
- Removed `spring-boot-starter-hateoas` dependency from base library. See Migration Guide for more information.
- Introduced `@ExposesEntity` annotation to replace `@ExposesResourceFor` (`spring-boot-starter-hateoas`) annotation. See Migration Guide for more information.
- optimised Gender-appropriate language

### 🐞 Bug Fixes

- fix `/auth/renew` endpoint (CSRF)

### 🔨 Dependency Upgrades

- upgraded org.apache.maven.plugins:maven-surefire-plugin from 3.2.3 to 3.2.5
- upgraded org.apache.maven.plugins:maven-failsafe-plugin from 3.2.3 to 3.2.5

## Version `2.5.0`

### 🌟 Features

- Database dependencies removed from base library. See Migration Guide for more information.
- Users can now be assigned to multiple roles. The rights of the user result from the sum of the rights of the assigned roles.
- Roles and Users can now be created via environment variables. For more information see [MIGRATION.md](MIGRATION.md)
- With regard to the environment variables, the previous root element 'essencium-backend' has been renamed to '
  essencium'. For more information see [MIGRATION.md](MIGRATION.md)

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded net.sf.okapi.lib:okapi-lib-xliff2 from 1.45.0 to 1.46.0

## Version `2.4.11`

### 🌟 Features

### 🐞 Bug Fixes

- fixed NPE in LoginMailTemplate

### 🔨 Dependency Upgrades

- upgraded org.flywaydb:flyway-core from 10.3.0 to 10.4.0
- upgraded org.flywaydb:flyway-database-postgresql from 10.3.0 to 10.4.0
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.2.0 to 3.2.1

## Version `2.4.10`

### 🌟 Features

- Deprecated `UnauthorizedException`. Use implementations of
  `org.springframework.security.core.AuthenticationException` (https://docs.spring.io/spring-security/site/docs/current/api/org/springframework/security/core/AuthenticationException.html)
  instead.
- Deprecated `InvalidCredentialsException`. Use implementations of
  `org.springframework.security.core.AuthenticationException` (https://docs.spring.io/spring-security/site/docs/current/api/org/springframework/security/core/AuthenticationException.html)
  instead.
- switch to `devnull@frachtwerk.de` as default admin user

### 🐞 Bug Fixes

- fix HTTP-Error 500 if an expired refresh token is used to renew an access token

### 🔨 Dependency Upgrades

- upgraded org.flywaydb:flyway-core from 10.1.0 to 10.3.0
- upgraded org.flywaydb:flyway-database-postgresql from 10.1.0 to 10.3.0
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.4.0.Final to 6.4.1.Final
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 7.0.0 to 7.1.0

## Version `2.4.9`

### 🌟 Features

- introduced endpoint `/auth/oauth-registrations` to list all OAuth2 registrations so that any frontend can display them dynamically

### 🐞 Bug Fixes

- fix NPE when logging in for the first time

### 🔨 Dependency Upgrades

- upgraded ch.qos.logback:logback-classic from 1.4.12 to 1.4.14
- upgraded ch.qos.logback:logback-core from 1.4.12 to 1.4.14
- upgraded org.springdoc:springdoc-openapi-starter-webmvc-ui from 2.2.0 to 2.3.0
- upgraded org.apache.httpcomponents.client5:httpclient5 from 5.2.2 to 5.2.3
- upgraded org.apache.maven.plugins:maven-javadoc-plugin from 3.6.2 to 3.6.3

## Version `2.4.8`

### 🌟 Features

- Introduction of the APP_DOMAIN environment variable:
    - APP_DOMAIN is used to set the domain of the cookies. APP_DOMAIN contains only the domain without protocol and port (`localhost`).
    - APP_URL is used for branding and redirects. APP_URL contains the protocol, domain and port (
      `http://localhost:8098`).
    - This change reverts the change of version `2.4.7` and introduces a new environment variable.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.3.1.Final to 6.4.0.Final

## Version `2.4.7`

### 🌟 Features

- several changes to internal methods for token generation
- RefreshToken: In addition to the existing `accessToken`, a `refreshToken` is introduced. This is only required for the creation of further `accessToken` at the `/renew` endpoint. The `refreshToken` is set as a cookie that is only permitted for use at the refresh endpoint.
- Users receive an email notification on every new login.
- New RegEx for Mail-Validation

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded io.jsonwebtoken:jjwt-* from 0.12.2 to 0.12.3
- upgraded org.jacoco:jacoco-maven-plugin from 0.8.10 to 0.8.11
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 6.31.0 to 6.34.0
- upgraded org.apache.maven.plugins:maven-failsafe-plugin from 3.1.2 to 3.2.2
- upgraded org.apache.maven.plugins:maven-surefire-plugin from 3.2.1 to 3.2.2
- upgraded org.apache.maven.plugins:maven-javadoc-plugin from 3.6.0 to 3.6.2
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.1.5 to 3.2.0
- upgraded org.hibernate.orm:hibernate-jpamodelgen from 6.3.1.Final to 6.3.2.Final
- upgraded org.flywaydb:flyway-* from 9.22.3 to 10.1.0
- upgraded org.apache.httpcomponents:httpclient5 from 5.2.1 to 5.2.2
- upgraded org.postgresql:postgresql from 42.6.0 to 42.7.0
- upgraded org.wiremock:wiremock from 3.2.0 to 3.3.1 and switched to wiremock-standalone
- upgraded org.cyclonedx:cyclonedx-maven-plugin from 2.7.9 to 2.7.10

## Version `2.4.6`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- upgraded com.cosium.code:git-code-format-maven-plugin from 4.3 to 5.1
- upgraded com.cosium.code:google-java-format from 4.3 to 5.1
- upgraded io.jsonwebtoken:jjwt-jackson from 0.11.5 to 0.12.2
- upgraded io.jsonwebtoken:jjwt-impl from 0.11.5 to 0.12.2
- upgraded io.jsonwebtoken:jjwt-api from 0.11.5 to 0.12.2
- upgraded org.flywaydb:flyway-core from 9.22.2 to 9.22.3
- upgraded org.springframework.boot:spring-boot-starter-parent from 3.1.4 to 3.1.5
- upgraded io.sentry:sentry-spring-boot-starter-jakarta from 6.30.0 to 6.32.0
- upgraded org.jacoco:jacoco-maven-plugin from 0.8.10 to 0.8.11

## Version `2.4.5`

### 🌟 Features

- revert maven structure changes (parent pom, child pom's for each module) due to problems with maven publishing

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.4.4`

### 🌟 Features

- new maven structure (parent pom, child pom's for each module)

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- spring-boot: `3.1.3` -> `3.1.4`
- maven-javadoc-plugin: `3.5.0` -> `3.6.0`
- flyway-core: `9.19.4` -> `9.22.2`
- unboudid-ldapsdk: `6.0.9` -> `6.0.10`
- hibernate-jpamodelgen: `6.2.7.Final` -> `6.3.1.Final`

## Version `2.4.3`

### 🌟 Features

### 🐞 Bug Fixes

- fix: Immutable Map causes UnsupportedOperationException

### 🔨 Dependency Upgrades

- bump `com.h2database:h2` from `2.2.220` to `2.2.224`
- bump `io.sentry:sentry-spring-boot-starter-jakarta` from `6.28.0` to `6.29.0`
- bump `org.apache.maven.plugins:maven-javadoc-plugin` from `3.5.0` to `3.6.0`

## Version `2.4.2`

### 🌟 Features

### 🐞 Bug Fixes

- fix typo in `docker/build_docker_image.sh`

### 🔨 Dependency Upgrades

- upgrade to Spring Boot `3.1.3`
- upgrade `com.nulab-inc:zxcvbn` from `1.8.0` to `1.8.2`
- upgrade `io.sentry:sentry-spring-boot-starter-jakarta` from `6.27.0` to `6.28.0`
- upgrade `org.springdoc:springdoc-openapi-starter-webmvc-ui` from `2.1.0` to `2.2.0`
- upgrade `org.yaml:snakeyaml` from `2.0` to `2.2`

## Version `2.4.1`

### 🌟 Features

- add `loginDisabled` flag to user dto's

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.4.0`

### 🌟 Features

- Refactoring according to the new name of the project
- Cleanup Postman collection

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.3.0`

### 🌟 Features

- free choice of ID strategy (Global ID, ID per table, UUID) for entities
- Introduction of three basic implementation libraries for an easy start in application development
    - essencium-backend-identity-model (using ID per table as ID strategy, on PostgreSQL)
    - essencium-backend-sequence-model (using Global ID as ID strategy, on PostgreSQL)
    - essencium-backend-uuid-model (using UUID as ID strategy)
- Restructuring of the role-rights model

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.2.5`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- Upgraded Spring Boot from `3.1.0` to `3.1.2`
    - fixes CVE-2023-34036 (spring-hateoas)
    - fixes CVE-2023-34034 (spring-security-web & spring-security-config)
    - fixes CVE-2023-34035 (spring-security-config)
- Upgraded `io.sentry:sentry-spring-boot-starter-jakarta` from `6.25.0` to `6.25.2`
- Upgraded `com.lazerycode.jmeter:jmeter-maven-plugin` from `3.7.0` to `3.8.0`

## Version `2.2.4`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- Upgraded Spring Boot from `3.1.0` to `3.1.1`
    - fixes CVE-2023-34981
- Upgraded `com.github.tomakehurst:wiremock` from `3.0.0-beta-9` to `3.0.0-beta-10`
- Upgraded `com.h2database:h2` from `2.1.214` to `2.2.220`
- Upgraded `io.sentry:sentry-spring-boot-starter-jakarta` from `6.22.0` to `6.25.0`
- Upgraded `com.nulab-inc:zxcvbn` from `1.7.0` to `1.8.0`
- Upgraded `org.hibernate.orm:hibernate-jpamodelgen` from `6.2.4.Final` to `6.2.6.Final`

## Version `2.2.3`

### 🌟 Features

### 🐞 Bug Fixes

- fix: Immutable Map causes UnsupportedOperationException

### 🔨 Dependency Upgrades

## Version `2.2.2`

### 🌟 Features

- added GNU LGPL license header to all files

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.2.1`

### 🌟 Features

- make UserRepository and RoleService accessible by inhabitants of AbstractUserService

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.2.0`

### 🌟 Features

- AbstractUserController now allows to choose Representation-Entity. Default is User-Entity.

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.1.1`

### 🌟 Features

- Sentry-Yaml Configuration
- Adding new Post-Method for User-Feedback (Sentry)

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.1.0`

### 🌟 Features

- Upgraded Spring Boot from `3.0.6` to `3.1.0`
    - Reconfigured `HttpSecurity` since e.g. `cors()` ist deprecated and marked for removal and has to be replaced by `cors(Customizer.withDefaults())` (see https://github.com/spring-projects/spring-security/releases/tag/6.1.0)
- Upgraded `com.github.tomakehurst.wiremock` from `3.0.0-beta-8` to `3.0.0-beta-9`
- Upgraded `unboundid-ldapsdk` from `6.0.8` to `6.0.9`
- Upgraded `jakarta.mail` from `2.0.1` to `2.0.2`
- Upgraded `sentry-spring-boot-starter-jakarta` from `6.18.1` to `2.22.0`
- Upgraded `specification-arg-resolver` from `3.0.1` to `3.1.0`
- Upgraded `hibernate-jpamodelgen` from `6.2.1.Final` to `6.2.4.Final`
- Upgraded `yclonedx-maven-plugin` from `2.7.7` to `2.7.9`
- removed jetbrains-annotations dependency (see https://git.frachtwerk.de/web-starter/backend/-/issues/190)
- fix `createdBy` and `updatedBy` being null in PUT requests (see https://git.frachtwerk.de/web-starter/backend/-/issues/128)
- init `getAllowedMethods()` in AccessAwareController. This method provides a default set of allowed HTTP-Methods and can be overridden if needed. By default, the following methods are offered in the OPTIONS request:
  `HttpMethod.GET, HttpMethod.HEAD, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE, HttpMethod.OPTIONS` (see https://git.frachtwerk.de/web-starter/backend/-/issues/177)

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.0.8`

### 🌟 Features

### 🐞 Bug Fixes

- fix sentry integration (wasn't sending anymore)

## Version `2.0.7`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- `com.github.tomakehurst.wiremock`: `3.0.0-beta-4` -> `3.0.0-beta-7`
    - test dependency, no breaking changes
- `org.springdoc.springdoc-openapi-starter-webmvc-ui`: `2.0.4` -> `2.1.0`
    - several internal dependency upgrades, no breaking changes
- `io.sentry.sentry-spring-boot-starter`: `6.16.0` -> `6.17.0`
    - several additional parameters which can be transmitted, no breaking changes
- `org.hibernate.orm.hibernate-jpamodelgen`: `6.1.7.Final` -> `6.2.1.Final`
    - deprecation of several methods:
        - deprecate GenerationTime
        - deprecate @Target, @Proxy, @Polymorphism
        - deprecate FilterKey and QuerySpacesHelper
        - deprecated CacheModeType
        - deprecate lock(entityName,...)
        - SelectionQuery.setAliasSpecificLockMode() confusion
        - deprecate LockRequest and buildLockRequest(), and have lock() accept LockOptions
        - deprecate SessionFactory.getFilterDefinition()
    - several improvements and bugfixes
    - no breaking changes concerning the essencium backend

## Version `2.0.6`

### 🌟 Features

### 🐞 Bug Fixes

- Fix: LDAP-Group-Sync

### 🔨 Dependency Upgrades

## Version `2.0.5`

### 🌟 Features

- Replace dedicated info endpoint with actuator

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.0.4`

### 🌟 Features

- Prevent default admin creation when an admin user is already present

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.0.3`

### 🌟 Features

- Set 'protected' flag for USER role to 'false'

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.0.2`

### 🌟 Features

- Make admin-user configurable in environment variables
- switched from `springfox-swagger-ui` to `springdoc-openapi-starter-webmvc-ui`
    - Breaking Change in documenting an API:
        - https://springdoc.org/v2/#migrating-from-springfox

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

## Version `2.0.1`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades

- Spring Boot -> 3.0.5 (https://github.com/spring-projects/spring-boot/releases/tag/v3.0.5)

## Version `2.0.0`

### 🌟 Features

- `javax`-packages migrated to corresponding `jakarta`-packages
- code formatter upgraded from `1.39` -> `4.2`
    - added `jvm.config` according to https://github.com/Cosium/git-code-format-maven-plugin
- CI/CD-Pipeline-Images upgraded to openjdk-17
- Docker base image switched to `amazoncorretto:17`
- Dependencies upgraded to Spring Boot 3.0.x versions
- No more support for Java versions < 17 as several dependencies require Java 17.
- Hibernate 6.1.x Breaking Changes
    - `GenericGenerator` deprecated (see Migration)
    - Table- and entity-naming strategies have changed.
- Removed deprecated `RestrictToOwnedEntities`

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades
