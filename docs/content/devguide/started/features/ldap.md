# LDAP

With `app.auth.ldap.enabled: true`, `POST /auth/token` checks the credentials against the local user database first and then against LDAP (bind authentication after a user search with the manager account). Login and token handling are described in [Authentication](../../authentication.md).

```yaml
app:
  auth:
    ldap:
      enabled: true
      url: ldap://ldap.example.com:389/dc=example,dc=com
      manager-dn: uid=service,ou=services,ou=users,dc=example,dc=com
      manager-password: changeme
      user-search-base: ou=users
      user-search-filter: (mail={0})
      user-firstname-attr: givenName
      user-lastname-attr: sn
      group-search-base: ou=groups
      group-search-filter: (member={0})
      group-search-subtree: true
      allow-signup: true
      update-role: true
      roles:
        - src: cn=admins,ou=groups,dc=example,dc=com
          dst: ADMIN
        - src: cn=users,ou=groups,dc=example,dc=com
          dst: USER
```

| Property                                   | Default                   | Description                                                                                 |
| ------------------------------------------ | ------------------------- | ------------------------------------------------------------------------------------------- |
| `enabled`                                  | `false`                   | Enables LDAP login.                                                                         |
| `url`                                      | -                         | Server URL including the base DN.                                                           |
| `manager-dn`, `manager-password`           | -                         | Account used for user and group searches.                                                   |
| `user-search-base`, `user-search-filter`   | -                         | Where and how users are searched; `{0}` is the login name.                                  |
| `user-firstname-attr`, `user-lastname-attr` | `notSet`                 | Attributes copied into new users. Without a value, placeholder names are used.              |
| `group-search-base`, `group-search-filter` | -                         | Where and how the user's groups are searched; `{0}` is the user's DN.                       |
| `group-search-subtree`                     | `false`                   | Search groups in the whole subtree of `group-search-base`.                                  |
| `group-role-attribute`                     | `spring.security.ldap.dn` | Group attribute compared with `roles[].src`. The default is the group's DN; e.g. `cn` allows `src: admins`. |
| `roles[].src`, `roles[].dst`               | empty                     | Maps a group to an Essencium role (`dst` is upper-cased).                                   |
| `allow-signup`                             | `false`                   | Create a local user on the first successful LDAP login.                                     |
| `update-role`                              | `false`                   | Replace the roles of an existing user with the mapped roles on every login.                 |
| `default-role`                             | `USER`                    | Passed to Spring's `DefaultLdapAuthoritiesPopulator`, see below.                            |

All properties are below `app.auth.ldap`. For environment variables use e.g. `APP_AUTH_LDAP_MANAGER_PASSWORD` and `APP_AUTH_LDAP_ROLES_0_SRC`.

!!! warning

    - Local users are looked up by e-mail address with the login name. Use a `user-search-filter` on the mail attribute, e.g. `(mail={0})`, otherwise LDAP users are not matched to local users.
    - Users without a matching group get the Essencium role marked `default-role: true` in `essencium.init.roles` (see [Variables](../configuration/variables.md)), not the role named in `app.auth.ldap.default-role`.
    - With `update-role: true`, roles assigned in the application are overwritten on the next login.

The Actuator LDAP health check is disabled in the development application (`management.health.ldap.enabled: false`).
