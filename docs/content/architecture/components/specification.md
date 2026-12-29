# JPA Specifications

Filter parameters of list endpoints are translated into JPA `Specification`s by [specification-arg-resolver](https://github.com/tkaczmarzyk/specification-arg-resolver). A specification is declared as an interface annotated with `@Spec`, `@Join`, `@And`, `@Or`, …, and used as a controller method parameter. Essencium registers its own resolver (`AccessAwareSpecArgResolver`, in `SpecificationArgumentsResolverConfig`), which additionally adds the ownership restrictions described in [Access](access.md#entity-filtering).

Unknown sort properties are answered with `400 Bad Request`. Query parameters that no `@Spec` declares are ignored.

## BaseModelSpec

`BaseModelSpec<T extends AbstractBaseModel<ID>, ID>` combines filters for the fields of `AbstractBaseModel`:

| Query parameter | Field       | Operator                   |
| --------------- | ----------- | -------------------------- |
| `ids`           | `id`        | `In`, comma-separated list |
| `createdBy`     | `createdBy` | `EqualIgnoreCase`          |
| `updatedBy`     | `updatedBy` | `EqualIgnoreCase`          |
| `createdAtFrom` | `createdAt` | `GreaterThanOrEqual`       |
| `createdAtTo`   | `createdAt` | `LessThanOrEqual`          |
| `updatedAtFrom` | `updatedAt` | `GreaterThanOrEqual`       |
| `updatedAtTo`   | `updatedAt` | `LessThanOrEqual`          |

Date parameters use the ISO format, e.g. `2021-01-01T00:00:01`.

## BaseUserSpec

`BaseUserSpec<USER extends AbstractBaseUser<ID>, ID>` extends `BaseModelSpec` by:

| Query parameter             | Field                   | Operator                                                                                                        |
| --------------------------- | ----------------------- | --------------------------------------------------------------------------------------------------------------- |
| `roles`                     | `roles.name`            | `In`, comma-separated role names (left join)                                                                    |
| `name`                      | `firstName`, `lastName` | `LikeConcatenated`: words separated by spaces, matched case-insensitively against "first last" and "last first" |
| `email`, `user`, `username` | `email`                 | `LikeIgnoreCase`                                                                                                |

## Own specifications

Extend `BaseModelSpec` (or `BaseUserSpec`) with additional annotated interfaces (compare `ExampleSpecification` in the development application):

```java
@Spec(path = "content", params = "content", spec = LikeIgnoreCase.class)
interface ExampleContentSpec extends BaseModelSpec<ExampleEntity, Long> {}

public interface ExampleSpecification extends ExampleContentSpec {}
```

`GET /v1/example?content=foo&createdAtFrom=2021-01-01T00:00:00` then filters by both parameters.

For conditions that cannot be expressed with annotations, implement `Specification#toPredicate` with the Criteria API and combine it with the resolved specification (`spec.and(...)`). The JPA static metamodel (`User_`, `AbstractBaseUser_`, …) makes such code type-safe.

### Generating the metamodel

Add `hibernate-processor` to the annotation processors of the application (the version is managed by `spring-boot-starter-parent`). If `annotationProcessorPaths` is already declared (e.g. for Lombok), add the path there:

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>org.hibernate.orm</groupId>
        <artifactId>hibernate-processor</artifactId>
        <version>${hibernate.version}</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

The classes are generated to `target/generated-sources/annotations`. In IntelliJ, enable annotation processing (`Settings → Build, Execution, Deployment → Compiler → Annotation Processors`) or let it import the processor path from Maven.
