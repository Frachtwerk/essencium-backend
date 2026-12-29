<div class="grid cards" markdown>

- [Structure](structure.md)
- [Dependencies](dependencies.md)
- [Components](components/index.md)

</div>

## `essencium-backend`

This library is the main logic of the Essencium Backend project. It is designed to provide a set of common functionalities and base classes that most Spring Boot applications require. This includes core services, utilities, configurations, and general project structure. By using this library, developers can focus more on the application-specific code rather than setting up boilerplate code that most Spring Boot applications need.

![Backend Lib](../assets/images/gitbackendlib.png)

## `essencium-backend-development`

The `essencium-backend-development` module, as part of the Spring Starter project, is a component that facilitates and speeds up the development process. Built upon the `essencium-backend`, it contains example implementations, development-specific configurations, and useful tools to assist developers in quickly setting up and running a Spring Boot application.

![Backend Development](../assets/images/gitbackenddev.png)

## ID-Models

`essencium-backend` provides three base classes for the ID of your entities, in the package `de.frachtwerk.essencium.backend.model`. All of them extend `AbstractBaseModel`. The type of ID you choose can significantly impact the efficiency and scalability of your data model:

### Identity Model

`IdentityIdModel` uses an identity column (`GenerationType.IDENTITY`), so the database creates the ID, often through an auto-incrementing field.

### Sequence Model

`SequenceIdModel` uses the database sequence `hibernate_sequence` (`GenerationType.SEQUENCE`). This model is useful when you want more control over the creation of IDs.

### UUID Model

`UUIDModel` uses Universally Unique Identifiers (`GenerationType.UUID`). UUIDs can be generated independently across different systems and still stay unique.

---

The user entity extends `AbstractBaseUser<ID>` and declares its ID field itself. `essencium-backend-development` uses `Long` IDs with a sequence, `essencium-backend-development-uuid` uses `UUID` IDs.
