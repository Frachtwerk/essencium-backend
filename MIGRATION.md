# Migration Guide

## Version `4.2.0`

### JSpecify instead of Jakarta `@NotNull` for nullness

Essencium declares nullness with JSpecify. All packages except those with entities, DTOs, representations and configuration properties are `@NullMarked`: parameters and return values are non-null unless annotated with `@Nullable`. Jakarta `@NotNull` stays on entities, DTOs, configuration properties and controller parameters.

- Spring Data enforces `@NullMarked` for the Essencium repositories: passing `null` to a non-null parameter, e.g. `RoleRepository.findByName(null)`, throws an `InvalidDataAccessApiUsageException` instead of running a query with `null`. Your own repositories extending e.g. `BaseUserRepository` are only checked if their package is `@NullMarked` as well.
- `RoleService.getByName`, `RoleService.getDefaultRole`, `RoleRepository.findByName`, `RightRepository.findByAuthority` and `SessionTokenRepository.getSessionTokenById` are now declared `@Nullable`. They could return `null` before.
- Lombok `@NonNull` was removed, and with it the generated null checks in `ApiTokenAssembler`, `UserRepresentationDefaultAssembler` and `LikeConcatenated`. `UserRepresentationDefaultAssembler.toModel` still rejects `null`. `@NonNull` on your own assemblers keeps working, but is no longer needed to declare the contract.

**Action required:**

- Kotlin, NullAway or similar checkers may report new errors in code that calls or overrides Essencium methods. Handle `null` or adjust the signatures.
- If a class of yours is annotated with `@Validated` and overrides an Essencium service method, remove Jakarta constraints from the parameters of that method. Bean Validation rejects them with `HV000151`, because the overridden method no longer declares them.

## Version `4.1.0`

Essencium is now based on Spring Boot 4.2.1. Read the [Spring Boot 4.2 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes) for your own application, in particular:

- Classes, methods and properties deprecated in Spring Boot 4.0 have been removed. Fix deprecation warnings on 4.1 before upgrading.
- `server.tomcat.servlet.use-relative-redirects` now defaults to `true`, so Tomcat sends relative `Location` headers. Set it to `false` if a client or proxy relies on absolute redirect URLs.
- `server.forward-headers-strategy` is deprecated in favor of `server.request.header.forwarded.strategy` (`native` is now `web-server`). `X-Forwarded-Prefix` is only honored with `server.request.header.forwarded.use-prefix: true`.
- `RestTemplate` and `TestRestTemplate` are deprecated for removal. Use `RestClient` and `RestTestClient` instead.
- `LongTaskTimer` metrics for observations are no longer created by default (`management.metrics.observations.include-active-long-task-timer`).
- Spring Framework 7.1.1 limits nested property paths in web data binding (`@ModelAttribute`, form and query parameters) to a depth of 5 and answers deeper paths with 400. JSON request bodies are not affected. Raise the limit with `WebDataBinder.setMaxNestedPathDepth()` in an `@InitBinder` method if needed.

Adding the `spring-boot-properties-migrator` dependency temporarily (it is not part of Essencium) reports configuration keys that need migrating at startup.

### `NoopPermissionEvaluator` is no longer a Spring bean

Spring Security 7.2 (Spring Boot 4.2) autowires a single `PermissionEvaluator` bean. To avoid ambiguity, `DelegatingPermissionEvaluator` is now `@Primary` and `NoopPermissionEvaluator` lost its `@Component` annotation. `DelegatingPermissionEvaluator` already used its own internal instance, so `hasPermission()` behaves as before.

**Action required:** Only if your application injects `NoopPermissionEvaluator`: instantiate it directly (`new NoopPermissionEvaluator()`) or inject `PermissionEvaluator`, which now resolves to `DelegatingPermissionEvaluator`. Custom entity checks stay as they are: implement `EntityPermissionEvaluator` as a bean, `DelegatingPermissionEvaluator` picks it up. Do not declare another `@Primary` `PermissionEvaluator`.

### Removal of `ant_path_matcher`

Spring Boot 4.2 removed `spring.mvc.pathmatch.matching-strategy: ant_path_matcher`; the application fails to start if it is still set.

**Action required:** Remove the property from your configuration. Check your own request mappings for patterns `PathPatternParser` does not accept, most notably `**` anywhere but at the end of a pattern.

### No constraints on parameters of overriding methods

Bean Validation forbids constraints such as `@NotNull` on parameters of methods that override or implement another method (e.g. `compareTo`, `equals`). With classmate 1.8.0 (Spring Boot 4.2), Hibernate Validator detects this and fails validation with `HV000151` – for entities on every insert or update.

**Action required:** Remove such constraints from your own entities and DTOs; use `Objects.requireNonNull` where a null check is needed.

### Access rules: `EssenciumEndpointAccess` and `EndpointAccessCustomizer`

