# Access

Access to Essencium endpoints is controlled on three levels:

1. Access rules decide whether a path requires a login at all, see [Security](security.md#public-and-protected-endpoints).
2. Method security (`@Secured`, `@PreAuthorize`) checks roles and rights of the logged-in user.
3. Ownership restrictions limit which entities and which properties a user gets.

Levels 2 and 3 only work for requests that pass through Spring Security, i.e. paths matched by a protected rule.

!!! danger

    On a public path (not matched by any protected rule, or matched by a `permit`
    rule) Spring Security is bypassed completely: a token sent with the request is
    not evaluated, there is no authenticated user, method security such as
    `@Secured` or `@PreAuthorize` cannot grant access, and the ownership filters
    below do not apply. Application endpoints outside `/v1/**` are public unless
    you add a protected rule with an `EndpointAccessCustomizer`.

## Roles and rights

The authorities of a user are the names of their roles plus the rights of these roles, both taken from the JWT. The role prefix is empty (`GrantedAuthorityDefaults("")` in `MethodSecurityConfig`), so roles and rights are checked the same way:

```java
@GetMapping("/{id}")
@Secured({"PROJECT_READ"})
public Project findById(@PathVariable("id") @NotNull final Long id) {
  return projectService.getById(id);
}
```

`MethodSecurityConfig` enables `@Secured`, `@PreAuthorize`/`@PostAuthorize` and JSR-250 annotations. `hasPermission(...)` expressions are evaluated by `DelegatingPermissionEvaluator`.

Since roles and rights are read from the token, changes take effect with the next access token (`POST /auth/renew` reloads the user). `UserTokenInvalidationAspect` deletes the session tokens immediately when a user's roles change or rights are removed from a role (not for saves by the data initializers), so these users have to log in again, see [Token Invalidation](security.md#token-invalidation).

## Property filtering

`@JsonAllowFor` on a field or getter serializes the property only for users who have one of the given roles or rights, or who own the object. Activate it by annotating the serialized type with `@JsonFilter(AccessAwareJsonViewAdvice.FILTER_NAME)`; without the filter the annotation has no effect.

```java
@Entity
@JsonFilter(AccessAwareJsonViewAdvice.FILTER_NAME)
public class Project extends SequenceIdModel {
  private String name;
  private Duration duration;

  @JsonAllowFor(roles = {"ADMIN"}, rights = {"PROJECT_READ_BUDGET"})
  private int budget;

  // [...]
}
```

`name` and `duration` are serialized for everybody, `budget` only for the role `ADMIN` or the right `PROJECT_READ_BUDGET`.

### Owners

If the serialized type implements `Ownable<AUTHUSER, ID>`, properties annotated with `@JsonAllowFor` are also serialized for owners, unless `allowForOwner = false` (default `true`). `isOwnedBy` receives the principal, an `EssenciumUserDetails` built from the token, not the user entity:

```java
@Entity
@JsonFilter(AccessAwareJsonViewAdvice.FILTER_NAME)
public class Project extends SequenceIdModel implements Ownable<EssenciumUserDetails<Long>, Long> {
  private String name;

  @ManyToOne private User projectManager;

  @JsonAllowFor(roles = {"ADMIN"})
  private int budget;

  @Override
  public boolean isOwnedBy(EssenciumUserDetails<Long> user) {
    return user.getUsername().equals(projectManager.getUsername());
  }

  // [...]
}
```

## Entity filtering

`@RestrictAccessToOwnedEntities` and `@OwnershipSpec` restrict a user to the entities they own. The restriction is added to the JPA `Specification` of the request, so it is applied in the database query for lists and single entities.

- `@RestrictAccessToOwnedEntities(roles = ..., rights = ...)` defines for whom the restriction applies: users with one of the given roles or rights. Users without them are not restricted (use `@Secured` to deny access completely).
- `@OwnershipSpec` defines the ownership criterion: `path` (entity attribute), `userAttribute` (attribute of the principal, default `id`), `spec` (default `Equal.class`), `joins`, or a constant via `constVal` (optionally a SpEL expression with `valueInSpEL = true`).

The principal is an `EssenciumUserDetails`, so `userAttribute` can be `id`, `username` (alias `email`), `firstName`, `lastName` or `locale`.

Both annotations can be placed on the controller method, the controller class or the entity class. Method annotations take precedence over class annotations, which take precedence over entity annotations. Annotations on the entity require `@ExposesEntity(Entity.class)` on the controller.

The restriction is only applied to controller methods with a specification parameter: an interface extending `Specification`, annotated with `@Spec` & co. on the parameter or the interface (see [Specification](specification.md)). The method has to use it: `AbstractEntityService#getAllFiltered(spec, pageable)` for lists, `getOne(spec)` or `testAccess(spec)` before single-entity operations (`testAccess` throws `ResourceNotFoundException`, `404`). `AbstractAccessAwareController` does both for all its endpoints, see [Controller](controller.md#abstractaccessawarecontroller).

### Example

Users with `PROJECT_READ_ALL` see all projects, users with `PROJECT_READ_OWN` only those they manage:

```java
@RestController
@RequestMapping("/v1/projects")
@RestrictAccessToOwnedEntities(rights = {"PROJECT_READ_OWN"})
@OwnershipSpec(path = "pm.id", joins = @Join(path = "projectManager", alias = "pm"))
public class ProjectController
    extends AbstractAccessAwareController<
        Project, Long, ProjectInput, ProjectRepresentation, ProjectSpec> {

  public ProjectController(ProjectService service) {
    super(service);
  }

  @Override
  @GetMapping
  @Secured({"PROJECT_READ_ALL", "PROJECT_READ_OWN"})
  public Page<ProjectRepresentation> findAll(
      @Parameter(hidden = true) ProjectSpec specification, @ParameterObject Pageable pageable) {
    return super.findAll(specification, pageable);
  }

  // toRepresentation(Project) and toRepresentation(Page<Project>) omitted
}
```

`ProjectSpec` is an interface extending `BaseModelSpec<Project, Long>`. `userAttribute = "id"` and `spec = Equal.class` are the defaults and therefore omitted. Since the class-level annotations apply to all inherited endpoints, a user with `PROJECT_READ_OWN` also gets `404` on `GET`, `PUT`, `PATCH` and `DELETE /v1/projects/{id}` for projects of other managers. Note that only `findAll` is overridden with `@Secured` here; the other inherited endpoints need their own `@Secured` overrides.

### Combined criteria

`@OwnershipSpec.And` and `@OwnershipSpec.Or` combine several criteria; `@OwnershipSpec.Conjunction` combines `@Or` groups with AND, `@OwnershipSpec.Disjunction` combines `@And` groups with OR:

```java
@OwnershipSpec.Or({
  @OwnershipSpec(path = "createdBy", userAttribute = "username"),
  @OwnershipSpec(path = "pm.id", joins = @Join(path = "projectManager", alias = "pm"))
})
```

A user owns a project if they created it (`createdBy` holds the username) or manage it.

### Reusing the restriction of another controller

`AccessAwareSpecArgResolver#getRestrictionSpec(MethodParameter, NativeWebRequest, List<Specification<Object>>)` computes the restriction for the `Specification` parameter of any controller method, e.g. to allow downloading a file only if the user may read the person it belongs to. The resolver is not a Spring bean; create it with `new AccessAwareSpecArgResolver<>(applicationContext, userService, essenciumJpaProperties)`. The method returns `null` if the restriction does not apply to the current user.
