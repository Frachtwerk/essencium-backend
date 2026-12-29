# Controller

The package `de.frachtwerk.essencium.backend.controller` contains abstract base controllers for CRUD endpoints. They delegate to an `AbstractEntityService<MODEL, ID, INPUT>`, which is passed to the constructor.

!!! warning

    The base controllers declare no `@Secured` or other method security. Whether an
    endpoint requires a login is decided only by the [access rules](security.md#public-and-protected-endpoints):
    paths under `/v1/**` require authentication, everything else is public by
    default. Override the methods in your controller to add `@Secured`, as
    `AbstractUserController` does.

## AbstractRestController

`AbstractRestController<IN, ID extends Serializable, OUT extends AbstractBaseModel<ID>>` returns the entities themselves.

| Method                                     | Endpoint       | Description                                                            |
| ------------------------------------------ | -------------- | ---------------------------------------------------------------------- |
| `findAllBasic()`                           | `GET /basic`   | all entities as `BasicRepresentation` (`id`, `name` from `getTitle()`) |
| `findById(ID id)`                          | `GET /{id}`    | one entity                                                             |
| `create(IN input)`                         | `POST`         | creates an entity, `201 Created`                                       |
| `updateObject(ID id, IN input)`            | `PUT /{id}`    | replaces an entity                                                     |
| `patch(ID id, Map<String, Object> fields)` | `PATCH /{id}`  | updates single fields                                                  |
| `delete(ID id)`                            | `DELETE /{id}` | deletes an entity, `204 No Content`                                    |
| `collectionOptions()`                      | `OPTIONS /**`  | `Allow` header from `getAllowedMethods()`                              |

`AbstractRestController` has no `GET` collection endpoint. The subclasses add one:

- `AbstractDefaultRestController`: `findAll(Pageable)` on `GET`, returns `Page<OUT>` (query parameters `page`, `size`, `sort`)
- `AbstractDefaultUnpagedRestController`: `findAll()` on `GET`, returns `List<OUT>`

## AbstractAccessAwareController

`AbstractAccessAwareController<MODEL extends AbstractBaseModel<ID>, ID extends Serializable, INPUT extends Identifiable<ID>, REPRESENTATION, SPEC extends Specification<MODEL>>` additionally supports filtering and access restrictions:

- All endpoints except `POST` and `OPTIONS` resolve a `SPEC` parameter from the query parameters (see [Specification](specification.md)); for `/{id}` it also contains the ID. `GET` and `GET /basic` filter with it, `GET /{id}` loads the entity with `service.getOne(spec)`, `PUT`, `PATCH` and `DELETE` check with `service.testAccess(spec)` that the entity matches. Otherwise the response is `404 Not Found`.
- `@RestrictAccessToOwnedEntities` and `@OwnershipSpec` on the controller, a method or the entity add an ownership restriction to `SPEC`, see [Access](access.md#entity-filtering).
- `POST` sets the ID of the input to `null`, so a client cannot overwrite an existing entity.
- Responses are converted with the abstract methods `toRepresentation(MODEL)` and `toRepresentation(Page<MODEL>)`. `AbstractAccessAwareController.Default<M, ID, I, S>` returns the entities unchanged.

| Method                                                 | Endpoint       | Returns                     |
| ------------------------------------------------------ | -------------- | --------------------------- |
| `findAll(SPEC specification, Pageable pageable)`       | `GET`          | `Page<REPRESENTATION>`      |
| `findAll(SPEC specification)`                          | `GET /basic`   | `List<BasicRepresentation>` |
| `findById(SPEC spec)`                                  | `GET /{id}`    | `REPRESENTATION`            |
| `create(INPUT input)`                                  | `POST`         | `REPRESENTATION`, `201`     |
| `update(ID id, INPUT input, SPEC spec)`                | `PUT /{id}`    | `REPRESENTATION`            |
| `update(ID id, Map<String, Object> fields, SPEC spec)` | `PATCH /{id}`  | `REPRESENTATION`            |
| `delete(ID id, SPEC spec)`                             | `DELETE /{id}` | `204`                       |
| `collectionOptions()`                                  | `OPTIONS /**`  | `Allow` header              |

`ExampleController` in `essencium-backend-development` is a complete example: it extends `AbstractAccessAwareController` via `DefaultRestController` and converts entities with an assembler (`AbstractRepresentationAssembler`).

## Services

`AbstractEntityService<OUT extends AbstractBaseModel<ID>, ID, IN>` (based on `AbstractCrudService`) implements the CRUD operations. Subclasses implement `convertDtoToEntity(E dto, Optional<OUT> currentEntityOpt)` and can override the hooks `createPreProcessing`, `createPostProcessing`, `updatePreProcessing`, `updatePostProcessing`, `patchPreProcessing`, `patchPostProcessing`, `deletePreProcessing`, `deletePostProcessing`, `getAllPreProcessing`, `getAllPostProcessing`, `getByIdPreProcessing`, `getByIdPostProcessing`, `specificationPreProcessing` and `postProcessing`.

- `update` fails with `ResourceUpdateException` if the ID of the entity converted from the DTO does not match the path ID; `createdBy` and `createdAt` are taken from the stored entity.
- `patch` writes the fields by reflection and ignores the fields returned by `getPatchProtectedFieldNames()`: `id`, `createdBy`, `createdAt`, `updatedBy`, `updatedAt` (for users also `source` and `passwordResetToken`).
