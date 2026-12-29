# Repository and Specification

## Repository

```java
@Repository
public interface ExampleRepository extends AbstractRepository<ExampleEntity> {}
```

`AbstractRepository<E>` (see [base classes](base-classes.md)) extends `BaseRepository<E, Long>`, which combines `JpaRepository` and `JpaSpecificationExecutor` and implements `exists(Specification)` as a count query.

## Specification

The controller resolves query parameters into a JPA `Specification` with [specification-arg-resolver](https://github.com/tkaczmarzyk/specification-arg-resolver). Each filter is declared as an annotated interface:

```java
@Spec(path = "content", params = "content", spec = LikeIgnoreCase.class)
interface ExampleContentSpec extends ModelSpec<ExampleEntity> {}

public interface ExampleSpecification extends ExampleContentSpec {}
```

`ExampleSpecification` is the `SPEC` type parameter of the controller. Through `ModelSpec` and `BaseModelSpec` it also supports the parameters `ids`, `createdBy`, `updatedBy`, `createdAtFrom`, `createdAtTo`, `updatedAtFrom` and `updatedAtTo`:

```http
GET /v1/example?content=foo&createdAtFrom=2026-01-01T00:00:00&sort=content,asc
```

More filters are added as further `@Spec` interfaces in the `extends` list of `ExampleSpecification`. See [Specification](../../architecture/components/specification.md).