The access rules (protected, public, optional authentication) moved from static matchers in `WebSecurityConfig` into the bean `EssenciumEndpointAccess`. Applications extend or override them with `EndpointAccessCustomizer` beans, see [Security](docs/pages/architecture/components/security.mdx#customizing-the-access-rules). With the default rules and no servlet path, runtime behavior is unchanged, except for the points below.

**Action required:**

- If your application **overrides `WebSecurityConfig`**: its constructor has an additional parameter `EssenciumEndpointAccess`. Replace own matchers for public or protected paths with an `EndpointAccessCustomizer`.
- If your application **sets a servlet path** (`spring.mvc.servlet.path`, `SPRING_MVC_SERVLET_PATH`): the rules are now relative to it, so `/v1/**` protects `/api/v1/**`. Before, these requests bypassed Spring Security: tokens were ignored and endpoints without method security were reachable anonymously. Write your own rules without the servlet path, like your request mappings.
- If your application has **endpoints outside `/v1/**`** that need authentication: they were and are public unless a rule protects them. Add `protect(...)` rules.
- **`HEAD`** requests follow the rules for `GET`. Anonymous `HEAD /v1/translations/**` is now public like `GET`.
- **OpenAPI:** public Essencium operations are documented with `security: []`, `/v1/contact` with optional authentication. Own workarounds for this, e.g. an `OpenApiCustomizer` clearing the security of `/auth/token`, are no longer needed.

### Token renewal below a context path or servlet path

The `refreshToken` cookie now has the path `<context path><servlet path>/auth/renew` (before: always `/auth/renew`), and the refresh token is accepted for that URI. Before, renewal failed with a context path or servlet path, because the browser did not send the cookie.

**Action required:** None for the default setup. If your code calls or overrides `AuthenticationController#postLogin`, add the new `HttpServletRequest` parameter.

### `POST /v1/set-password` validates its request body

A missing or empty reset token is rejected with 400, and the new password has to satisfy `@StrongPassword`, like for `PUT /v1/users/me/password`.

**Action required:** Make sure your frontend shows the validation error when a user chooses a weak password.

## Version `4.0.2`

### Email addresses are normalized on every save

`AbstractBaseUser` now trims and lower-cases `email` in a `@PrePersist`/`@PreUpdate` hook (`AbstractBaseUser.normalizeEmail(String)`). Before, this only happened on user creation, so PUT and PATCH could store e.g. `User.Name@mail.dev` next to an existing `user.name@mail.dev`; `findByEmailIgnoreCase` then finds two users and the login fails for both.

**Action required:** Existing rows are not touched by the hook. Add a migration to your application (adjust the table name):

```sql
-- 1. must return no rows; resolve duplicates manually otherwise
SELECT lower(trim(email)), count(*) FROM "user" GROUP BY lower(trim(email)) HAVING count(*) > 1;

-- 2. normalize existing data
UPDATE "user" SET email = lower(trim(email)) WHERE email <> lower(trim(email));
```

Optional, as a safeguard against writes bypassing JPA (PostgreSQL):

```sql
CREATE UNIQUE INDEX user_email_lower_uindex ON "user" (lower(email));
```

Session and API tokens store the username at issue time; tokens of users whose email changed in step 2 should be invalidated (or simply expire).

## Version `4.0.0`

### RFC 9457 `ProblemDetail` error responses

All error responses are now `application/problem+json` (`GlobalExceptionHandler` + `ProblemDetailFactory`); the `ErrorResponse` DTO and `RestExceptionHandler` are gone.

**Action required:**

- Clients: read `detail` instead of `message`; validation errors moved to `fieldErrors[].field` / `fieldErrors[].message`. New fields: `type` (`urn:frachtwerk:error:<CODE>`), `instance`, `timestamp`, optional `stackTrace`.
- `@ResponseStatus` was removed from `ResourceNotFoundException`, `InvalidInputException`, `NotAllowedException`, `DuplicateResourceException`, `ResourceUpdateException` and `TokenInvalidationException`. Applications that replace `GlobalExceptionHandler` with their own advice must map these themselves, otherwise they end up as 500. `@ResponseStatus` declared on your own exception classes is still honoured.
- `detail` and `stackTrace` follow `spring.web.error.include-message` / `include-stacktrace`, `fieldErrors` follows `include-binding-errors` (Spring Boot 4 moved these from `server.error.*`). All default to `never`, i.e. `detail` is `"An error occurred"` unless configured otherwise.
- An exception carrying only a status — `ResponseStatusException`, the Spring MVC exceptions — reports the code matching that status, so a 401 is `AUTHENTICATION_FAILED` and not a generic one. `CONFLICT` and `CLIENT_ERROR` were added for this.
- `JwtAuthenticationFailureHandler` gained a constructor parameter (`ProblemDetailWriter`) so that errors raised in the security filter chain — a missing or expired token, most notably — are `problem+json` as well. A ⚠️ breaking change ⚠️ for projects instantiating it directly.
- `InternalAuthenticationServiceException` (authentication backend unreachable) now yields 500 and is logged at ERROR instead of passing as a 401.
- Optional: `essencium.error.urn-prefix` (default `urn:frachtwerk:error:`).
- Extension points on `GlobalExceptionHandler`: `createProblemDetail(...)` is passed by every response including the inherited Spring MVC types and validation errors; `createResponseEntity(...)` adjusts headers or status; `createResponse(...)` serves your own `@ExceptionHandler` methods. Implement `ProblemErrorCode` for your own codes.

### Spting Boot 4

With this release of Essencium, the codebase is being migrated to Spring Boot 4. A comprehensive summary of all the changes is provided at:
- https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes 
- https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Release-Notes

### Hibernate 7: Remove `globally_quoted_identifiers`

Spring Boot 4 upgrades to Hibernate 7, which replaces the deprecated `CamelCaseToUnderscoresNamingStrategy` with `PhysicalNamingStrategySnakeCaseImpl`.

**The key behavioral difference:** the new `PhysicalNamingStrategySnakeCaseImpl` skips the camelCase→snake_case conversion for **quoted** identifiers and returns them unchanged. The old `CamelCaseToUnderscoresNamingStrategy` always applied the conversion regardless of quoting status.

`hibernate.globally_quoted_identifiers=true` marks **all** identifiers as quoted — including those derived internally from class and field names (e.g. `SessionToken`, `issuedAt`). The combination of both settings causes:

- `SessionToken` → `SESSIONTOKEN` instead of `SESSION_TOKEN` (no underscore)
- `issuedAt` → `issuedAt` instead of `issued_at` (no conversion)

resulting in `SchemaManagementException` or incorrect table and column names.

**Action required:** Remove `hibernate.globally_quoted_identifiers=true` to avoid disabling Hibernate 7 snake_case conversion for quoted identifiers.

For H2-based profiles that need quoting for reserved keywords (for example columns named `key` or `value`), use targeted keyword quoting instead of global quoting:

```yaml
# Before (remove)
spring:
  jpa:
    properties:
      hibernate:
        globally_quoted_identifiers: true

# After (H2-friendly replacement)
spring:
  jpa:
    properties:
      hibernate:
        auto_quote_keyword: true
```

This keeps reserved-word handling intact while preserving Hibernate 7 camelCase to snake_case conversion for regular identifiers.

`auto_quote_keyword` quotes only identifiers that are SQL keywords for the active dialect (for example `key`, `value`) instead of forcing quotes for every table/column name.

### Hibernate 7: Physical naming strategy for table names

The internal implementation of `DataNamingConfig` has been updated: `PhysicalNamingStrategySnakeCaseImpl` (the replacement for the deprecated `CamelCaseToUnderscoresNamingStrategy`) skips snake_case conversion for quoted identifiers. In the current `DataNamingConfig` implementation, `toPhysicalTableName` still delegates to the superclass strategy, so custom naming strategies must not assume quoted identifiers will be unquoted automatically before conversion. Applications that override `DataNamingConfig` or configure the naming strategy directly and require snake_case conversion for quoted table identifiers must handle that explicitly.

### Build: switched from `git-code-format-maven-plugin` to `spotless-maven-plugin`

The change is internal to essencium-backend's own build. **Downstream projects
that consume essencium-backend as a Maven dependency are not affected** — your
own code does not need the LGPL header, and you do not have to switch
formatters. You may keep using whatever formatter you prefer in your project.

If you maintain a downstream project that copied the **formatter configuration**
from this repository (or one of the demo modules) verbatim, update your pom:

- Remove the `<plugin>` block for `com.cosium.code:git-code-format-maven-plugin`
  and its `install-formatter-hook` / `validate-code-format` executions.
- If you want Spotless, add the `<plugin>` block for
  `com.diffplug.spotless:spotless-maven-plugin` (the configuration in the
  parent `pom.xml` is a starting point). The `<licenseHeader>` rule
  in our config enforces the LGPL-3.0 block on essencium-backend's own
  sources — your project does **not** need any license header on your code.
  You may either drop the `<licenseHeader>` block entirely, or keep one
  pointing at your own header file (LGPL or otherwise) if you want Spotless
  to enforce a project-specific notice.
- Replace any `mvn git-code-format:format-code` invocations (CI scripts,
  Makefiles, IDE run configs) with `mvn spotless:apply`.
- Replace `mvn git-code-format:validate-code-format` with `mvn spotless:check`
  (or rely on `mvn verify`, where `spotless:check` is bound by default).
- The git pre-commit hook installed by the old plugin is no longer needed —
  formatting is enforced by `mvn verify` and a dedicated CI job. If you ever
  ran `mvn git-code-format:install-hooks` locally, delete the leftover hook
  files; otherwise every commit will fail with
  `No interface com.cosium.code.format_spi.CodeFormatter instance found`:
  ```bash
  rm .git/hooks/pre-commit .git/hooks/essencium-backend.git-code-format.pre-commit.sh
  ```
- Spotless has no pre-commit hook. For local enforcement, run
  `mvn spotless:install-git-pre-push-hook` once to install a pre-push hook
  that runs `spotless:check` before each push.

The Spotless rules enabled in this repository are: `googleJavaFormat`,
`removeUnusedImports`, `forbidWildcardImports`, and `importOrder`, plus the
LGPL `licenseHeader` (which only applies to essencium-backend's own sources).
`forbidWildcardImports` fails the build on any `import …*;` line — expand
wildcards to explicit imports if your code currently uses them.

### Build: `layertools` jarmode removed — migrate layer extraction to `tools`

Spring Boot 4.1 removed the `layertools` jarmode ([release notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes#layertools-support)). Any Docker build or script that extracts a layered jar with `java -Djarmode=layertools -jar app.jar extract` now fails with:

```
Error: Unsupported jarmode 'layertools'
```

**This only affects you if you build a layered Docker image** (extracting the jar into `dependencies/`, `spring-boot-loader/`, `snapshot-dependencies/`, and `application/` layers and `COPY`ing them into a runtime image). If you run the fat jar directly, no change is needed.

Replace `layertools` with the `tools` jarmode. **The `--layers` flag is required**: without it, `tools` extracts a non-layered layout (a runnable jar plus a `lib/` directory), the layer directories are never created, and your `COPY extracted/<layer>/ ./` steps fail with "not found".

```bash
# Before
java -Djarmode=layertools -jar app.jar extract --destination ./extracted

# After
java -Djarmode=tools -jar app.jar extract --layers --destination ./extracted
```

The layer directory names are the same, so the `COPY` steps in your Dockerfile
stay nearly the same:

```dockerfile
COPY --from=build /build/target/extracted/dependencies/ ./
COPY --from=build /build/target/extracted/application/ ./
```

**The runtime layout and entrypoint change as well.** To be clear about *why*: `org.springframework.boot.loader.launch.JarLauncher` itself is **not deprecated or removed** — the class still exists in Spring Boot 4. Only the `layertools` jarmode was removed. The entrypoint change below is a *consequence* of the extraction layout produced by `tools extract --layers`, not of any deprecation of `JarLauncher`.

Unlike `layertools`, the default `tools` extraction does *not* explode the application into `BOOT-INF/classes` plus a `spring-boot-loader/` layer holding the loader classes. Instead:

- `application/` contains a **thin runnable jar** (`Main-Class` = your application, with a manifest `Class-Path` pointing at `lib/`),
- `dependencies/` contains the libraries under `lib/`,
- `snapshot-dependencies/` is **empty** and no longer needed
- `spring-boot-loader/` is **empty** — the loader classes (and thus `JarLauncher`) are not extracted into a layer.

Because `JarLauncher` is no longer on the classpath in this layout, a Dockerfile
that still uses it as its entrypoint fails at runtime with:

```
Error: Could not find or load main class org.springframework.boot.loader.launch.JarLauncher
```

Start the extracted application jar directly instead. With the four layers copied into the working directory, the application jar sits next to `lib/`, so a glob matches the single jar. This matches Spring Boot's [official recommended Dockerfile](https://docs.spring.io/spring-boot/reference/packaging/container-images/dockerfiles.html), which likewise runs the extracted jar directly:

```dockerfile
# Before (layertools)
ENTRYPOINT [ "sh", "-c", "java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher" ]

# After (tools) — run the extracted application jar directly
ENTRYPOINT [ "sh", "-c", "java $JAVA_OPTS -jar *.jar" ]
```

> If you specifically want to keep the `JarLauncher`-based entrypoint, `tools` offers an `extract --launcher` variant that reproduces the exploded loader layout. This project follows the official `java -jar` recommendation instead.

### `PATCH` no longer allows overwriting `id`, `updatedBy`, and `updatedAt`

Previously, `AbstractEntityService.patchPreProcessing` only stripped `createdBy` and `createdAt` from a `PATCH` request body before applying the remaining fields via reflection. `id`, `updatedBy`, and `updatedAt` were not protected, so any client could overwrite them — corrupting relationships (`id`), hiding who made a change (`updatedBy`), or back-/future-dating a change (`updatedAt`).

All five fields (`id`, `createdBy`, `createdAt`, `updatedBy`, `updatedAt`) are now stripped unconditionally, regardless of what a `PATCH` request sends for them.

**Action required:** If any client relied on setting these fields via `PATCH`, switch to `PUT`/`POST` (which go through DTO conversion instead of raw reflection) or a dedicated endpoint.

If you subclass `AbstractEntityService` and need to protect additional fields (e.g. `password`, `loginDisabled`), override the new `getPatchProtectedFieldNames()` method and extend the base set:

```java
@Override
protected Set<String> getPatchProtectedFieldNames() {
  var protectedFields = new HashSet<>(super.getPatchProtectedFieldNames());
  protectedFields.add("password");
  return protectedFields;
}
```

The set returned by `getPatchProtectedFieldNames()` is **unmodifiable** — copy it before extending, as above, rather than mutating it in place.

To avoid rebuilding the set on every request, compose it once from the now-`protected` `AbstractEntityService.PATCH_PROTECTED_FIELDS` constant instead. This is what `AbstractUserService` itself does:

```java
private static final Set<String> MY_PATCH_PROTECTED_FIELDS =
    Stream.concat(PATCH_PROTECTED_FIELDS.stream(), Stream.of(MyEntity_.SOME_FIELD))
        .collect(Collectors.toUnmodifiableSet());

@Override
protected Set<String> getPatchProtectedFieldNames() {
  return MY_PATCH_PROTECTED_FIELDS;
}
```

The same override point also lets you shrink or replace the protected set instead of extending it — since it's a plain method override, returning your own `Set<String>` without delegating to `super.getPatchProtectedFieldNames()` removes the base protections for `id`/`createdBy`/`createdAt`/`updatedBy`/`updatedAt` as well. This is not recommended (it re-opens the issue this change fixes), but nothing prevents it if a downstream project has a specific reason to allow one of these fields through `PATCH`.

#### `AbstractUserController.PROTECTED_USER_FIELDS` has been removed

`source` and `passwordResetToken` were previously stripped from user `PATCH` bodies by a separate mechanism in `AbstractUserController`: a `protected static final Set<String> PROTECTED_USER_FIELDS` constant, applied by filtering the request map inside the `PATCH /v1/users/{id}` handler. That constant and the filtering are gone; both fields are now part of `AbstractUserService.getPatchProtectedFieldNames()`, so there is a single mechanism for all protected fields.

**Action required:** If you referenced `AbstractUserController.PROTECTED_USER_FIELDS` — most likely to extend it in a `UserController` subclass — move those field names into an override of `AbstractUserService.getPatchProtectedFieldNames()` using one of the patterns above. Behaviour of `PATCH /v1/users/{id}` is unchanged.

Note that the protection is now applied one layer deeper, so it covers *every* caller of `userService.patch(...)` rather than only that one endpoint. The one behavioural consequence in the library itself: `DefaultUserInitializer` forwards all configured `essencium.init.users[*]` properties to `patch` when updating an existing user, so an `essencium.init.users[].source` entry no longer takes effect on update (it is silently dropped, as for any other protected field). Setting `source` when a user is *created* is unaffected, because creation goes through DTO conversion rather than `patch`.

## Version `3.4.0`

### JWT Token Verification Changes

The `verifyToken(String token)` method in `JwtTokenService` now returns `Jws<Claims>` instead of `Claims`. This change provides access to the full JWT structure, including headers and signature information, which can be useful for advanced token handling scenarios.

#### What changed?

##### Before migration:

```java
Claims claims = jwtTokenService.verifyToken(token);
```

##### After migration:

```java
Jws<Claims> jws = jwtTokenService.verifyToken(token);
Claims claims = jws.getPayload(); // Same approach, now consistently typed
```

### Authentication Extraction Changes

The `getAuthentication` method in `JwtTokenAuthenticationFilter` was changed. It still returns an `Authentication` object, but the method signature and internal handling may require adjustments to accommodate the new token verification approach. If an API token is used for authentication, additional steps verify the client IP address against a whitelist and/or verify a pre-shared secret from the HTTP request header (see CHANGELOG.md).

#### What changed?

- Before migration: `public Authentication getAuthentication(String token)`
- After migration: `public Authentication getAuthentication(String token, HttpServletRequest request)`

### Access-control change: `terminate` endpoint honours ownership specs

`POST /v1/users/{id}/terminate` now runs `testAccess(spec)` before fetching the target user. Downstream projects that rely on ownership-based access control
(e.g. `@RestrictAccessToOwnedEntities`) will see `terminate` start respecting those restrictions; projects relying on `@Secured` only (`USER_UPDATE`) are unaffected because `testAccess` returns the service unchanged when no ownership filter applies. No database schema change. No API shape change. Clients that were previously allowed to terminate another user's session will now receive a
`ResourceNotFoundException` — the same response `delete` / `update` would have returned under the same conditions before this change.

### Removing `RIGHT_UPDATE`

If you don't use the DefaultRightInitializer to initialize your rights, you have to remove the `RIGHT_UPDATE` right from your application manually (migration, ...). If you use the DefaultRightInitializer, you can ignore this change, since the right will be removed automatically during initialization.

### Sentry Feedback

Comparison of the old and new JSON data structures for the `POST /sentry/feedback` endpoint:

<table>
  <thead>
    <tr>
      <th>Legacy Format (deprecated)</th>
      <th>Sentry Format</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td><code>de.frachtwerk.essencium.backend.model.SentryFeedback</code></td>
      <td><code>io.sentry.protocol.Feedback</code></td>
    </tr>
    <tr>
      <td>
        <pre><code class="language-json">{
  "eventId": "string",
  "name": "string",
  "email": "string",
  "comments": "string"
}</code></pre>
      </td>
      <td>
        <pre><code class="language-json">{
  "message": "string",
  "contactEmail": "string",
  "name": "string",
  "associatedEventId": "string",
  "replayId": "string",
  "url": "string",
  "unknown": {
    "additionalProp1": "string",
    "additionalProp2": "string",
    "additionalProp3": "string"
  }
}</code></pre>
      </td>
    </tr>
  </tbody>
</table>

## Version `3.3.0`

### UserUtil

If you have implemented some kind of UserUtil in your Applications, check if it may be replaced by / extend UserUtil provided by Essencium.

### Schema-Migrations

This Release introduces API-Token which requires new tables. The following SQL script creates the necessary tables (it may need to be adapted to your own application):

```sql
create table "FW_API_TOKEN"
(
    id          uuid         not null
        constraint fw_api_token_pkey
            primary key,
    created_at  timestamp,
    created_by  varchar(255),
    updated_at  timestamp,
    updated_by  varchar(255),
    description varchar(255),
    linked_user varchar(255) not null,
    status      varchar(48)  not null,
    valid_until date,
    constraint fw_api_token_linked_user_description_uindex
        unique (linked_user, description)
);

create table public."FW_API_TOKEN_RIGHTS"
(
    api_token_id     uuid         not null
        constraint fw_api_token_rights_fw_api_token_id_fk
            references public."FW_API_TOKEN",
    rights_authority varchar(255) not null
        constraint fw_api_token_rights_fw_right_authority_fk
            references public."FW_RIGHT",
    constraint fw_api_token_rights_pkey
        primary key (api_token_id, rights_authority)
);
```

## Version `3.2.0`

⚠️ **Breaking Change** ⚠️

### Complete CORS Configuration Overhaul

Version 3.2.0 replaces the old simple CORS configuration (`app.cors.allow: true/false`) with a comprehensive, fine-grained CORS configuration system that provides better security and flexibility.

#### What changed?

The old `CorsConfig` class that was conditionally activated with `app.cors.allow: true` has been completely replaced.

**Old configuration (removed):**

```yaml
app:
  cors:
    allow: true  # Simple on/off switch
```

**New configuration (required):**

```yaml
app:
  cors:
    allowed-origins:
      - http://localhost:3000
      - http://localhost:5173
      - http://localhost:8098
    allowed-origin-patterns: [ ]
    allow-credentials: true
    allowed-methods: [ GET, POST, PUT, PATCH, DELETE, OPTIONS, HEAD ]
    allowed-headers: [ "*" ]
    exposed-headers: [ Authorization ]
    max-age: 3600
```

#### Migration Required

**All applications must update their CORS configuration!** The `app.cors.allow` property no longer exists.

#### Migration Steps

**1. Remove the old property:**

Delete or comment out the old configuration:

```yaml
# app:
#   cors:
#     allow: true
```

**2. Choose your migration path based on your environment:**

##### Option A: Development Environment - Allow All Origins

If you previously used `app.cors.allow: true` in development and want to allow all origins:

```yaml
app:
  cors:
    allowed-origin-patterns:
      - "*"
    allow-credentials: true
```

Or via environment variable:

```bash
export APP_CORS_ALLOWED_ORIGIN_PATTERNS=*
export APP_CORS_ALLOW_CREDENTIALS=true
```

⚠️ **Security Warning**: Only use `"*"` in development! Never in production!

##### Option B: Production Environment - Specific Origins

For production, always specify exact origins:

```yaml
app:
  cors:
    allowed-origins:
      - https://app.example.com
      - https://admin.example.com
    allow-credentials: true
```

Or via environment variable:

```bash
export APP_CORS_ALLOWED_ORIGINS=https://app.example.com,https://admin.example.com
export APP_CORS_ALLOW_CREDENTIALS=true
```

##### Option C: Multi-Tenant - Wildcard Subdomains

For multi-tenant applications with multiple subdomains:

```yaml
app:
  cors:
    allowed-origin-patterns:
      - https://*.example.com
      - https://*.staging.example.com
    allow-credentials: true
```

Or via environment variable:

```bash
export APP_CORS_ALLOWED_ORIGIN_PATTERNS=https://*.example.com,https://*.staging.example.com
```

#### Default Configuration

If you don't specify any CORS configuration, the following defaults are active:

```yaml
app:
  cors:
    allowed-origins:
      - http://localhost:3000      # Typical React/Next.js dev server
      - http://localhost:5173      # Vite dev server
      - http://localhost:8098      # Backend itself
    allow-credentials: true
    allowed-methods: [ GET, POST, PUT, PATCH, DELETE, OPTIONS, HEAD ]
    allowed-headers: [ "*" ]
    exposed-headers: [ Authorization ]
    max-age: 3600
```

These defaults work for local development with common frontend frameworks.

#### Important Notes

1. **`allowed-origin-patterns` takes precedence**: If both `allowed-origins` and `allowed-origin-patterns` are set, only `allowed-origin-patterns` is used.

2. **Credentials and wildcards**: The new `allowed-origin-patterns` property supports wildcards (`*`) even when `allow-credentials: true`. The old `allowed-origins` does not support wildcards with credentials.

3. **Security best practices**:

- ✅ Use specific origins in production: `allowed-origins: [https://app.example.com]`
- ✅ Use subdomain patterns for multi-tenant: `allowed-origin-patterns: [https://*.example.com]`
- ❌ Never use `allowed-origin-patterns: ["*"]` in production!

4. **Authorization header**: The `Authorization` header is exposed by default, which is required for JWT authentication.

5. **Testing**: Always test your CORS configuration after migration to ensure your frontend can still communicate with the backend.

#### Troubleshooting

**Problem**: Frontend can't connect to backend after upgrade

**Solution**: Check if you've configured CORS for your frontend's origin. If using defaults, make sure your frontend runs on `localhost:3000`, `localhost:5173`, or `localhost:8098`, or add your specific port/domain to the configuration.

**Problem**: "CORS policy: Credentials flag is 'true', but the 'Access-Control-Allow-Credentials' header is ''"

**Solution**: Set `app.cors.allow-credentials: true` in your configuration.

**Problem**: Frontend doesn't receive JWT token in Authorization header

**Solution**: This is already configured by default. `Authorization` is in the `exposed-headers` list.

## Version `3.1.0`

### Remapping configuration properties

If you used any configuration Property starting with `essencium-backend.overrides.*` in your Application, rename it to `essencium.overrides.*`. In this configuration section the following parameters can be configured:

```yaml
  essencium:
    overrides:
      auth-controller: false
      contact-controller: false
      reset-credentials-controller: false
      right-controller: false
      sentry-proxy-controller: false
      translation-controller: false
```

If you want to override one of the controllers mentioned, you must set the corresponding configuration variable to `true` to avoid conflicts between the Essencium implementation and your implementation.

### Renaming `InitProperties` to `EssenciumInitProperties`

If you have used or extended the `InitProperties` class in your application, please ensure that from now on it is `EssenciumInitProperties`.

### `phone` and `mobile` in AbstractBaseUser

The fields `phone` and `mobile` have been removed from AbstractBaseUser. If these are used in the specific application, they must be added to your own user class. If they were not used, they can be removed with the following queries (executed as part of a migration script or directly) (the table name may need to be adjusted):

```sql
alter table if exists "FW_USER"
    drop column if exists mobile;

alter table if exists "FW_USER"
    drop column if exists phone;
```

### `BaseUserDto`

Wherever `UserDto` (from the package `de.frachtwerk.essencium.backend.model.dto`) was previously used (generic typing in controllers or services, custom extension of the class), `BaseUserDto` (same package) must now be used.

**Example UserDto:**

*Before migration:*

```java

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@SuperBuilder
@NoArgsConstructor
public class AppUserDto extends UserDto<Long> {
    @Nullable
    private String someProperty;
}

```

*After migration:*

```java

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@SuperBuilder
@NoArgsConstructor
public class UserDto extends BaseUserDto<Long> {
    @Nullable
    private Long partnerId;
}

```

**Example UserController:**

*Before migration:*

```java
public class UserController
        extends AbstractUserController<
        User, EssenciumUserDetails<Long>, UserRepresentation, AppUserDto, UserSpecification, Long> {
    // ...
}

```

*After migration:*

```java
public class UserController
        extends AbstractUserController<
        User, EssenciumUserDetails<Long>, UserRepresentation, UserDto, UserSpecification, Long> {
    // ...
}

```

## Version `3.0.0`

### EssenciumUserDetail and Token Changes

* `EssenciumUserDetails` is now the default authentication entity.
* Token handling has changed: the `getPrincipal()` method of the token now returns an object of type `AUTHUSER` (e.g., `EssenciumUserDetails<ID>`) instead of the `User` entity.
* The `JwtAuthenticationToken` class has been updated to return the `AUTHUSER` object.

---

### Migration: Extending UserController and UserService with EssenciumUserDetail<ID>

* `UserController` and `UserService` must now use `EssenciumUserDetails<ID>` as the authentication user type.
* Update all generic parameters and method signatures to include `EssenciumUserDetails<ID>`.

**Example:**

*Before migration:*

```java
public class UserController extends AbstractUserController<User, UserRepresentation, AppUserDto, BaseUserSpec<User, Long>, Long> {
    // ...
}
```

*After migration:*

```java
public class UserController extends AbstractUserController<
        User,
        EssenciumUserDetails<Long>,
        UserRepresentation,
        AppUserDto,
        BaseUserSpec<User, Long>,
        Long> {
    // ...
}
```

**Note:**
Update your `UserService` and all related service methods to use `EssenciumUserDetails<Long>` as the authentication user type. Review all usages and update type parameters and method signatures accordingly.

**Example:**

*Before migration:*

```java
User user = (User) authentication.getPrincipal();
```

*After migration:*

```java
EssenciumUserDetail<ID> authUser = (EssenciumUserDetail<ID>) authentication.getPrincipal();
```

---

### EssenciumUserDetail Attributes

The `EssenciumUserDetail` class includes the following attributes, which replace the direct access to the `User` entity:

* `id`
* `username`
* `firstName`
* `lastName`
* `locale`
* `roles`
* `rights`
* `additionalClaims`

If you previously accessed the `User` entity directly, you must now use the fields and methods of `EssenciumUserDetail`.

---

### Custom Claims

* Custom claims are stored in the `additionalClaims` field of `EssenciumUserDetail`.
* Claims must be passed as key-value pairs in the JWT and must **not use** the reserved keys:
  `uid`, `roles`, `rights`, `firstName`, `lastName`, `locale`.
* Access custom claims via `getAdditionalClaims()` or `getAdditionalClaimByKey(String key)`.

**Example:**

```java
Object projectId = authUser.getAdditionalClaimByKey("projectId");
Map<String, Object> allClaims = authUser.getAdditionalClaims();
```

---

### Overriding getAdditionalClaims() in the User Entity

To include custom claims in the JWT, override the `getAdditionalClaims()` method in your `User` entity. These claims will be available in `EssenciumUserDetail`.

**Example:**

```java

@Override
public Map<String, Object> getAdditionalClaims() {
    Map<String, Object> additionalClaims = new HashMap<>();
    additionalClaims.put("organizationId", 42L); // organization != null ? organization.getId() : null
    additionalClaims.put("tenantName", "acme-corp"); // organization != null ? organization.getTenantName() : null
    return additionalClaims;
}
```

> ⚠️ **Note:** Ensure all custom claim keys are unique and do **not** overwrite standard claim fields.

---

### Database Migration (Flyway)

* The column `nonce` has been removed from the `FW_USER` table.
* Migration script example:

  ```sql
  -- Migration Script to remove nonce from FW_USER table
  ALTER TABLE "FW_USER"
  DROP COLUMN IF EXISTS "nonce";
  ```
* Make sure to apply this migration using Flyway to keep your database schema up to date.
* After migration, the `nonce` field is no longer available in the user table or entity.

## Version `2.12.0`

- The environment variable `app.default-logout-redirect-url` or `APP_DEFAULT_LOGOUT_REDIRECT_URL` must be set. Otherwise, the application will not start.
- The environment variable `app.allowed-logout-redirect-urls` or `APP_ALLOWED_LOGOUT_REDIRECT_URLS` must be defined as a list of stings. Otherwise, the application will not start. `default-logout-redirect-url` must exist in this list (either as a RegEx match or as an exact match)

Example:

```yaml
app:
  default-logout-redirect-url: "http://localhost:3000/login"
  allowed-logout-redirect-urls:
    - "http://localhost:3000/*" # RegEx-match to default url
    - "https://example.com/logout/success" # for exact match
    - "https://*.example.com/*" # matching via RegEx, e.g. `https://prod.example.com/logout`, `https://staging.example.com/logout` or `https://testing.example.com/`, but not `https://testing.example.com`
```

## Version `2.11.0`

- If you haven't already, update your Java version to 21 (pom, ci/cd, docker).

- `UserRoleMapping` moved to package `de.frachtwerk.essencium.backend.configuration.properties.embedded`.
- `RoleProperties` moved to package `de.frachtwerk.essencium.backend.configuration.properties.embedded`.
- `UserProperties` moved to package `de.frachtwerk.essencium.backend.configuration.properties.embedded`.

- `AppConfigJpaProperties` has been renamed to `EssenciumJpaProperties`.
- `MailConfigProperties` has been renamed to `MailProperties`.
- `SentryConfigProperties` has been renamed to `SentryProperties`.
- `JwtConfigProperties` has been renamed to `AppJwtProperties`.
- `SecurityConfigProperties` has been renamed to `AppSecurityProperties`

- `LdapConfigProperties` has been renamed to `AppLdapProperties` and moved to package `de.frachtwerk.essencium.backend.configuration.properties.auth`.
- `OAuth2ConfigProperties` has been renamed to `AppOAuth2Properties` and moved to package `de.frachtwerk.essencium.backend.configuration.properties.auth`.

- The abstract class `FeatureToggleProperties` has been removed.
- `ProxyAuthCodeTokenClient` and the associated functionality have been removed. As a result, the environment variables `app.proxy.host`, `app.proxy.port`, and `app.auth.oauth.proxy-enabled` have been removed, too.

## Version `2.10.0`

- If you have used Wiremock functions and relied on Essencium as the library source, please be aware that implementations may no longer work. To use Wiremock again, you can either integrate `wiremock-standalone` directly into your application, or refer to the documentation at https://wiremock.org/docs/spring-boot/.
- Applications whose implementation uses one of the following libraries must henceforth integrate it themselves:
    - `commons-logging:commons-logging`
    - `jakarta.xml.bind:jakarta.xml.bind-api`
    - `org.glassfish.jaxb:jaxb-runtime`
- If your application uses the `CheckedMailException` previously provided by Essencium, you will need to remove it. CheckedMailException previously combined and masked the three exceptions `MailException`, `TemplateException` and `IOException`. The different nature and causes of these exceptions were no longer identifiable in applications, logs or monitoring systems, making it more difficult to debug the application.

## Version `2.9.0`

### Changed Method Signature

The signature of the method `AbstractEntityService.convertDtoToEntity` has been extended to include an `Optional<OUT> currentEntityOpt`, which contains the already persistent entity in the case of an update request. This can be used to carry out any necessary transfers of values from the database or validations.

```java
public abstract class AbstractEntityService<
        OUT extends AbstractBaseModel<ID>, ID extends Serializable, IN>
        extends AbstractCrudService<OUT, ID, IN> {
    /*...*/
    // Before migration;
    protected abstract <E extends IN> OUT convertDtoToEntity(@NotNull final E entity);

    // after migration:
    protected abstract <E extends IN> OUT convertDtoToEntity(@NotNull final E dto, Optional<OUT> currentEntityOpt);
    /*...*/
}
```

You have to adjust the implementation of the method in your service class accordingly.

### AbstractUserController now extends AbstractAccessAwareController

- The `findById` method in `AbstractUserController` does not take `ID id` parameter anymore. Any calls to the
  `AbstractUserController.findById` should be adjusted to omit the paramter.

- The `updateObject` method in the `AbstractUserController` class has been renamed to `update`. Every call to the
  `updateObject(ID, USERDTO, SPEC)` method of the `AbstractUserController` should be replaced with
  `update(ID, USERDTO, SPEC)`.

Example:

```java
userController.updateObject(id, userDTO, spec);
```

to

```java
userController.update(id, userDTO, spec);
```

## Version `2.7.0`

- All implementations of the `AbstractUserController` should be checked to see whether one of the methods `findById`,
  `updateObject`, `update`, `delete` or, `terminate` have been overwritten. If this is the case, the method signature must be adapted to the use of specifications.

Example:

```java
/* old implementation */
@Override
@GetMapping("/{id}")
@Secured(BasicApplicationRight.Authority.USER_READ)
@Operation(summary = "Retrieve a user by her id")
public UserRepresentation findById(@PathVariable("id") @NotNull Long id) {
    // do something
    super.findById(id);
}

/* new implementation */
@Override
@GetMapping("/{id}")
@Secured(BasicApplicationRight.Authority.USER_READ)
@Operation(summary = "Retrieve a user by her id")
public UserRepresentation findById(@PathVariable("id") @NotNull Long id,
                                   @Parameter(hidden = true) @Spec(path = "id", pathVars = "id", spec = Equal.class) UserSpec spec) {
    // do something
    super.findById(id, spec);
}
```

## Version `2.6.0`

### UserService

The used super-constructor in the implementation of the `AbstractUserService` in your application has a new added parameter `AdminRightRoleCache adminRightRoleCache`. You have to change it from

```java
protected UserService(
        @NotNull UserRepository userRepository,
        @NotNull PasswordEncoder passwordEncoder,
        @NotNull UserMailService userMailService,
        @NotNull RoleService roleService,
        @NotNull JwtTokenService jwtTokenService) {
    super(userRepository, passwordEncoder, userMailService, roleService, jwtTokenService);
}
```

to

```java
    protected UserService(
        @NotNull UserRepository userRepository,
        @NotNull PasswordEncoder passwordEncoder,
        @NotNull UserMailService userMailService,
        @NotNull RoleService roleService,
        @NotNull AdminRightRoleCache adminRightRoleCache,
        @NotNull JwtTokenService jwtTokenService) {
    super(
            userRepository,
            passwordEncoder,
            userMailService,
            roleService,
            adminRightRoleCache,
            jwtTokenService);
}
```

### RoleInitializer

If you have your own implementation of `DefaultRoleInitializer` in your application you need to change the super-constructor call from

```java
public RoleInitializer(
        InitProperties initProperties,
        RoleRepository roleRepository,
        RoleService roleService,
        RightService rightService) {
    super(initProperties, roleRepository, roleService, rightService);
}
```

to

```java
public RoleInitializer(
        InitProperties initProperties,
        RoleRepository roleRepository,
        RoleService roleService,
        RightService rightService,
        AdminRightRoleCache adminRightRoleCache) {
    super(initProperties, roleRepository, roleService, rightService, adminRightRoleCache);
}
```

### LDAP-Authentication

A new environment variable`APP_AUTH_LDAP_GROUP_SEARCH_SUBTREE` respectively `app.auth.ldap.group-search-subtree` has been introduced. If you want to enable the group subtree search, you have to set this variable to `true`. You may alter your `application.yaml` (or `application-ldap.yaml`) as follows:

```yaml
app:
  auth:
    ldap:
      enabled: true
      allow-signup: true
      update-role: true
      url: ldap://ldap.localhost:389/dc=user,dc=example,dc=de
      user-search-base: ou=users
      user-search-filter: (mail={0})
      group-search-base: ou=groups
      group-search-filter: (member={0})
      group-search-subtree: false # new, default value `false`
      manager-dn: uid=example,ou=services,ou=users,dc=user,dc=example,dc=de
      manager-password: changeme
      user-firstname-attr: givenName
      user-lastname-attr: sn
      # a mapping from the above ldap attribute's value to an essencium user role
      # if multiple mapping match, the first match takes precedence
      roles:
        - src: 'cn=admins,ou=groups,dc=user,dc=frachtwerk,dc=de'
          dst: 'ADMIN'
```

## Version `2.5.13`

- If your Application has its own `RightInitializer` extending `DefaultRightInitializer` you have to change the constructor from

```java
public MyRightInitializer(RightService rightService, RoleService roleService) {
    super(rightService, roleRepository);
}
``` 

to

```java
public RightInitializer(RightService rightService, RoleRepository roleRepository) {
    super(rightService, roleRepository);
}
```

## Version `2.5.4`

If `@Validated` is used, parameter annotations such as `@Email` or `@NotNull` are evaluated and violations result in a
`HandlerMethodValidationException`. Since Spring Boot 3.2.2, only the error message `"Validation failure"` is output by default. Essencium therefore implements its own handler that outputs the embedded violations as an error message. Assuming that the parameter `eMail` is incorrect and the mandatory parameter `lastName` is not transmitted at all, the resulting error message is as follows:

```json
{
  "status": 400,
  "error": "400 BAD_REQUEST \"Validation failure\"",
  "message": [
    "email must be a correctly formatted email address",
    "lastName must not be empty"
  ],
  "timestamp": "2024-01-24T09:47:14.443917986",
  "path": "/v1/users"
}
```

The messages are always composed according to the scheme "<parameter name> <message>".

## Version `2.5.1`

### Access Management

The annotation `@RestrictAccessToOwnedEntities` can be used to restrict access to entities. This makes it possible to restrict access to entities based on the ownership of the entity. You may use it in combination with the
`@OwnershipSpec` annotation to specify the ownership of the entity. It can be used on controller class level, controller method level or on the entity class level. If used on the entity class level, the controller has to be annotated with
`@ExposesEntity` to tell the application which Class has to be scanned for OwnershipSpecs. In previous versions, the annotation `@ExposesResourceFor` was used for this purpose. Since this annotation was derived from Spring HATEOAS, it is no longer possible to use it for this purpose. Use **`@ExposesEntity`** in your Application instead.

## Version `2.5.0`

### Database connectors

From this version onwards, database dependencies must be defined and integrated at application level. Developers must therefore define one (or more) of the following dependencies in the `pom.xml`:

```xml

<dependencies>
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <version>${postgresql.version}</version>
    </dependency>

    <dependency>
        <groupId>com.h2database</groupId>
        <artifactId>h2</artifactId>
        <version>${h2.version}</version>
    </dependency>

    <dependency>
        <groupId>org.mariadb.jdbc</groupId>
        <artifactId>mariadb-java-client</artifactId>
        <version>${mariadb.version}</version>
    </dependency>

    <dependency>
        <groupId>com.microsoft.sqlserver</groupId>
        <artifactId>mssql-jdbc</artifactId>
        <version>${mssql.version}</version>
    </dependency>
</dependencies>
```

_List is not exhaustive._

### Users, Roles and Rights

Right: Defines a singular attribute that can be checked, for example, for access control in controllers (`@Secured()`). Role: Defines a set of rights that can be assigned to users. User: Defines a user with a set of roles. The rights of the user result from the sum of the rights of the assigned roles.

Roles and Users can now be created via environment variables:

```yaml
essencium:
  init:
    roles:
      - name: ADMIN
        description: Administrator
        rights: [ ]
        protected: true
      - name: USER
        description: User
        rights:
          - READ
        protected: true
        default-role: true
    users:
      - first-name: Admin
        last-name: User
        username: devnull@frachtwerk.de
        password: adminAdminAdmin
        roles:
          - ADMIN
          - USER
      - first-name: User
        last-name: User
        username: user@frachtwerk.de
        password: userUserUser
        roles:
          - USER
```

If no roles or users are defined, the default role `ADMIN` having all BasicApplicationRights assigned and no users are created.

**Please note that an existing database must be migrated according to the old schema (one role per user)!** For postgresql, the following migration script can be used:

```sql
ALTER TABLE IF EXISTS "FW_ROLE"
    ADD COLUMN IF NOT EXISTS "is_default_role" BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE IF EXISTS "FW_ROLE"
    ADD COLUMN IF NOT EXISTS "is_system_role" BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS "FW_USER_ROLES"
(
    "user_id"
        bigint
                         NOT
                             NULL,
    "roles_name"
        character
            varying(255) NOT NULL,
    CONSTRAINT "FW_USER_ROLES_pkey" PRIMARY KEY
        (
         user_id,
         roles_name
            ),
    CONSTRAINT "FK5x6ca7enc8g15hxhty2s9iikp" FOREIGN KEY
        (
         roles_name
            )
        REFERENCES "FW_ROLE"
            (
             name
                ) MATCH SIMPLE
        ON UPDATE NO ACTION
        ON DELETE NO ACTION,
    CONSTRAINT "FKh0k8otxier8qii1l14gvc87wi" FOREIGN KEY
        (
         user_id
            )
        REFERENCES "FW_USER"
            (
             id
                ) MATCH SIMPLE
        ON UPDATE NO ACTION
        ON DELETE NO ACTION
);

INSERT INTO "FW_USER_ROLES" ("user_id", "roles_name")
SELECT "id", "role_name"
FROM "FW_USER";

ALTER TABLE "FW_USER"
    DROP COLUMN "role_name";
```

This SQL script requires that the database schema corresponds at least to the schema of Essencium version 2.3.0 (Flyway Migration 2.3.2). For the migration of previous Essencium versions, see [essencium-backend-development/src/main/resources/migrations](essencium-backend-development/src/main/resources/migrations).

### Environment

With regard to the environment variables, the previous root element 'essencium-backend' has been renamed to 'essencium'. For example, `essencium-backend.jpa.table-prefix: "FW_"` will now be `essencium.jpa.table-prefix: "FW_"`. As a result, the following previous variables are completely omitted:

- `essencium-backend.overrides.*`
- `essencium-backend.initial-admin.*`

## Migrate to `2.4.8`

Reverting the changes made in `2.4.7` to the environment variable `APP_URL` and the corresponding property `app.url` a new environment variable called `APP_DOMAIN` is introduced. This variable is by default used to build the `app.url`
property.

| environment variable | property   | default value                                        | description                                                                                                                      |
|----------------------|------------|------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|
| APP_DOMAIN           | app.domain | `localhost`                                          | The domain of the application without any protocol or port. APP_DOMAIN is used to set the domain of the cookies (refresh token). |
| APP_URL              | app.url    | `http://${app.domain}:8098`, `http://localhost:8098` | The URL of the application. APP_URL is used for branding and redirects                                                           |

## Migrate to `2.4.7`

- If you have extendend `AbstractUserService`, you fave to update your Constructor adding `JwtTokenService`.

```java

@Service
public class UserService extends AbstractUserService<User, Long, UserInput> {

    protected UserService(
            @NotNull UserRepository userRepository,
            @NotNull PasswordEncoder passwordEncoder,
            @NotNull UserMailService userMailService,
            @NotNull RoleService roleService,
            @NotNull JwtTokenService jwtTokenService) {
        super(userRepository, passwordEncoder, userMailService, roleService, jwtTokenService);
    }
// ...
}
```

- If you have added the Annotation `@EnableAsync` somehow, you have to remove it. In Essencium Asyncroneous execution is enabled by default.
- If you use Flyway in your application, please note that in addition to the core library, the specific implementation for your DBMS must also be inserted in the `pom.xml`. Example for PostgreSQL databases:

```xml
        <!-- Flyway Database Migration Dependencies -->
<!-- https://mvnrepository.com/artifact/org.flywaydb/flyway-core -->
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
    <version>10.1.0</version>
</dependency>
<dependency>
<groupId>org.flywaydb</groupId>
<artifactId>flyway-database-postgresql</artifactId>
<version>10.1.0</version>
</dependency>
```

- You'll have to add following properties in your `application.yml` (Please note that this can also apply to unit and integration tests):

```yaml
mail:
  # ... previous values for host, port, username, password, default-sender, smtp, branding, new-user-mail, reset-token-mail, contact-mail
  new-login-mail:
    subject-key: mail.new-login.subject
    template: NewLoginMessage.ftl
```

- JWT-Processing has been restructured. Please add the following parameters in your `application.yaml`:

```yaml
app:
  auth:
    jwt:
      access-token-expiration: 86400 # 24 hours
      refresh-token-expiration: 2592000 # 30 days
      issuer: Frachtwerk GmbH
      cleanup-interval: 3600 # 1 hour
```

- The parameter `app.url` has to be given without any pre- or suffix. (e.g. `app.url: localhost`)

- In Dockerfiles, the previous ENTRYPOINT must be changed from:

```Dockerfile
ENTRYPOINT [ "sh", "-c", "java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom org.springframework.boot.loader.JarLauncher" ]
```

to:

```Dockerfile
ENTRYPOINT [ "sh", "-c", "java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom org.springframework.boot.loader.launch.JarLauncher" ]
```

See https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.2-Release-Notes for details.

## Migrate to `2.4.1`

- If you are using `essencium-backend` (not one of the model implementations) you have to update your UserService and UserRepresentationAssembler implementations. `UserDto` as input brings a new boolean-field named `loginDisabled` which has to be handled in the implementations. Same goes for the `UserRepresentation` which should have a new boolean-field named `loginDisabled` as well.

## Migrate to `2.4.0`

- Replace all `spring-starter-*` dependencies with the corresponding `essencium-backend-*` dependencies.
- Replace all `de.frachtwerk.starter.backend.*` imports with the corresponding `de.frachtwerk.essencium.backend.*`
  imports.

## Migrate to `2.3.0`

- Either choose one of the implementation libraries or build directly on `essencium-backend`.
- When you build on `essencium-backend`, you need to implement the `User` entity, as well as all associated services (`UserService`, `UserRepository`, `UserRepresentation`, `UserRepresentationAssembler` and `UserController`)
  in your application. For a more comfortable development result it is recommended to implement the classes `AbstractModel`, `ModelSpec`, `AssemblingService` and `DefaultAssemblingEntityService` as well and build on them afterwards. Example implementations can be found below.
- Adjust the import paths for `User`, `Role` and `Right` according to the new implementations.
- Fix all other code issues that arise from the new implementation. ;-)
- Due to the changed role rights model, existing databases have to be migrated. An example migration script (which also works on empty databases and can be used with e.g. Flyway) can be found below.

**All examples are based on the SequenceID model. For the other variants it is recommended to use the corresponding implementation libraries as a template.**

### User implementation

```java

@Entity
public class User extends AbstractBaseUser<Long> {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hibernate_sequence")
    @SequenceGenerator(
            name = "hibernate_sequence",
            sequenceName = "hibernate_sequence",
            allocationSize = 1)
    private Long id;
}
```

### UserRepository implementation

```java

@Repository
public interface UserRepository extends BaseUserRepository<User, Long> {
}
```

### UserService implementation

```java

@Service
public class UserService extends AbstractUserService<User, Long, UserDto<Long>> {

    protected UserService(
            @NotNull UserRepository userRepository,
            @NotNull PasswordEncoder passwordEncoder,
            @NotNull UserMailService userMailService,
            @NotNull RoleService roleService) {
        super(userRepository, passwordEncoder, userMailService, roleService);
    }

    @Override
    protected @NotNull <E extends UserDto<Long>> User convertDtoToEntity(@NotNull E entity) {
        Role role = roleService.getById(entity.getRole());
        return User.builder()
                .email(entity.getEmail())
                .enabled(entity.isEnabled())
                .role(role)
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .locale(entity.getLocale())
                .mobile(entity.getMobile())
                .phone(entity.getPhone())
                .source(entity.getSource())
                .id(entity.getId())
                .build();
    }

    @Override
    public UserDto<Long> getNewUser() {
        return new UserDto<>();
    }
}
```

### UserController implementation

```java

@RestController
@RequestMapping("/v1/users")
public class UserController
        extends AbstractUserController<
        User, UserRepresentation, AppUserDto, BaseUserSpec<User, Long>, Long> {

    protected UserController(UserService userService, UserAssembler assembler) {
        super(userService, assembler);
    }
}
```

### UserRepresentation implementation

```java
public class UserRepresentation {
    private Long id;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String firstName;
    private String lastName;
    private String phone;
    private String mobile;
    private String email;
    private Locale locale;
    private Role role;
}
```

### UserRepresentationAssembler implementation

```java

@Primary
@Component
public class UserAssembler extends AbstractRepresentationAssembler<User, UserRepresentation> {
    @Override
    public @NonNull UserRepresentation toModel(@NonNull User entity) {
        return UserRepresentation.builder()
                .id(entity.getId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .phone(entity.getPhone())
                .mobile(entity.getMobile())
                .email(entity.getEmail())
                .locale(entity.getLocale())
                .role(entity.getRole())
                .build();
    }
}
```

### AbstractModel implementation

```java
public abstract class AbstractModel extends SequenceIdModel {
}
```

### ModelSpec implementation

```java
public interface ModelSpec<T extends SequenceIdModel> extends BaseModelSpec<T, Long> {
}
```

### AssemblingService implementation

```java
public interface AssemblingService<M extends AbstractBaseModel, R> {

    AbstractRepresentationAssembler<M, R> getAssembler();

    default R toOutput(M entity) {
        return getAssembler().toModel(entity);
    }

    default Page<R> toOutput(Page<M> page) {
        if (page == null) {
            return null;
        }
        return page.map(this::toOutput);
    }
}
```

### DefaultAssemblingEntityService implementation

```java
public abstract class DefaultAssemblingEntityService<M extends SequenceIdModel, IN, OUT>
        extends AbstractEntityService<M, Long, IN> implements AssemblingService<M, OUT> {

    @Getter
    private final AbstractRepresentationAssembler<M, OUT> assembler;

    protected DefaultAssemblingEntityService(
            final AbstractRepository<M> repository,
            final AbstractRepresentationAssembler<M, OUT> assembler) {
        super(repository);
        this.assembler = assembler;
    }
}
```

### Migration script

```sql
-- create potentially non-existing sequences
CREATE SEQUENCE IF NOT EXISTS hibernate_sequence
    INCREMENT 1
    START 1
    MINVALUE 1
    MAXVALUE 9223372036854775807
    CACHE 1;

-- create potentially non-existing tables
CREATE TABLE IF NOT EXISTS "FW_USER"
(
    id
                          bigint
                                                 NOT
                                                     NULL,
    created_at
                          timestamp(6) without time zone,
    created_by            character varying(255),
    updated_at            timestamp(6)
                              without time zone,
    updated_by            character varying(255),
    email                 character varying(150),
    enabled               boolean                NOT NULL,
    failed_login_attempts integer                NOT NULL DEFAULT 0,
    first_name            character varying(255),
    last_name             character varying(255),
    locale                character varying(255) NOT NULL,
    login_disabled        boolean                NOT NULL,
    mobile                character varying(255),
    nonce                 character varying(255),
    password              character varying(255),
    password_reset_token  character varying(255),
    phone                 character varying(255),
    source                character varying(255),
    role_id               bigint                 NOT NULL,
    CONSTRAINT "FW_USER_pkey" PRIMARY KEY
        (
         id
            ),
    CONSTRAINT uk_o5gwjnjfosht4tf5lq48rxfoj UNIQUE
        (
         email
            )
);
CREATE TABLE IF NOT EXISTS "FW_RIGHT"
(
    id
                bigint
                                       NOT
                                           NULL,
    created_at
                timestamp(6) without time zone,
    created_by  character varying(255),
    updated_at  timestamp(6)
                    without time zone,
    updated_by  character varying(255),
    description character varying(512),
    name        character varying(255) NOT NULL,
    CONSTRAINT "FW_RIGHT_pkey" PRIMARY KEY
        (
         id
            ),
    CONSTRAINT uk_jep1itavphekmnphj0vp38s9u UNIQUE
        (
         name
            )
);
CREATE TABLE IF NOT EXISTS "FW_ROLE"
(
    id
                 bigint
                                        NOT
                                            NULL,
    created_at
                 timestamp(6) without time zone,
    created_by   character varying(255),
    updated_at   timestamp(6)
                     without time zone,
    updated_by   character varying(255),
    description  character varying(255),
    is_protected boolean                NOT NULL,
    name         character varying(255) NOT NULL,
    CONSTRAINT "FW_ROLE_pkey" PRIMARY KEY
        (
         id
            )
);
CREATE TABLE IF NOT EXISTS "FW_ROLE_RIGHTS"
(
    role_id
        bigint
        NOT
            NULL,
    rights_id
        bigint
        NOT
            NULL,
    CONSTRAINT
        "FW_ROLE_RIGHTS_pkey"
        PRIMARY
            KEY
            (
             role_id,
             rights_id
                )
);

-- USER -> ROLE
ALTER TABLE IF EXISTS "FW_USER"
    ADD COLUMN "role_name" VARCHAR(255);

UPDATE "FW_USER"
SET role_name = role.name
FROM "FW_ROLE" role
WHERE role.id = "FW_USER".role_id;

ALTER TABLE IF EXISTS "FW_USER"
    DROP CONSTRAINT IF EXISTS "FKnpftnul0ve9guxtoqakx201de";

ALTER TABLE IF EXISTS "FW_USER"
    DROP
        COLUMN IF EXISTS role_id;

-- ROLE -> RIGHT
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    ADD COLUMN "role_name" VARCHAR(255);

UPDATE "FW_ROLE_RIGHTS"
SET role_name = role.name
FROM "FW_ROLE" role
WHERE role.id = "FW_ROLE_RIGHTS".role_id;

-- RIGHT --> ROLE
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    ADD COLUMN "rights_authority" VARCHAR(255);
ALTER TABLE IF EXISTS "FW_RIGHT"
    RENAME name TO authority;

UPDATE "FW_ROLE_RIGHTS"
SET rights_authority = appright.authority
FROM "FW_RIGHT" appright
WHERE appright.id = "FW_ROLE_RIGHTS".rights_id;

-- Remove old Constraints
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    DROP CONSTRAINT IF EXISTS "FK4akiafdy6sibodflxw662bf0x";
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    DROP CONSTRAINT IF EXISTS "FKc28mpb53220tvxffq0buv1sc6";

-- Remove old Primary Keys
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    DROP CONSTRAINT IF EXISTS "FW_ROLE_RIGHTS_pkey";

ALTER TABLE IF EXISTS "FW_ROLE"
    DROP
        COLUMN IF EXISTS id;
ALTER TABLE IF EXISTS "FW_RIGHT"
    DROP
        COLUMN IF EXISTS id;

-- Remove old Columns
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    DROP
        COLUMN "role_id";
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    DROP
        COLUMN "rights_id";

-- Add new Primary Keys
ALTER TABLE IF EXISTS "FW_ROLE"
    ADD CONSTRAINT "FW_ROLE_pkey" PRIMARY KEY ("name");
ALTER TABLE IF EXISTS "FW_RIGHT"
    ADD CONSTRAINT "FW_RIGHT_pkey" PRIMARY KEY ("authority");
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    ADD CONSTRAINT "FW_ROLE_RIGHT_pkey" PRIMARY KEY ("role_name", "rights_authority");

-- Add new Constraints
ALTER TABLE IF EXISTS "FW_USER"
    ADD CONSTRAINT "FK8xvm8eci4kcyn46nr2xd4axx9" FOREIGN KEY ("role_name") REFERENCES "FW_ROLE" ("name") MATCH SIMPLE
        ON
            UPDATE NO ACTION
        ON
            DELETE
            NO ACTION;
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    ADD CONSTRAINT "FKhqod6jll49rbgohaml3pi5ofi" FOREIGN KEY ("rights_authority")
        REFERENCES "FW_RIGHT" ("authority") MATCH SIMPLE
        ON
            UPDATE NO ACTION
        ON
            DELETE
            NO ACTION;
ALTER TABLE IF EXISTS "FW_ROLE_RIGHTS"
    ADD CONSTRAINT "FKillb2aaughbvyxj9j8sa9835g" FOREIGN KEY ("role_name")
        REFERENCES "FW_ROLE" ("name") MATCH SIMPLE
        ON
            UPDATE NO ACTION
        ON
            DELETE
            NO ACTION;

-- Delete obsolete Columns
ALTER TABLE IF EXISTS "FW_RIGHT"
    DROP
        COLUMN IF EXISTS created_at;
ALTER TABLE IF EXISTS "FW_RIGHT"
    DROP
        COLUMN IF EXISTS created_by;
ALTER TABLE IF EXISTS "FW_RIGHT"
    DROP
        COLUMN IF EXISTS updated_at;
ALTER TABLE IF EXISTS "FW_RIGHT"
    DROP
        COLUMN IF EXISTS updated_by;

ALTER TABLE IF EXISTS "FW_ROLE"
    DROP
        COLUMN IF EXISTS created_at;
ALTER TABLE IF EXISTS "FW_ROLE"
    DROP
        COLUMN IF EXISTS created_by;
ALTER TABLE IF EXISTS "FW_ROLE"
    DROP
        COLUMN IF EXISTS updated_at;
ALTER TABLE IF EXISTS "FW_ROLE"
    DROP
        COLUMN IF EXISTS updated_by;
```

## Migrate to `2.2.0`

Projects overriding UserController may now use AbstractUserController with 4 parameters:

- `U extends User` as handled Entity
- `R` as Representation
- `T extends UserDto` as Input-Entity
- `S extends UserSpec<U>` as Specification

By Default the AbstractUserController is implemented as follows:

```java

@RestController
@RequestMapping("/v1/users")
public class UserController extends AbstractUserController<User, User, UserDto, UserSpec<User>> {

    public UserController(UserService userService, UserRepresentationDefaultAssembler assembler) {
        super(userService, assembler);
    }
}
```

If you wish to use an own Representation, you have to do three steps:

1. Write your own controller
2. Write your own Representation
3. Write your own Assembler

```java

@RestController
@RequestMapping("/v1/users")
public class MyUserController extends AbstractUserController<MyUser, MyUserRepresentation, UserDto, UserSpec<User>> {
    public UserController(UserService userService, MyUserRepresentationAssembler assembler) {
        super(userService, assembler);
    }
}

public class MyUserRepresentation {
    private Long id;
    private String firstName;
    private String lastName;
}

@Primary        // <- to disable the UserRepresentationDefaultAssembler
@Component
public class MyUserRepresentationAssembler
        extends AbstractRepresentationAssembler<User, MyUserRepresentation> {
    @Override
    public @NonNull MyUserRepresentation toModel(@NonNull User entity) {
        return MyUserRepresentation.builder()
                .id(entity.getId())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .build();
    }
}
```

## Migrate to `2.1.1`

- Configure the following Sentry properties in the application.yaml:
    - api_url
    - organization
    - project
- `environment`, `token` and `dsn` should be set in the Container Stacks
- You can find other Configurations in the `application.yaml`. Like Version tracking `release: @project.version@`
- New `/sentry/feedback` Post-Endpoint
    - Input:
      `{
      "eventId": "c3e0aefba2cd43c1b4570f96d14e14dc",
      "name": "Test User",
      "email": "test@mail.de",
      "comments": "Comment to Issue"
      }`
        - The eventId refers to the Sentry Issue Id.

## Migrate to `2.1.0`

- Replace `org.jetbrains.annotations.NotNull` with `jakarta.validation.constraints.NotNull` in all files
- Replace `org.jetbrains.annotations.Nullable` with `jakarta.annotation.Nullable` in all files
- If you have overridden or extended the `DefaultRoleInitializer` you have to change the constructor from `public MyRoleInitializer(RightService rightService, RoleService roleService) `
  to
  `public MyRoleInitializer(RightService rightService, RoleService roleService, DefaultRoleProperties defaultRoleProperties)`
- If you have accessed `USER_ROLE_NAME` or `USER_ROLE_DESCRIPTION` provided by `DefaultRoleInitializer` you have to change it to `defaultRoleProperties.getName()` and `defaultRoleProperties.getDescription()` respectively.

## Migrate to `2.0.6`

LDAP group sync

- remove `userRoleAttr` from any configuration
- the following parameters have to be set:
    - `groupSearchBase`
    - `groupSearchFilter`
    - `defaultRole`
- if you know what you are doing even `groupRoleAttribute` can be set.

The complete list of ldap associated env variables:

```yaml
app:
  auth:
    ldap:
      enabled: true
      allow-signup: true
      update-role: true
      user-search-base: ou=users
      user-search-filter: (mail={0})
      group-search-base: ou=groups
      group-search-filter: (member={0})
      # group-role-attribute: spring.security.ldap.dn # default value
      # default-role: USER # default value
      user-firstname-attr: givenName # default = "notSet"
      user-lastname-attr: sn # default = "notSet
      url: ldap://ldap.admin.frachtwerk.de:389/dc=user,dc=frachtwerk,dc=de
      manager-dn: uid=service.user,ou=services,ou=users,dc=user,dc=frachtwerk,dc=de
      manager-password: serviceuserpassword
      roles:
        - src: 'cn=admins,ou=groups,dc=user,dc=frachtwerk,dc=de'
          dst: 'ADMIN'
        - src: 'cn=users,ou=groups,dc=user,dc=frachtwerk,dc=de'
          dst: 'USER'
        # if 'group-role-attribute' is set to 'cn' roles can be mapped like this:
        # - src: 'intern'
        #   dst: 'USER'
```

## Migrate to `2.0.2`

Breaking Changes concerning openApi documentation

- If there are any project specific swagger-configurations, delete them.
- Follow this (https://springdoc.org/v2/#migrating-from-springfox) migration guide to update your api-documentation

## Migrate to `2.0.0`

### Environment

- The file `.mvn/jvm.config` with the following content must be created in the project root directory. This is necessary because due to an upgrade of the formatter maven has to be configured in advance.

```config
--add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED
```

- All Java-based images in the pipeline, as well as the Dockerfiles, must be changed to Java-17-based images.

### Maven (pom.xml)

- The property `java.version` must be changed to `17`
- The version of `org.springframework.boot.spring-boot-starter-parent` must be changed to `3.0.4`
- The version of `de.frachtwerk.spring-essencium-backend` must be changed to `2.0.0`
- The dependency `spring-boot-properties-migrator` has to be added

```xml
        <!-- https://mvnrepository.com/artifact/org.springframework.boot/spring-boot-properties-migrator -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-properties-migrator</artifactId>
</dependency>
```

- The dependency `com.github.tomakehurst.wiremock-jre8` has to be replaced by `com.github.tomakehurst.wiremock` using version `3.0.0-beta-4` (or higher)
- The Version of `com.h2database.h2` must be changed to `2.1.214`
- The Version of `org.postgresql.postgresql` must be changed to `42.5.4`
- The Version of `net.kaczmarzyk.specification-arg-resolver` must be changed to `3.0.1`
- If used `org.springframework.security.spring-security-oauth2-client`
  and `org.springframework.security.spring-security-oauth2-jose` have to be replaced by `org.springframework.boot.spring-boot-starter-oauth2-resource-server`
  and `org.springframework.boot.spring-boot-starter-oauth2-client`
- `javax`-packages have to be migrated to corresponding `jakarta`-packages, except `javax.servlet-api` (there is no corresponding jakarta-package)
- Every `fasterxml`-dependency has to be removed.
- The Dependency `com.cosium.code.maven-git-code-format` has to be replaced by `com.cosium.code.git-code-format-maven-plugin` using version `4.2` (or higher)
  -
  Use
  `mvn org.codehaus.mojo:build-helper-maven-plugin:add-test-source@add-integration-test-sources git-code-format:format-code`
  to format your code completely (including Integration Tests, see [README](./README.md))

:warning: Individually, the version statuses of each dependency used must be checked and updated.

### Code / Application

- `org.hibernate.dialect.PostgreSQL10Dialect` has to be replaced by `org.hibernate.dialect.PostgreSQLDialect` in every profile-yaml using it.
- jwt-secrets have to be at least 32 char
- `Model` and `NativeIdModel` have been deprecated. Consider using `IdentityIdModel` respectively `SequenceIdModel`
  instead. :warning: be aware of the sequence names in existing Databases
- Projects using this old code snippet have to change to the new one since `GenerationType.AUTO` isn't supported by Hibernate 6.1.x anymore:

```java
// old code
public class NativeIdModel extends AbstractModel {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "native")
    @SequenceGenerator(name = "native", sequenceName = "native", allocationSize = 1)
    private Long id;
}

// new code
public abstract class SequenceIdModel extends AbstractModel {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hibernate_sequence")
    @SequenceGenerator(
            name = "hibernate_sequence",
            sequenceName = "hibernate_sequence",
            allocationSize = 1)
    private Long id;
}
// If you have used `sequenceName = "native"` in your Project before, you should implement your own id using a SequenceGenerator with `sequenceName = "native"`. 
```

- Projects using this old code snippet have to change to the new one since `"org.hibernate.type.TextType` isn't supported by Hibernate 6.1.x anymore. Additionally `@Lob` is currently converted into CLOB by Hibernate which is currently unsupported by PostgreSQL.

```java
// old
public class Example extends NativeIdModel {
    @Lob
    @Type(type = "org.hibernate.type.TextType")
    private String string;
}

// new
public class Example extends SequenceIdModel {
    @JdbcTypeCode(Types.LONGVARCHAR)
    private String string;
}
```

- `javax` has to be replaced by `jakarta`
- Pipeline and docker images have to be upgraded
- To keep the `FW_` table prefix, the following has to be added in `application.yaml`:

```yaml
essencium-backend:
  jpa:
    table-prefix: "FW_"
```

- The default table naming strategy of hibernate and spring boot has changed. The new style uses camelCase column names. To activate the previously used `under_score`-style the following has to be added in `application.yaml`:

```yaml
essencium-backend:
  jpa:
    camel-case-to-underscore: true
```

## Migrate to `1.23.0`

- Change Spring Version to `2.7.5`
- ResourceProperties (spring.resources) is deprecated. If you need to access resources information, you need to inject WebProperties and access its getResources accessor.
    - Change `Resources resources` to `WebProperties webproperties` and access the Information with `webproperties.getResources()`
- Major Update in H2 Database:
    - The maximum length of CHARACTER, CHARACTER VARYING and VARCHAR_IGNORECASE, columns, BINARY, BINARY VARYING, JAVA_OBJECT, GEOMETRY and JSON values is 1_000_000_000 characters.
    - `NEXTVAL` is replaced by `NEXT VALUE FOR`
    - Only Compatible in Legacy Mode - use the database URL jdbc:h2:~/test;MODE=LEGACY or the SQL statement SET MODE LEGACY

## Migrate to `1.18.6`

* `TranslationController#updateTranslation` now accepts a `TranslationDto` as first and only parameter instead of a `Translation`. If you override this method in your application it needs to be adapted accordingly.

## Migrate to `1.18.4`

Version `1.18.4` switches from 4-digit locales to 2-digit locales. Therefore, all translation files and mail translation files have to be renamed from `...translation-xx_XX.properties` to `...translation-xx.properties`. Same goes for all e-mail templates, located under `src/main/resources/templates`. Also, all occurrences of `de_DE`, `en_US`, ... in config files (`application-*.yaml`) need to be replaced by their language-only equivalent.

⚠️ Moreover, if you implemented a custom `DataInitializationConfiguration` in your application, make sure to include `DataMigrationInitializer` in the return result of `getInitializers()`, otherwise the application won't start.

## Migrate to `1.18.3`

* Spring's `ErrorController` interface has changed, see [here](https://github.com/spring-projects/spring-boot/commit/1caca6e3d0eab2ab2af160fcf66cd9354f28323e#diff-7266013b572df782aaa79f326681788ca72ba9c2fd44820b8c7c5ee080b24da9). If your project overrides this class, you need to adapt it accordingly (i.e. remove `getErrorPath()` method).

## Migrate to `1.18.2`

* Constructor of `WebSecurityConfig` has changed. If your project overrides this class, you need to change it accordingly. See [here](https://git.frachtwerk.de/web-starter/backend/-/blob/8708f1e6bed1fe0fcab6be90556d7506fe034299/spring-starter-backend-lib/src/main/java/de/frachtwerk/starter/backend/configuration/WebSecurityConfig.java#L63).

## Migrate to `1.18.0`

For controller method access management the annotation `@RestrictToOwnedEntities` is now deprecated. Use `@RestrictAccessToOwnedEntities` and `@OwnershipSpec` instead.

## Migrate to `1.17.2`

Email templates are now split in header, footer and main sections. Different languages of emails are now supported too. Therefore, the freemarker templates and your application.yaml files need to be adapted.

See this [commit](https://git.frachtwerk.de/web-starter/backend/-/commit/9a1ec3d769d2a0cb9cc87bcef70cd4290c052e45).

## Migrate to `1.17.0`

One constructor of the User object expects a User object now instead of the UserDto. If you used this constructor in your application you have to adapt it. Also, the frontend [needs to be adapted](https://git.frachtwerk.de/web-starter/frontend/-/blob/master/MIGRATION.md).

## Migrate to `1.16.0`

No backend-side changes needed. However, frontend [needs to be adapted](https://git.frachtwerk.de/web-starter/frontend/-/blob/master/MIGRATION.md).

## Migrate to `1.15.0`

## Mails

Version `1.15.0` switches from plain text mail to HTML mails. Therefore, the following files were removed:

- `resources/templates/ContactMessage.tmplt`
- `resources/templates/NewUserMessage.tmplt`
- `resources/templates/ResetToken.tmplt`

These files are replaced with:

- `resources/templates/ContactMessage.ftl`
- `resources/templates/NewUserMessage.ftl`
- `resources/templates/ResetTokenMessage.ftl`

When upgrading to `1.15.0` you need to **copy the new files in your corresponding `resources/templates/` folder**.

You can change the templates to fit your needs. Multiple parameters (like logo, colors or url of the service) can be changed using properties (e.g. with changing your profile or setting environment variables). You can even override the template path using the corresponding properties, e.g. for the welcome mail for new users `mail.new-user-mail.template`. Please make sure, that you use the corresponding properties before manually changing the mail templates.
