# Model, DTO and Representation

## Entity

```java
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
public class ExampleEntity extends AbstractModel {

  private String content;

  @Override
  public String getTitle() {
    return content;
  }
}
```

`AbstractModel` (see [base classes](base-classes.md)) extends `SequenceIdModel`, which provides the `id` and the audit fields `createdBy`, `createdAt`, `updatedBy` and `updatedAt` from `AbstractBaseModel`. Every entity must implement `getTitle()` (`TitleConvention`); `GET /v1/example/basic` returns `{ "id": ..., "name": <title> }` per entity and skips entities whose title is `null`.

The table is `FW_EXAMPLE_ENTITY` (see [table naming](../seeding-database.md#schema)).

## DTO

The input type for `POST` and `PUT`:

```java
@EqualsAndHashCode(callSuper = true)
@Data
public class ExampleEntityDto extends ModelDto {

  private String content;
}
```

The controller's input type must implement `Identifiable<ID>`, which `ModelDto` does. On `POST`, the controller sets the ID to `null` before calling the service. Add Bean Validation annotations to the fields as needed; the controller validates the request body with `@Valid`.

## Representation

The output type of all endpoints except `/basic`:

```java
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
public class ExampleRepresentation extends ModelRepresentation {

  private String content;
}
```

The representation decouples the API from the entity: fields that are not copied by the [assembler](assembler.md) are not exposed.
