# User-ID Models

`essencium-backend` contains three base classes for entities in `de.frachtwerk.essencium.backend.model`. No additional dependency is needed.

| Class             | ID type | Generation                                                     |
| ----------------- | ------- | -------------------------------------------------------------- |
| `SequenceIdModel` | `Long`  | Database sequence `hibernate_sequence` (`allocationSize = 1`)  |
| `IdentityIdModel` | `Long`  | Identity column                                                |
| `UUIDModel`       | `UUID`  | `GenerationType.UUID`                                          |

All three extend `AbstractBaseModel<ID>`, which adds the audit fields `createdBy`, `updatedBy`, `createdAt` and `updatedAt`.

The user entity does not extend one of these classes. It extends `AbstractBaseUser<ID>`, which also extends `AbstractBaseModel<ID>`, and declares the ID field itself, so the ID type and generation of users are chosen independently.

## Own User

The library contains no concrete user entity. Every application implements the user entity, DTO, repository, service, controller, representation and assembler, see [Own User](ownuser.md). `essencium-backend-development` shows this with `Long` IDs, `essencium-backend-development-uuid` with `UUID` IDs.
