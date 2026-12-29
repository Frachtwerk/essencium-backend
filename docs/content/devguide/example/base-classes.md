# Project Base Classes

The library's base types are generic over the ID type. The development application fixes the ID type once in a set of small project classes, so the entity classes only have to name their own types. These classes are not part of `essencium-backend`; copy them into your project. The versions below use `Long` IDs; `essencium-backend-development-uuid` contains the same classes for `UUID` (`UUIDModel`, `Identifiable<UUID>`, `BaseRepository<E, UUID>`).

```java title="model/AbstractModel.java"
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder(toBuilder = true)
@NoArgsConstructor
public abstract class AbstractModel extends SequenceIdModel {}
```

```java title="model/dto/ModelDto.java"
@Data
@AllArgsConstructor
@RequiredArgsConstructor
public abstract class ModelDto implements Identifiable<Long> {

  @Nullable private Long id;
}
```

```java title="model/representation/ModelRepresentation.java"
@Data
@SuperBuilder(toBuilder = true)
@NoArgsConstructor
public abstract class ModelRepresentation {

  private Long id;
}
```

```java title="repository/AbstractRepository.java"
@NoRepositoryBean
public interface AbstractRepository<E extends SequenceIdModel> extends BaseRepository<E, Long> {}
```

```java title="repository/specification/ModelSpec.java"
public interface ModelSpec<T extends SequenceIdModel> extends BaseModelSpec<T, Long> {}
```

`AbstractEntityService` provides CRUD (the `final` methods of `AbstractCrudService`) with pre- and post-processing hooks; `AssemblingService` adds the conversion to the output type via an assembler:

```java title="service/DefaultAssemblingEntityService.java"
public abstract class DefaultAssemblingEntityService<M extends SequenceIdModel, IN, OUT>
    extends AbstractEntityService<M, Long, IN> implements AssemblingService<M, OUT> {

  @Getter private final AbstractRepresentationAssembler<M, OUT> assembler;

  protected DefaultAssemblingEntityService(
      final AbstractRepository<M> repository,
      final AbstractRepresentationAssembler<M, OUT> assembler) {
    super(repository);
    this.assembler = assembler;
  }
}
```

`AbstractAccessAwareController` implements the REST endpoints; the subclass only converts entities to representations:

```java title="controller/DefaultRestController.java"
public class DefaultRestController<
        M extends SequenceIdModel, IN extends Identifiable<Long>, OUT, S extends Specification<M>>
    extends AbstractAccessAwareController<M, Long, IN, OUT, S> {
  private final DefaultAssemblingEntityService<M, IN, OUT> abstractAssemblingEntityService;

  public DefaultRestController(DefaultAssemblingEntityService<M, IN, OUT> service) {
    super(service);
    this.abstractAssemblingEntityService = service;
  }

  @Override
  public OUT toRepresentation(M entity) {
    return abstractAssemblingEntityService.toOutput(entity);
  }

  @Override
  public Page<OUT> toRepresentation(Page<M> page) {
    return abstractAssemblingEntityService.toOutput(page);
  }
}
```

If entities should be returned without a separate representation, extend `AbstractAccessAwareController.Default<M, ID, I, S>` instead.
