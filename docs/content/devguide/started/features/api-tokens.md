# API Tokens

API tokens are long-lived JWTs for non-interactive clients. A user creates a token with a subset of their own rights; requests with the token are authorized with these rights only. Tokens are sent like access tokens (`Authorization: Bearer <token>`).

## Endpoints

All endpoints are below `/v1/api-tokens` and only accept access tokens from a login, not API tokens.

| Request                                 | Rights                         | Description                                                                 |
| --------------------------------------- | ------------------------------ | --------------------------------------------------------------------------- |
| `POST /v1/api-tokens`                   | `API_TOKEN` or `API_TOKEN_ADMIN` | Creates a token. The JWT is returned in the `token` field of the response. |
| `GET /v1/api-tokens`, `GET /v1/api-tokens/{id}` | `API_TOKEN` or `API_TOKEN_ADMIN` | Own tokens.                                                        |
| `GET /v1/api-tokens/basic`              | `API_TOKEN` or `API_TOKEN_ADMIN` | Own tokens as `id` and `name`.                                           |
| `GET /v1/api-tokens/all`                | `API_TOKEN_ADMIN`              | Tokens of all users.                                                        |
| `PATCH /v1/api-tokens/{id}`             | `API_TOKEN` or `API_TOKEN_ADMIN` | Only `{"status": "REVOKED"}` on an `ACTIVE` token is accepted. Without `API_TOKEN_ADMIN`, only own tokens. |
| `DELETE /v1/api-tokens/{id}`            | `API_TOKEN_ADMIN`              | Deletes a token.                                                            |
| `GET /v1/api-tokens/token-expiration-info` | `API_TOKEN` or `API_TOKEN_ADMIN` | Value of `app.auth.jwt.default-api-token-expiration` in seconds.          |

Request body of `POST`:

```json
{
  "description": "CI pipeline",
  "validUntil": "2027-06-30",
  "rights": ["USER_READ"]
}
```

- `description` and `rights` are required. Every requested right must be one of the creator's rights.
- `validUntil` must not be in the past; the token is valid until the end of that day. Without it, the date `app.auth.jwt.default-api-token-expiration` seconds (default 30 days) from now is used.
- The rights `API_DEVELOPER`, `API_TOKEN`, `API_TOKEN_ADMIN` and `SESSION_TOKEN_ADMIN` can never be part of an API token. `app.auth.token.excluded-rights` adds further rights to this list, e.g. user or role administration.

Besides `ACTIVE` and `REVOKED`, Essencium sets the status `REVOKED_USER_CHANGED`, `REVOKED_ROLE_CHANGED` or `REVOKED_RIGHTS_CHANGED` when the owner, one of their roles or a right changes, `USER_DELETED` when the owner is deleted, and `EXPIRED` in a daily job at midnight. Tokens are deleted 30 days after `validUntil`.

The development application defines the roles `TOKEN_USER` (`API_TOKEN`) and `TOKEN_ADMIN` (`API_TOKEN`, `API_TOKEN_ADMIN`, `SESSION_TOKEN_ADMIN`) in `essencium.init.roles`.

## Properties

| Property                                    | Default            | Description                                                                 |
| ------------------------------------------- | ------------------ | --------------------------------------------------------------------------- |
| `app.auth.jwt.default-api-token-expiration` | `2592000`          | Validity in seconds if `validUntil` is not set.                             |
| `app.auth.token.excluded-rights`            | empty              | Additional rights that cannot be granted to API tokens.                     |
| `app.auth.token.allowed-ip-addresses`       | empty              | See [IP whitelist](api-token-ip-whitelist.md).                              |
| `app.auth.token.trusted-proxies`            | empty              | See [IP whitelist](api-token-ip-whitelist.md#behind-a-reverse-proxy).       |
| `app.auth.token.preshared-secrets`          | empty              | See [pre-shared secret](api-token-ip-whitelist.md#api-token-pre-shared-secret-psk). |
| `app.auth.token.preshared-secret-header-name` | `X-API-Token-PSK` | Header carrying the pre-shared secret.                                     |
