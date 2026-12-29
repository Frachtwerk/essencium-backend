# Creating Endpoints

## Custom endpoints

Add endpoints beside the inherited CRUD endpoints as ordinary Spring MVC methods. The field `service` of `AbstractAccessAwareController` is typed as `AbstractEntityService<MODEL, ID, INPUT>`; keep a reference to your own service if you need its specific methods.

```java
@RestController
@RequestMapping("/v1/example")
@ExposesEntity(ExampleEntity.class)
public class ExampleController
    extends DefaultRestController<
        ExampleEntity, ExampleEntityDto, ExampleRepresentation, ExampleSpecification> {

  public ExampleController(ExampleService service) {
    super(service);
  }

  @GetMapping("/{id}/content")
  @Operation(summary = "Get the content of an example entity")
  public String getContent(@PathVariable("id") @NotNull Long id) {
    return service.getById(id).getContent();
  }
}
```

Unlike the inherited endpoints, such a method does not receive the controller's specification, so filters and ownership restrictions are not applied unless you add a `SPEC` parameter yourself. Routes below `/v1/**` require authentication. Routes outside it are public unless you add a rule with an `EndpointAccessCustomizer`, see [Security](../architecture/components/security.md#customizing-the-access-rules).

## Securing endpoints

The inherited endpoints check no rights. To require a right, override the endpoint, repeat the mapping annotation and add `@Secured`:

```java
@Override
@PostMapping
@Secured("EXAMPLE_CREATE")
@ResponseStatus(HttpStatus.CREATED)
public ExampleRepresentation create(@NotNull @Valid @RequestBody ExampleEntityDto input) {
  return super.create(input);
}
```

Role names and rights are both authorities without prefix (`GrantedAuthorityDefaults("")`), so `@Secured("ADMIN")` checks the role `ADMIN`. Method security is enabled for `@Secured`, `@PreAuthorize` and JSR-250 annotations. Rights such as `EXAMPLE_CREATE` must exist; the development application creates them in its `RightInitializer`, see [Initialization](../architecture/components/initialization.md). Rules for restricting access to entities a user owns are described in [Access](../architecture/components/access.md).

`AbstractUserController` follows this pattern for its CRUD endpoints.

## Errors

Throw one of the exceptions in `de.frachtwerk.essencium.backend.model.exception`; `GlobalExceptionHandler` turns them into RFC 9457 problem details (`application/problem+json`):

| Exception                    | Status |
| ---------------------------- | ------ |
| `ResourceNotFoundException`  | 404    |
| `InvalidInputException`      | 400    |
| `ResourceUpdateException`    | 400    |
| `DuplicateResourceException` | 409    |
| `NotAllowedException`        | 403    |

Validation errors of `@Valid` request bodies return 400; the field errors are included as `fieldErrors` if `spring.web.error.include-binding-errors` allows it.

## OpenAPI

Annotate custom endpoints with `@Operation` and, where needed, `@Parameter` and `@ApiResponse`; see [OpenAPI Annotations](../styleguide/openapi.md). Do not set security requirements on Essencium operations: they are derived from the access rules.
