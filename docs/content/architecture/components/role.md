# Role Management

A role is a named set of rights. Users have any number of roles; their effective authorities are the rights of all roles plus the role names themselves (see [Right Management](right.md)).

Classes: `Role` (entity, implements `GrantedAuthority`), `RoleDto` (input), `RoleService`, `RoleController`, `RoleRepository`.

## Rules enforced by RoleService

- Protected roles (`isProtected`) cannot be updated, patched or deleted via the service (`403`).
- System roles (`isSystemRole`) cannot be updated via `PUT` or `PATCH` (`403`): `RoleDto` has no system flag, and `RoleService#save` rejects a change of the flag. System roles are the roles from `essencium.init.roles` and `DefaultRoleInitializer#getAdditionalRoles()` (see [Initialization](initialization.md)); they are maintained there. Roles removed from there lose the system and protected flags on the next start.
- Only one role can be the default role (`isDefaultRole`); saving a second one is rejected with `400`. It is assigned to new users without roles.
- A role cannot be deleted while users are assigned to it (`403`).
- `PATCH` accepts the keys `description`, `isProtected`, `isDefaultRole` and `rights` (list of authority strings); a `name` key is rejected with `400`, other keys are ignored. Note that these keys differ from the JSON names used by `POST` and `PUT` (`protected`, `defaultRole`).
- Every change resets `AdminRightRoleCache` and invalidates the tokens of affected users (`UserTokenInvalidationAspect`).

## Endpoints

`RoleController` is mapped to `/v1/roles`. The path variable is the role name.

| Endpoint                  | Required right | Description                                                      |
| ------------------------- | -------------- | ---------------------------------------------------------------- |
| `GET /v1/roles`           | `ROLE_READ`    | page of roles including their rights (`page`, `size`, `sort`)    |
| `GET /v1/roles/{name}`    | `ROLE_READ`    | one role                                                         |
| `POST /v1/roles`          | `ROLE_CREATE`  | create a role, `409 Conflict` if the name exists                 |
| `PUT /v1/roles/{name}`    | `ROLE_UPDATE`  | replace a role; the name in the body must match the path (`400`) |
| `PATCH /v1/roles/{name}`  | `ROLE_UPDATE`  | update single fields                                             |
| `DELETE /v1/roles/{name}` | `ROLE_DELETE`  | delete a role, `204`                                             |
| `OPTIONS /v1/roles/**`    | –              | allowed methods                                                  |

`RoleDto` (JSON body of `POST` and `PUT`): `name` (`@NotBlank`), `description`, `protected`, `defaultRole`, `rights` (set of authority strings; objects with `authority` are accepted as well).

## Database model

Table `FW_ROLE`, rights assignment in `FW_ROLE_RIGHTS` (default naming strategy).

| Column            | Description                         |
| ----------------- | ----------------------------------- |
| `name`            | primary key, also the authority     |
| `description`     |                                     |
| `is_protected`    | not changeable or deletable via API |
| `is_default_role` | assigned to new users without roles |
| `is_system_role`  | defined by configuration or code    |

## Output

```json
{
  "name": "ADMIN",
  "description": "Administrator",
  "rights": [
    { "authority": "USER_DELETE", "description": "", "title": "USER_DELETE", "id": "USER_DELETE" },
    { "authority": "TRANSLATION_UPDATE", "description": "", "title": "TRANSLATION_UPDATE", "id": "TRANSLATION_UPDATE" }
  ],
  "protected": true,
  "defaultRole": false,
  "systemRole": true,
  "editable": false,
  "title": "ADMIN",
  "id": "ADMIN"
}
```

`editable` is computed as `!protected`. `title` and `id` both repeat the name (`TitleConvention`).
