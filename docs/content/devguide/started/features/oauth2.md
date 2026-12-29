# OAuth 2 / OpenID Connect

With `app.auth.oauth.enabled: true`, Essencium enables Spring Security's OAuth 2 login. Providers are configured with the standard `spring.security.oauth2.client.*` properties; Essencium reads a few additional keys from the same namespace. The login flow is described in [Authentication](../../authentication.md#oauth-2).

```yaml
app:
  auth:
    oauth:
      enabled: true
      allow-signup: true
      update-role: true
      user-role-attr: groups
      default-redirect-url: https://app.example.com/login
      failure-redirect-url: https://app.example.com/login
      allowed-redirect-urls:
        - https://app.example.com/login
      roles:
        - src: essencium-admin
          dst: ADMIN

spring:
  security:
    oauth2:
      client:
        registration:
          keycloak:
            provider: keycloak
            client-id: essencium
            client-secret: changeme
            client-name: Keycloak # button label
            image-url: https://example.com/keycloak.svg # button icon
            authorization-grant-type: authorization_code
            redirect-uri: https://api.example.com/login/oauth2/code/keycloak
            scope: openid, email, profile
        provider:
          keycloak:
            issuer-uri: https://login.example.com/realms/myrealm
            user-name-attribute: email
            logout-uri: https://login.example.com/realms/myrealm/protocol/openid-connect/logout
```

The `oauth` profile of the development application contains commented examples for Google, GitLab, Keycloak and Azure AD.

## Flow

1. The frontend lists the providers with `GET /auth/oauth-registrations`, a map keyed by registration ID. Each entry contains `name` (`client-name`, otherwise the registration ID), `url` (`/oauth2/authorization/<registration-id>`, without the context path), `imageUrl`, `allowSignup` and `updateRole`.
2. The browser opens `url`, optionally with `?redirect_uri=<frontend URL>`. The value is stored in a cookie for 180 seconds.
3. After the provider redirects back to `/login/oauth2/code/<registration-id>`, Essencium creates or updates the local user and redirects to the stored `redirect_uri` if it is listed in `allowed-redirect-urls`, otherwise to `default-redirect-url`. The access token is appended as `?token=<JWT>`; if no token could be issued (e.g. unknown user without `allow-signup`), `?login_failure` is appended instead.
4. If the OAuth 2 login itself fails, the browser is redirected to `failure-redirect-url`. Without that property, the response is empty.

## Properties (`app.auth.oauth.*`)

| Property                | Default  | Description                                                                                             |
| ----------------------- | -------- | ------------------------------------------------------------------------------------------------------- |
| `enabled`               | `false`  | Enables OAuth 2 login.                                                                                  |
| `default-redirect-url`  | -        | Redirect target after login if no valid `redirect_uri` was passed.                                      |
| `failure-redirect-url`  | -        | Redirect target after a failed login.                                                                   |
| `allowed-redirect-urls` | empty    | Allowed values of `redirect_uri`. Compared exactly; wildcards are not supported.                        |
| `allow-signup`          | `false`  | Create a local user on the first login.                                                                 |
| `update-role`           | `false`  | Replace the user's roles with the mapped roles on every login. Without a match, the default role is set. |
| `user-role-attr`        | `groups` | User attribute (claim) that contains the provider's roles or groups; a string or a list.                |
| `roles[].src`, `.dst`   | empty    | Maps a value of `user-role-attr` to an Essencium role.                                                  |

`allow-signup`, `update-role`, `user-role-attr` and `roles` can be overridden per provider under `spring.security.oauth2.client.provider.<id>`.

## Additional Provider and Registration Keys

| Key                                                              | Description                                                                 |
| ---------------------------------------------------------------- | --------------------------------------------------------------------------- |
| `registration.<id>.client-name`, `.image-url`                    | Returned by `/auth/oauth-registrations`.                                    |
| `registration.<id>.attributes.username`, `.firstname`, `.lastname`, `.name` | Attribute names for e-mail, first name, last name and full name (non-OIDC providers). Defaults: `email`, `given_name`, `family_name`, `name`. |
| `provider.<id>.logout-uri`                                       | For users of this provider, `POST /auth/logout` redirects here instead of to the logout redirect URL. |
| `provider.<id>.allow-signup`, `.update-role`, `.user-role-attr`, `.roles` | Per-provider overrides of the global properties.                   |

For OpenID Connect logins, first name, last name and e-mail are taken from the standard claims `given_name`, `family_name` (or `name`) and `email`.

!!! warning

    - The provider key must be identical to the registration ID, and every registration needs a `provider.<id>` entry. `/auth/oauth-registrations` and the login fail otherwise. `POST /auth/logout` of an OAuth user also reads `registration.<id>.provider`, so set it explicitly.
    - Users are matched by e-mail address. The provider must deliver it in the username attribute.
    - `/oauth2/**` and `/login/oauth2/**` are relative to the context path, not to `spring.mvc.servlet.path`.
