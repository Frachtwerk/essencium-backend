# Creating Components

A new REST resource consists of the classes shown in the [Example Project](example/index.md). With the [project base classes](example/base-classes.md) in place:

1. Entity extending `AbstractModel`, with `@Entity` and a `getTitle()` implementation. See [Model](example/model.md).
2. DTO extending `ModelDto` and representation extending `ModelRepresentation`. See [Model](example/model.md).
3. Repository extending `AbstractRepository<Entity>`. See [Repository](example/repository.md).
4. Specification interface extending `ModelSpec<Entity>`, with one `@Spec` interface per filter parameter. See [Repository](example/repository.md#specification).
5. Assembler extending `AbstractRepresentationAssembler<Entity, Representation>`. See [Assembler](example/assembler.md).
6. Service extending `DefaultAssemblingEntityService<Entity, Dto, Representation>`, implementing `convertDtoToEntity`. See [Service](example/service.md).
7. Controller extending `DefaultRestController<Entity, Dto, Representation, Specification>`, mapped below `/v1/`. See [Controller](example/controller.md) and [Creating Endpoints](new-page.md) for rights checks.
8. Database migration for the new table if Flyway manages the schema. The table name follows `essencium.jpa.*`, e.g. `FW_EXAMPLE_ENTITY`; see [Database Setup](seeding-database.md#schema).
9. Rights for the new resource, if the endpoints check rights, e.g. by overriding `getAdditionalApplicationRights()` in a `DefaultRightInitializer` subclass as the development application does.
10. Tests, see [Testing](testing.md).

All classes must be in a package covered by the application's component, entity and repository scan, see [Getting Started](../getting-started.md#scan-the-essencium-packages).
