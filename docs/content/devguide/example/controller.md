# Controller

```java
@RestController
@RequestMapping("/v1/example")
@ExposesEntity(ExampleEntity.class)
@Tag(name = "ExampleController", description = "Example for implementing openAPI")
public class ExampleController
    extends DefaultRestController<
        ExampleEntity, ExampleEntityDto, ExampleRepresentation, ExampleSpecification> {

  public ExampleController(ExampleService service) {
    super(service);
  }
}
```

`DefaultRestController` (see [base classes](base-classes.md)) extends `AbstractAccessAwareController`, which provides these endpoints:

| Method    | Path                 | Description                                                         |
| --------- | -------------------- | ------------------------------------------------------------------- |
| `GET`     | `/v1/example`        | Page of representations, filtered by the specification, `page`, `size`, `sort` |
| `GET`     | `/v1/example/basic`  | Unpaged list of `{ id, name }`, filtered by the specification        |
| `GET`     | `/v1/example/{id}`   | Single representation, `404` if not found                          |
| `POST`    | `/v1/example`        | Create from the DTO, `201`                                          |
| `PUT`     | `/v1/example/{id}`   | Replace from the DTO                                                |
| `PATCH`   | `/v1/example/{id}`   | Update single fields from a JSON object                             |
| `DELETE`  | `/v1/example/{id}`   | Delete, `204`                                                       |
| `OPTIONS` | `/v1/example/**`     | Allowed methods (`getAllowedMethods()`)                             |

`PUT`, `PATCH` and `DELETE` first check that the entity matches the specification (otherwise `404`), so access restrictions applied to the specification also apply to modifications.

The endpoints have no rights checks of their own. Everything below `/v1/**` requires authentication; to require rights, override the methods and annotate them, see [Creating Endpoints](../new-page.md#securing-endpoints). `@ExposesEntity` names the served entity class; it is required when `@RestrictAccessToOwnedEntities` is used on the entity, see [Access](../../architecture/components/access.md).
