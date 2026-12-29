# Assembler

The assembler converts an entity into its representation. The service exposes it via `AssemblingService.toOutput(...)`, which the controller uses for single entities and pages.

```java
@Component
public class ExampleAssembler
    extends AbstractRepresentationAssembler<ExampleEntity, ExampleRepresentation> {
  @Override
  public @NonNull ExampleRepresentation toModel(@NonNull ExampleEntity entity) {
    return ExampleRepresentation.builder().id(entity.getId()).content(entity.getContent()).build();
  }
}
```

`AbstractRepresentationAssembler<M, OUT>` has a single abstract method, `toModel(M)`. The conversion from DTO to entity is not part of the assembler; it is implemented in the [service](service.md). `@NonNull` is Lombok's annotation and generates a null check.
