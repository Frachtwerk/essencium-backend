# Data Initialization

On every start (`ApplicationReadyEvent`), `DataInitializationService` runs the `DataInitializer`s returned by the `DataInitializationConfiguration` bean, sorted by `order()`. The default configuration `DefaultDataInitializationConfiguration` provides:

| Order | Initializer                     | Effect                                                                                    |
| ----- | ------------------------------- | ----------------------------------------------------------------------------------------- |
| 5     | `DataMigrationInitializer`      | migrates the locales `de_DE` → `de` and `en_US` → `en` of translations and users          |
| 10    | `DefaultTranslationInitializer` | inserts missing translation keys, see [Translations](translation.md#initial-translations) |
| 20    | `DefaultRightInitializer`       | synchronizes the rights table with the rights defined in code                             |
| 30    | `DefaultRoleInitializer`        | creates and updates the roles from `essencium.init.roles`                                 |
| 40    | `DefaultUserInitializer`        | creates and updates the users from `essencium.init.users`                                 |

Saves made by initializers do not invalidate session tokens: `UserTokenInvalidationAspect` skips saves with a `DataInitializer` on the call stack whose fully qualified class name contains `initialization`.

## Rights

`DefaultRightInitializer` writes all `BasicApplicationRight`s and `AdditionalApplicationRights` plus the rights from `getAdditionalApplicationRights()` to the database, updates changed descriptions and deletes all other rights (after removing them from roles). Application rights are therefore defined by overriding `getAdditionalApplicationRights()`; rights created any other way are deleted on the next start. An application right with the same authority as a library right fails the start.

`getCombinedRights(Stream<String> methods, String... entities)` creates rights like `EXAMPLE_CREATE`, `EXAMPLE_READ`, … The development application's `RightInitializer` shows the pattern:

```java
@Primary
@Configuration
public class RightInitializer extends DefaultRightInitializer {
  public RightInitializer(RightService rightService, RoleRepository roleRepository) {
    super(rightService, roleRepository);
  }

  @Override
  public Set<Right> getAdditionalApplicationRights() {
    Set<Right> rights = super.getAdditionalApplicationRights();
    rights.add(new Right("READ", ""));
    rights.addAll(
        getCombinedRights(Stream.of("CREATE", "READ", "UPDATE", "DELETE"), "EXAMPLE")
            .collect(Collectors.toSet()));
    return rights;
  }
}
```

## Roles

`DefaultRoleInitializer` creates or updates the roles from `essencium.init.roles` and from `getAdditionalRoles()` and marks them as system roles (roles from `getAdditionalRoles()` only when they are updated, i.e. from the second start on). Existing roles with the same name are overwritten (description, flags, rights). System roles that are no longer defined lose the system and protected flags, so they can be deleted via the API.

```yaml
essencium:
  init:
    roles:
      - name: ADMIN
        description: Administrator
        rights: []
        protected: true
      - name: USER
        description: User
        rights:
          - READ
        protected: true
        default-role: true
```

- An `ADMIN` role (protected) is always added if it is not configured. If no role holds all `BasicApplicationRight`s, they are added to the `ADMIN` role.
- Exactly one role must have `default-role: true`, otherwise the start fails with `IllegalStateException` ("No role is marked as default role" or "More than one role is marked as default role"). The library default `ADMIN` role is not a default role, so every application has to configure one.
- Unknown right names in `rights` are ignored.

Override `getAdditionalRoles()` to define roles in code. The constructor is `DefaultRoleInitializer(EssenciumInitProperties, RoleRepository, RoleService, RightService, AdminRightRoleCache)`; `rightService` and `roleService` are accessible as protected fields:

```java
@Primary
@Configuration
public class RoleInitializer extends DefaultRoleInitializer {
  public RoleInitializer(
      EssenciumInitProperties essenciumInitProperties,
      RoleRepository roleRepository,
      RoleService roleService,
      RightService rightService,
      AdminRightRoleCache adminRightRoleCache) {
    super(essenciumInitProperties, roleRepository, roleService, rightService, adminRightRoleCache);
  }

  @Override
  protected Collection<Role> getAdditionalRoles() {
    return List.of(
        Role.builder()
            .name("USER_2")
            .description("User 2")
            .rights(
                rightService.getAll().stream()
                    .filter(r -> r.getAuthority().startsWith("EXAMPLE_2"))
                    .collect(Collectors.toSet()))
            .build());
  }
}
```

## Users

`DefaultUserInitializer` creates the users from `essencium.init.users`. The library creates no users by default; the development applications configure `devnull@frachtwerk.de` / `adminAdminAdmin` and `devnull_user@frachtwerk.de` / `userUserUser`.

```yaml
essencium:
  init:
    users:
      - first-name: Admin
        last-name: User
        username: devnull@frachtwerk.de
        password: adminAdminAdmin
        roles:
          - ADMIN
          - USER
```

- Required keys: `username` (the email), `first-name`, `last-name`, `roles`. Keys can be written in kebab case or camel case.
- Other keys are set via the public setters of the application's user DTO (`getNewUser()`), e.g. `mobile` in `essencium-backend-development`.
- If a user with this email exists, the configured roles are added to the existing ones and the other keys are patched; `password` is not changed.
- Without `password`, a local user gets a random password and a reset token, and the new-user mail is sent.

## Replacing the initializers

To replace the list of initializers, provide a `@Primary` bean implementing `DataInitializationConfiguration`:

```java
@Configuration
@Primary
public class AppDataInitializationConfig implements DataInitializationConfiguration {
  private final DefaultTranslationInitializer translationInitializer;
  private final DefaultRightInitializer rightInitializer;
  private final DefaultRoleInitializer roleInitializer;
  private final AppUserInitializer userInitializer;

  public AppDataInitializationConfig(
      DefaultTranslationInitializer translationInitializer,
      DefaultRightInitializer rightInitializer,
      DefaultRoleInitializer roleInitializer,
      AppUserInitializer userInitializer) {
    this.translationInitializer = translationInitializer;
    this.rightInitializer = rightInitializer;
    this.roleInitializer = roleInitializer;
    this.userInitializer = userInitializer;
  }

  @Override
  public List<DataInitializer> getInitializers() {
    return List.of(translationInitializer, rightInitializer, roleInitializer, userInitializer);
  }
}
```

`AppUserInitializer` is an own implementation of `DataInitializer`. The list is sorted by `order()`, which defaults to `0`, so a user initializer has to return a value above 30 to run after the roles. If only rights or roles need to change, extending `DefaultRightInitializer` or `DefaultRoleInitializer` as `@Primary` bean (as above) is sufficient; the default configuration then injects the subclass.
