# Authentication

Essencium supports three ways to log in:

1. Local user database (username and password), always active
2. LDAP directory (username and password), enabled with `app.auth.ldap.enabled`
3. OAuth 2 / OpenID Connect provider, enabled with `app.auth.oauth.enabled`

All three end in the same Essencium-issued JWT. How the tokens and the filter chain work is described in [Security](../architecture/components/security.md).

## Configuration

- LDAP: [LDAP](started/features/ldap.md)
- OAuth 2 / OpenID Connect: [OAuth 2](started/features/oauth2.md)
- Token lifetimes and keys: [Security](../architecture/components/security.md#jwt-tokens)

## Logging in

### Username and password (local or LDAP)

```http
POST /auth/token
Content-Type: application/json

{ "username": "devnull@frachtwerk.de", "password": "adminAdminAdmin" }
```

The response body contains the access token:

```json
{ "token": "<ACCESS_TOKEN>" }
```

The response also sets the refresh token as cookie `refreshToken` (`HttpOnly`, `Secure`, domain `app.domain`, max age `app.auth.jwt.refresh-token-expiration`). The cookie path is `/auth/renew` below the context path and servlet path, e.g. `/myapp/auth/renew`. Wrong credentials return `401`.

### OAuth 2

`GET /auth/oauth-registrations` lists the configured providers with `name`, `url`, `imageUrl`, `allowSignup` and `updateRole`, so a frontend can render login buttons.

1. Open `/oauth2/authorization/<registration-id>` in the browser, optionally with `?redirect_uri=<url>`. The provider's login page opens.
2. After a successful login, Essencium redirects to `redirect_uri` if it is listed in `allowed-redirect-urls` (exact match), otherwise to `default-redirect-url`, and appends `?token=<ACCESS_TOKEN>`. If no local user exists and sign-up is disabled, `?login_failure` is appended instead. Disabled users get `401`.
3. If the OAuth flow itself fails, the browser is redirected to `failure-redirect-url`.

No refresh token cookie is set for OAuth logins.

## Making authenticated requests

Send the access token with every request to a protected route (by default `/v1/**` apart from a few public routes, see [access rules](../architecture/components/security.md#customizing-the-access-rules)):

```http
Authorization: Bearer <ACCESS_TOKEN>
```

If the `Authorization` header is missing, the filter reads the query parameter `t` instead. Its value must also include the `Bearer ` prefix (URL-encoded: `?t=Bearer%20<ACCESS_TOKEN>`).

## Renewing the access token

```http
POST /auth/renew
Authorization: Bearer <ACCESS_TOKEN>
User-Agent: <client user agent>
Cookie: refreshToken=<REFRESH_TOKEN>
```

The `Authorization` header must contain an access token that was issued for this refresh token. The token is verified, including its expiry, so renew before the access token expires (`app.auth.jwt.access-token-expiration`). The response has the same shape as the login response.

## Logging out

```http
POST /auth/logout?redirectUrl=<url>
Authorization: Bearer <ACCESS_TOKEN>
```

Logout deletes the refresh token and all access tokens issued for it. If `redirectUrl` is omitted, `app.default-logout-redirect-url` is used. The redirect only happens if the URL matches an entry of `app.allowed-logout-redirect-urls` (`*` is a wildcard) and is an absolute `http`/`https` URL or a relative path, without user info or fragment; otherwise the response is `204`. For users who logged in via OAuth, Essencium redirects to the provider's `logout-uri` if one is configured.

## API tokens

Long-lived tokens for non-interactive clients are created with `POST /v1/api-tokens` and sent like access tokens. Rights, endpoints, restrictions and properties: [API Tokens](started/features/api-tokens.md), [API Token IP Whitelist](started/features/api-token-ip-whitelist.md).

## Invalidating a user's sessions

```http
POST /v1/users/{id}/terminate
```

Requires the right `USER_UPDATE`. All session tokens of the user are deleted, which invalidates their access and refresh tokens immediately. API tokens are not affected.
