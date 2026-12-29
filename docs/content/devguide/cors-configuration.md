# CORS Configuration

`CorsConfig` registers a `CorsFilter` for all paths, configured by `AppCorsProperties` (`app.cors.*`). Spring Security uses the same filter (`http.cors(...)`).

| Property                          | Default                                                            |
| --------------------------------- | ------------------------------------------------------------------ |
| `app.cors.allowed-origins`        | `http://localhost:3000`, `http://localhost:5173`, `http://localhost:8098` |
| `app.cors.allowed-origin-patterns` | empty                                                             |
| `app.cors.allow-credentials`      | `true`                                                             |
| `app.cors.allowed-methods`        | `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`, `HEAD`         |
| `app.cors.allowed-headers`        | `*`                                                                |
| `app.cors.exposed-headers`        | `Authorization`                                                    |
| `app.cors.max-age`                | `3600` (seconds)                                                   |

If `allowed-origin-patterns` is not empty, it is used and `allowed-origins` is ignored. If both are empty, the application fails to start. The effective origins are logged at startup.

## Credentials

On cross-origin requests, browsers only store the `refreshToken` cookie from `/auth/token` and send it to `/auth/renew` if `allow-credentials` is `true` and the frontend sends credentials (`credentials: 'include'` with fetch, `withCredentials: true` with axios). With credentials, `Access-Control-Allow-Origin: *` is not allowed. `allowed-origins` therefore needs exact origins, while `allowed-origin-patterns` supports wildcards: Spring answers with the requesting origin instead of `*`.

```yaml
app:
  cors:
    allowed-origins:
      - https://app.example.com
```

```yaml
app:
  cors:
    allowed-origin-patterns:
      - https://*.example.com
      - http://localhost:*
```

!!! warning

    `allowed-origin-patterns: ['*']` accepts every origin, with credentials. `CorsConfig` logs a warning in this case. Use it only for local development.

The refresh token cookie is also `Secure` and has the domain `app.domain`, see [Authentication](authentication.md#username-and-password-local-or-ldap).

## Environment variables

Lists can be set as comma-separated values:

```yaml
services:
  backend:
    environment:
      APP_CORS_ALLOWED_ORIGINS: 'https://app.example.com,https://admin.example.com'
      # or
      APP_CORS_ALLOWED_ORIGIN_PATTERNS: 'https://*.example.com'
```

## Troubleshooting

- "blocked by CORS policy": the frontend origin (scheme, host and port) is not in `allowed-origins` or does not match a pattern.
- Refresh token cookie missing: check `allow-credentials`, the frontend's credentials option, `app.domain` and HTTPS.
- Preflight `OPTIONS` fails: `OPTIONS` must be in `allowed-methods`, and the requested headers must be allowed by `allowed-headers`.
