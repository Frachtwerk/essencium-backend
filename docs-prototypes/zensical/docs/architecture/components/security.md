# Security

Essencium supports three authentication methods that can be combined as needed:

1. **Local** user database (username / password login) — always active
2. External **LDAP** directory (username / password login) — optional
3. External **OAuth 2** provider (OpenID Connect flow) — optional

By default, an initial admin user is created with username `devnull@frachtwerk.de` and password `adminAdminAdmin`. Roles and rights are always managed in the local database, regardless of which authentication method is used.

### Classes

1. `WebSecurityConfig`: Central Spring Security configuration. Defines which endpoints are protected, registers authentication providers, and sets up the JWT filter chain.

2. `JwtTokenAuthenticationFilter`: A request filter that reads the JWT from the `Authorization: Bearer` header or the `?t=` query parameter, verifies its signature and session validity via `JwtTokenService`, and passes the parsed claims downstream.

3. `JwtAuthenticationProvider`: Receives the pre-validated claims from the filter and builds a `UserDetails` object from them. Does not perform signature verification or session checks — that responsibility belongs to `JwtTokenAuthenticationFilter`.

4. `DaoAuthenticationProvider`: Handles local username/password logins by loading the user from the database and verifying the password hash.

5. `LdapAuthenticationProvider`: Handles LDAP logins. Binds to the LDAP server with the user's credentials and maps LDAP group memberships to application roles.

6. `OAuth2LoginAuthenticationProvider`: Handles the OAuth 2 / OpenID Connect login flow, configured via `http.oauth2Login(...)` in `WebSecurityConfig`. After a successful redirect from the external provider, the user is looked up or created in the local database.

### Public and Protected Endpoints

The access rules are defined in the bean `EssenciumEndpointAccess`. `WebSecurityConfig` builds its request matchers from it, and the API documentation uses the same rules. The defaults are:

| Rule                            | Endpoints                                                                                                         | Effect                                                                                                                            |
| ------------------------------- | ----------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| protected                       | `/v1/**`                                                                                                          | authentication required, the JWT filter evaluates the token                                                                       |
| public                          | `GET /v1/translations/**`, `/v1/reset-credentials/**`, `/v1/set-password/**`, `/v3/api-docs/**`, `/swagger-ui/**` | exceptions from the protected rules, excluded from Spring Security                                                                |
| optional authentication         | `/v1/contact/**`                                                                                                  | the user is resolved if an `Authorization` header is sent, otherwise the request passes anonymously                               |
| token checked by the controller | `POST /auth/renew`, `POST /auth/logout`                                                                           | documentation only: public for Spring Security, but the controller requires the bearer token, so they are documented as protected |

Everything that no protected rule matches (e.g. `/auth/token`, `/sentry/**`, `/actuator/**`) is public.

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

#### Customizing the access rules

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

### OpenAPI Security Requirements

Applications usually declare a global security requirement, e.g. `@OpenAPIDefinition(security = @SecurityRequirement(name = "bearerAuth"))`. Without further measures every operation would inherit it, including the public ones. The `PublicEndpointsOpenApiCustomizer` registered by Essencium therefore sets the documented security according to the access rules, including the customized ones:

- public operations get `security: []`
- operations with optional authentication get `security: [{}, {bearerAuth: []}]` (anonymous or token)
- protected operations and those whose controller checks the token keep the global requirement

Operations that declare their own security requirement (`@SecurityRequirement` or an empty `@SecurityRequirements()` on the operation or controller) are left untouched. If there is no global security requirement, the customizer does nothing. It applies to the default document and to all `GroupedOpenApi` groups.

### Password Strength

Local password strength is enforced via the [zxcvbn](https://github.com/dropbox/zxcvbn) library. The required strength level (1–4) is configured with `app.security.min-password-strength`; the default is 4 (the development applications use 3). See the [zxcvbn demo](https://lowe.github.io/tryzxcvbn/) to understand how passwords are scored, and this [article](https://dropbox.tech/security/zxcvbn-realistic-password-strength-estimation) for the underlying approach.

### JWT Tokens

Once a login succeeds, the system issues two tokens: a short-lived **access token** and a long-lived **refresh token**. Both are JWTs. Session tokens are stored server-side and looked up by their `kid` (key ID) claim on each request. Token lifetimes are configured with:

- `app.auth.jwt.access-token-expiration` (default: 900 seconds / 15 minutes)
- `app.auth.jwt.refresh-token-expiration` (default: 2592000 seconds / 30 days)

### Token Invalidation

Because session tokens are stored server-side, they can be explicitly revoked. Calling `POST /v1/users/{id}/terminate` deletes all stored session tokens for that user via `JwtTokenService`, immediately invalidating all active access and refresh tokens.

See the [Authentication Guide](https://frachtwerk.github.io/essencium-backend/devguide/authentication) for the API call details.

> For configuration instructions, see the [Authentication Guide](https://frachtwerk.github.io/essencium-backend/devguide/authentication).
