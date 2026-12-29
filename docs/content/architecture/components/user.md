# User Management

The library provides the abstract parts of user management; the application supplies the concrete classes (see `essencium-backend-development`):

| Library class                                                               | Application class (development app)    |
| --------------------------------------------------------------------------- | -------------------------------------- |
| `AbstractBaseUser<ID>` (entity, see [Model](model.md#abstractbaseuser))     | `User`                                 |
| `BaseUserDto<ID>` (input)                                                   | `UserDto`                              |
| `BaseUserRepository<USER, ID>`                                              | `UserRepository`                       |
| `AbstractUserService<USER, AUTHUSER, ID, USERDTO>`                          | `UserService`                          |
| `AbstractRepresentationAssembler<USER, REPRESENTATION>`                     | `UserAssembler` → `UserRepresentation` |
| `AbstractUserController<USER, AUTHUSER, REPRESENTATION, USERDTO, SPEC, ID>` | `UserController`                       |
| `BaseUserSpec<USER, ID>` (filter, see [Specification](specification.md))    | used directly                          |

`AUTHUSER` is the principal type, normally `EssenciumUserDetails<ID>`.

## AbstractUserService

Besides the CRUD hooks of `AbstractEntityService` (see [Controller](controller.md#services)) it implements `UserDetailsService` and handles:

- Create: normalizes the email; for local users without password it sets a random password and a reset token and sends the new-user mail with that token. Roles are resolved by name; if none is given, the default role is assigned.
- Update and patch: keeps `source`, hashes a new password only for local users, rejects with `403` (`NotAllowedException`) any change that would leave no user with an admin role (a role holding all `BasicApplicationRight`s). Deleting the last admin is rejected as well.
- Self service: `selfUpdate(user, dto)` changes only `firstName`, `lastName` and `locale`; `selfUpdate(user, Map)` only the fields from `selfUpdatePermittedFields()` (extend it for own fields). `updatePassword` requires the current password and a local user.
- Password reset: `createResetPasswordToken`, `resetPasswordByToken`.
- Sessions: `terminate(username)` deletes all session tokens of a user, `getTokens`, `deleteToken`.
- External users: `createDefaultUser(UserInfoEssentials, source)` creates users on the first LDAP or OAuth2 login.

Abstract methods: `convertDtoToEntity(E dto, Optional<USER> currentEntityOpt)` and `getNewUser()`.

## Endpoints

`AbstractUserController` is mapped to `/v1/users` and extends `AbstractAccessAwareController`.

| Endpoint                                 | Required right        | Description                                                               |
| ---------------------------------------- | --------------------- | ------------------------------------------------------------------------- |
| `GET /v1/users`                          | `USER_READ`           | page of users, filterable (`ids`, `roles`, `name`, `email`, audit fields) |
| `GET /v1/users/basic`                    | `USER_READ`           | filtered list of `BasicRepresentation`                                    |
| `GET /v1/users/{id}`                     | `USER_READ`           | one user                                                                  |
| `POST /v1/users`                         | `USER_CREATE`         | create a user; `409 Conflict` if the email exists                         |
| `PUT /v1/users/{id}`                     | `USER_UPDATE`         | replace a user                                                            |
| `PATCH /v1/users/{id}`                   | `USER_UPDATE`         | update single fields                                                      |
| `DELETE /v1/users/{id}`                  | `USER_DELETE`         | delete a user                                                             |
| `POST /v1/users/{id}/terminate`          | `USER_UPDATE`         | delete all session tokens of the user (logs the user out)                 |
| `GET /v1/users/tokens`                   | `SESSION_TOKEN_ADMIN` | session tokens of all (filtered) users, keyed by user ID                  |
| `GET /v1/users/{id}/tokens`              | `SESSION_TOKEN_ADMIN` | session tokens of one user                                                |
| `DELETE /v1/users/{id}/tokens/{tokenId}` | `SESSION_TOKEN_ADMIN` | delete one session token of a user                                        |
| `GET /v1/users/me`                       | login                 | the current user                                                          |
| `PUT /v1/users/me`                       | login                 | update the current user (`selfUpdate`)                                    |
| `PATCH /v1/users/me`                     | login                 | update permitted fields of the current user                               |
| `PUT /v1/users/me/password`              | login                 | change the password (`PasswordUpdateRequest`: `password`, `verification`) |
| `GET /v1/users/me/roles`                 | login                 | roles of the current user                                                 |
| `GET /v1/users/me/roles/rights`          | login                 | rights of the current user (from the token)                               |
| `GET /v1/users/me/tokens`                | login                 | own session tokens                                                        |
| `DELETE /v1/users/me/tokens/{id}`        | login                 | delete an own session token                                               |

The `/v1/users/me` endpoints accept only access tokens, not API tokens.

## Database model

With the default naming strategy (`essencium.jpa.*`) the user table is `FW_USER` and the role assignment `FW_USER_ROLES`.

| Column                                                 | Constraints / default                  |
| ------------------------------------------------------ | -------------------------------------- |
| `id`                                                   | declared by the application            |
| `created_at`, `created_by`, `updated_at`, `updated_by` | audit fields                           |
| `email`                                                | not empty, unique, max. 150 characters |
| `enabled`                                              | default `true`                         |
| `failed_login_attempts`                                | default `0`                            |
| `first_name`, `last_name`                              | not empty                              |
| `locale`                                               | not null, default `de`                 |
| `login_disabled`                                       | default `false`                        |
| `password`                                             | hash                                   |
| `password_reset_token`                                 |                                        |
| `source`                                               | `null` means `local`                   |

Additional columns come from the application's user entity (`phone`, `mobile` in the development applications).

## Output

`GET /v1/users/me` in the development application (`UserRepresentation`):

```json
{
  "id": 1,
  "firstName": "Admin",
  "lastName": "User",
  "phone": null,
  "mobile": "+491234567890",
  "email": "devnull@frachtwerk.de",
  "locale": "de",
  "roles": [
    {
      "name": "ADMIN",
      "description": "Administrator",
      "rights": [
        { "authority": "USER_READ", "description": "", "title": "USER_READ", "id": "USER_READ" }
      ],
      "protected": true,
      "defaultRole": false,
      "systemRole": true,
      "editable": false,
      "title": "ADMIN",
      "id": "ADMIN"
    }
  ],
  "enabled": true,
  "loginDisabled": false,
  "source": "local"
}
```
