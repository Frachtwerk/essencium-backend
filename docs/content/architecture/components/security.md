# Security

Essencium supports three authentication methods, which can be combined:

1. local users (username and password), always active
2. LDAP (username and password), `app.auth.ldap.enabled`
3. OAuth 2 / OpenID Connect, `app.auth.oauth.enabled`

Roles and rights are always managed in the local database. LDAP and OAuth2 users are created locally on their first login if sign-up is allowed (`app.auth.ldap.allow-signup`, `app.auth.oauth.allow-signup`, both default `false`). The library creates no users itself; initial users are configured with `essencium.init.users` (see [Initialization](initialization.md#users)). Configuration: [Authentication Guide](../../devguide/authentication.md).

## Classes

- `WebSecurityConfig`: the filter chain (stateless, CSRF, form login and HTTP Basic disabled), the request matchers from `EssenciumEndpointAccess`, the authentication providers and the JWT filter.
- `JwtTokenAuthenticationFilter`: runs only for requests matched by a protected rule. Reads the token from the `Authorization: Bearer` header or, if the header is missing, from the query parameter `t` (the value also needs the `Bearer ` prefix), and verifies it with `JwtTokenService`. Rejects refresh tokens. For `/v1/users/me/**` and `/v1/api-tokens/**` it accepts only access tokens, not API tokens. Refresh tokens are only accepted by `POST /auth/renew` from the `refreshToken` cookie; the controller verifies them with the filter's `getAuthentication` itself. For API tokens it checks the IP whitelist and pre-shared secret if configured (`app.auth.token.*`, see [API Token IP Whitelist](../../devguide/started/features/api-token-ip-whitelist.md)).
- `JwtAuthenticationToken`: the authentication the filter creates; its principal, an `EssenciumUserDetails`, is built from the verified claims without a database lookup.
- `DaoAuthenticationProvider`: local login against the user table (`AbstractUserService` as `UserDetailsService`).
- `LdapAuthenticationProvider`: LDAP bind login; maps LDAP groups to roles (`app.auth.ldap.roles`). `LdapUserContextMapper` loads the local user, creates it if `app.auth.ldap.allow-signup` is set and replaces its roles if `app.auth.ldap.update-role` is set.
- `OAuth2LoginAuthenticationProvider` and `OidcAuthorizationCodeAuthenticationProvider`: OAuth2 and OpenID Connect login via `http.oauth2Login(...)`; `OAuth2SuccessHandler` looks up the local user (or creates it if sign-up is allowed) and issues an access token; OAuth2 logins get no refresh token.
- `BruteForceProtectionService`: counts failed logins and sets `loginDisabled` after `app.security.max-failed-logins` (default 10) attempts; a successful login resets the counter.

## Public and Protected Endpoints

The access rules are defined in the bean `EssenciumEndpointAccess`. `WebSecurityConfig` builds its request matchers from it, and the API documentation uses the same rules. The defaults are:

| Rule                            | Endpoints                                                                                                         | Effect                                                                                                                            |
| ------------------------------- | ----------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| protected                       | `/v1/**`                                                                                                          | authentication required, the JWT filter evaluates the token                                                                       |
| public                          | `GET /v1/translations/**`, `/v1/reset-credentials/**`, `/v1/set-password/**`, `/v3/api-docs/**`, `/swagger-ui/**` | exceptions from the protected rules, excluded from Spring Security                                                                |
| optional authentication         | `/v1/contact/**`                                                                                                  | the user is resolved if an `Authorization` header is sent, otherwise the request passes anonymously                               |
| token checked by the controller | `POST /auth/renew`, `POST /auth/logout`                                                                           | documentation only: public for Spring Security, but the controller requires the bearer token, so they are documented as protected |

Everything that no protected rule matches (e.g. `/auth/token`, `/sentry/**`, `/actuator/**`) is public. Only `/oauth2/**` and `/login/oauth2/**` (relative to the context path) always run through the filter chain, because the OAuth2 login needs it.

!!! warning

    Public requests are excluded from Spring Security entirely
    (`WebSecurity#ignoring`). A token is not evaluated and method security such as
    `@PreAuthorize` cannot grant access. An application endpoint like `/v2/orders`
    is therefore only protected if a protected rule matches it, see [Customizing
    the access rules](#customizing-the-access-rules).

!!! warning

    This also applies to the actuator endpoints (`/actuator/**`). They are public
    by default, e.g. for the Docker healthcheck on `/actuator/health`. Only expose
    endpoints that may be read anonymously
    (`management.endpoints.web.exposure.include`) or protect them with a custom
    rule, and keep `management.endpoint.health.show-details` at `never`:
    `when-authorized` has no effect on public requests, and `always` publishes
    component details to everyone.

### Customizing the access rules

Applications extend or override the defaults by registering one or more `EndpointAccessCustomizer` beans. They are applied after the defaults, in `@Order`, and the result is used for both the security configuration and the API documentation, so both always agree.

Protect additional application endpoints and make exceptions:

```java
@Configuration
public class AppEndpointAccessConfig {

  @Bean
  public EndpointAccessCustomizer appEndpointAccess() {
    return rules ->
        rules
            .protect("/v2/**")
            .permit(HttpMethod.GET, "/v2/status")
            .optionalAuth(HttpMethod.POST, "/v2/feedback")
            .protect("/actuator/**")
            // also covers /actuator/health itself and the probes /actuator/health/liveness
            // and /actuator/health/readiness; a GET rule applies to HEAD as well
            .permit(HttpMethod.GET, "/actuator/health/**");
  }
}
```

Override defaults: remove a default rule and add a different one if needed. A `remove…` method fails with an `IllegalArgumentException` at startup if the rule does not exist, e.g. because the method or pattern does not match the default exactly or a later Essencium release changed the default:

```java
@Bean
public EndpointAccessCustomizer protectTranslations() {
  return rules ->
      rules
          // translations require a login
          .removePublic(Rule.of(HttpMethod.GET, "/v1/translations/**"))
          // contact form without optional authentication
          .removeOptionalAuth(Rule.of("/v1/contact/**"));
}
```

| Builder method                                                                                                    | Effect                                                                                              |
| ----------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| `protect([method,] pattern)`                                                                                      | authentication required, unless a public rule matches as well                                       |
| `permit([method,] pattern)`                                                                                       | public, takes precedence over protected rules                                                       |
| `optionalAuth([method,] pattern)`                                                                                 | within a protected rule: authenticated if an `Authorization` header is present, anonymous otherwise |
| `tokenCheckedByController([method,] pattern)`                                                                     | documentation only, for public endpoints whose controller checks the token itself                   |
| `removeProtected(rule)`, `removePublic(rule)`, `removeOptionalAuth(rule)`, `removeTokenCheckedByController(rule)` | removes an existing rule, fails if there is none                                                    |
| `protectedRules()`, `publicRules()`, `optionalAuthRules()`, `tokenCheckedByControllerRules()`                     | the rules collected so far (read-only)                                                              |

Patterns use the Spring `PathPattern` syntax and are relative to the servlet path (`spring.mvc.servlet.path`), like the controller mappings and the paths in the API documentation. With the servlet path `/api`, the default rule `/v1/**` protects requests to `/api/v1/**`, and an application rule `protect("/v2/**")` protects `/api/v2/**`. A rule without a method applies to all methods, a rule for `GET` also applies to `HEAD`, because Spring MVC handles `HEAD` requests with the `GET` handler.

The API documentation only knows URI templates like `/v2/orders/{id}`, not the concrete values. They are classified conservatively: an operation is documented as public or with optional authentication only if this applies to every value of its path variables. If a rule covers only some values, e.g. `protect("/v2/orders/{id:[0-9]+}")` or `protect("/v2/orders/export")`, the operation `/v2/orders/{id}` keeps the global security requirement. The same applies to a `permit` rule that covers only some values. Wildcards in documented paths (`*`, `**`, `{*rest}`) stand for unknown values as well, so `permit("/v2/{id}")` does not make `/v2/{*rest}` public, whereas `permit("/v2/public/**")` makes `/v2/public/{*rest}` public. A rule with literals around a variable, e.g. `permit("/v2/files/{name}.json")`, covers the operation `/v2/files/{file}.json` completely unless the variable has a regex.

## OpenAPI Security Requirements

Applications usually declare a global security requirement, e.g. `@OpenAPIDefinition(security = @SecurityRequirement(name = "bearerAuth"))`. Without further measures every operation would inherit it, including the public ones. The `PublicEndpointsOpenApiCustomizer` registered by Essencium therefore sets the documented security according to the access rules, including the customized ones:

- public operations get `security: []`
- operations with optional authentication get `security: [{}, {bearerAuth: []}]` (anonymous or token)
- protected operations and those whose controller checks the token keep the global requirement

Operations that declare their own security requirement (`@SecurityRequirement` or an empty `@SecurityRequirements()` on the operation or controller) are left untouched. If there is no global security requirement, the customizer does nothing. It applies to the default document and to all `GroupedOpenApi` groups.

## Password Strength

`@StrongPassword` (on `BaseUserDto.password` and `PasswordUpdateRequest.password`, used by `PUT /v1/users/me/password` and `POST /v1/set-password`) rates passwords with [zxcvbn](https://github.com/nulab/zxcvbn4j) on a scale from 0 to 4. The minimum score is `app.security.min-password-strength`, default 4 (the development applications use 3). The [zxcvbn demo](https://lowe.github.io/tryzxcvbn/) shows how passwords are scored.

## JWT Tokens

A login creates a refresh token, sent as `HttpOnly`, `Secure` cookie `refreshToken` restricted to the path of `/auth/renew`, and returns a first access token. `POST /auth/renew` issues a new access token and expires the previous access tokens of the same refresh token; it requires the refresh token cookie and the current access token in the `Authorization` header. API tokens (`/v1/api-tokens`) are a third token type for technical clients.

Every token has its own row in the session token table (`SessionToken`) with its own signing key. The token header carries the row ID as `kid`; a token is only valid as long as its row exists. The access token contains the user ID, names, locale, roles, rights and the additional claims of the user (`AbstractBaseUser#getAdditionalClaims`).

| Property                                    | Default           | Description                                                    |
| ------------------------------------------- | ----------------- | -------------------------------------------------------------- |
| `app.auth.jwt.issuer`                       | none, required    | `iss` claim; changing it invalidates all tokens                |
| `app.auth.jwt.access-token-expiration`      | 900 (15 minutes)  | seconds                                                        |
| `app.auth.jwt.refresh-token-expiration`     | 2592000 (30 days) | seconds, also the cookie `Max-Age`                             |
| `app.auth.jwt.max-session-expiration-time`  | 86400 (24 hours)  | the cleanup job deletes tokens expired longer than this ago    |
| `app.auth.jwt.cleanup-interval`             | 3600 (1 hour)     | seconds between runs of the cleanup job (`EssenciumScheduler`) |
| `app.auth.jwt.default-api-token-expiration` | 2592000 (30 days) | validity of API tokens without explicit expiration             |

## Token Invalidation

Because tokens are stored server-side, deleting their rows revokes them immediately:

- `POST /v1/users/{id}/terminate` (right `USER_UPDATE`) deletes all session tokens of a user.
- `POST /auth/logout` deletes the current session.
- `UserTokenInvalidationAspect` deletes the session tokens of a user when the user is deleted or saved with a changed email, locale, roles, source, enabled or locked state, and of all users of a role when rights are removed from it. Saves by the data initializers are skipped. Roles and rights still assigned to users cannot be deleted (`DataIntegrityViolationException`).

See the [Authentication Guide](../../devguide/authentication.md) for the API calls.
