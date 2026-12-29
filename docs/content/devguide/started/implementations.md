# Implementations

The library's base types (`AbstractEntityService`, `BaseRepository`, `BaseModelSpec`, `AbstractRestController`, ...) are generic over the ID type. The development application fixes the ID type once in a few project classes, e.g. `AbstractModel extends SequenceIdModel`, `AbstractRepository<E> extends BaseRepository<E, Long>` and `DefaultAssemblingEntityService`. These classes are not part of `essencium-backend`; copy them from [Project Base Classes](../example/base-classes.md) and change the ID base class (`SequenceIdModel`, `IdentityIdModel` or `UUIDModel`) and the ID type if needed; `essencium-backend-development-uuid` contains the `UUIDModel` variants.

`DefaultAssemblingEntityService` implements the library interface `AssemblingService`, which converts entities into representations through an `AbstractRepresentationAssembler`:

```java
public interface AssemblingService<M extends AbstractBaseModel, OUT> {

  AbstractRepresentationAssembler<M, OUT> getAssembler();

  default OUT toOutput(M entity) {
    return getAssembler().toModel(entity);
  }

  default Page<OUT> toOutput(Page<M> page) {
    if (page == null) {
      return null;
    }
    return page.map(this::toOutput);
  }
}
```

The [Example Project](../example/index.md) builds an entity with controller, service, repository and assembler on top of these classes.
