# Service

```java
@Service
public class ExampleService
    extends DefaultAssemblingEntityService<ExampleEntity, ExampleEntityDto, ExampleRepresentation> {

  protected ExampleService(@NotNull ExampleRepository repository, ExampleAssembler assembler) {
    super(repository, assembler);
  }

  @Override
  protected @NotNull <E extends ExampleEntityDto> ExampleEntity convertDtoToEntity(
      @NotNull E entity, Optional<ExampleEntity> currentEntityOpt) {
    return ExampleEntity.builder().id(entity.getId()).content(entity.getContent()).build();
  }
}
```

`DefaultAssemblingEntityService` (see [base classes](base-classes.md)) extends `AbstractEntityService<M, Long, IN>`. The only abstract method is `convertDtoToEntity(dto, currentEntityOpt)`:

- On create, `currentEntityOpt` is empty.
- On update (`PUT`), it contains the stored entity. The returned entity must carry the ID from the path, otherwise the update fails with `ResourceUpdateException`. `createdBy` and `createdAt` are copied from the stored entity.

`PATCH` does not use the DTO: the fields of the JSON body are written to a clone of the stored entity by reflection, with string values converted to the field type. `id` and the audit fields are ignored; override `getPatchProtectedFieldNames()` to protect further fields.

For custom logic, override the hooks of `AbstractEntityService`, e.g. `createPreProcessing`, `updatePostProcessing`, `deletePreProcessing`, `getAllPreProcessing` or `postProcessing` (applied to every returned entity). The public CRUD methods (`getAll`, `getById`, `create`, `update`, `patch`, `deleteById`, ...) are `final`.
