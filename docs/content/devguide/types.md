# Types and DTOs

Each resource uses separate types for persistence, input and output:

| Type           | Base type                                        | Purpose                                                                 |
| -------------- | ------------------------------------------------ | ----------------------------------------------------------------------- |
| Entity         | `AbstractBaseModel<ID>` via `SequenceIdModel`, `IdentityIdModel` or `UUIDModel` | JPA entity with ID and audit fields                       |
| DTO            | implements `Identifiable<ID>`                    | Request body of `POST` and `PUT`; converted to the entity by the service's `convertDtoToEntity` |
| Representation | any class                                        | Response body; created from the entity by the assembler                 |
| Assembler      | `AbstractRepresentationAssembler<M, OUT>`        | `toModel(entity)` returns the representation                            |
| Specification  | `Specification<M>`, usually via `BaseModelSpec<M, ID>` | Filter query parameters, resolved by specification-arg-resolver   |

`PATCH` takes neither DTO nor representation but a JSON object whose fields are written directly to the entity, see [Service](example/service.md).

If entity and output are the same, use `AbstractAccessAwareController.Default`, which returns entities directly. Concrete classes for all types are on the [Example Project](example/index.md) pages.
