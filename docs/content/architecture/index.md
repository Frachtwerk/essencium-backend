# Architecture

<div class="grid cards" markdown>

- [Structure](structure.md)
- [Dependencies](dependencies.md)
- [Components](components/index.md)

</div>

## Modules

| Module                               | Content                                                                                                                                                                                                                                |
| ------------------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `essencium-backend`                  | The library: authentication (local, LDAP, OAuth2), JWT session and API tokens, user/role/right management, translations, access rules, base classes for entities, services and controllers. Applications add it as a Maven dependency. |
| `essencium-backend-development`      | Runnable example application with `Long` IDs. Contains a `User` entity, an example entity with controller, service and assembler, and the integration tests against the started application.                                           |
| `essencium-backend-development-uuid` | Runnable example application with `UUID` IDs; user management only, without the example entity.                                                                                                                                        |

Applications load the library beans by component scanning `de.frachtwerk.essencium.backend`, see `SpringBootApp` in the development application:

```java
@SpringBootApplication(scanBasePackages = {"de.frachtwerk.essencium.backend"})
@EntityScan(basePackages = {"de.frachtwerk.essencium.backend"})
@ConfigurationPropertiesScan(basePackages = {"de.frachtwerk.essencium.backend"})
@EnableJpaRepositories(basePackages = {"de.frachtwerk.essencium.backend"})
@EnableAspectJAutoProxy
public class SpringBootApp { ... }
```

## ID models

The package `de.frachtwerk.essencium.backend.model` contains three base classes for entity IDs. All extend `AbstractBaseModel<ID>` (audit fields, see [Model](components/model.md)).

| Class             | ID type | Generation                                                                          |
| ----------------- | ------- | ----------------------------------------------------------------------------------- |
| `IdentityIdModel` | `Long`  | `GenerationType.IDENTITY` (identity column)                                         |
| `SequenceIdModel` | `Long`  | `GenerationType.SEQUENCE` with the sequence `hibernate_sequence`, allocation size 1 |
| `UUIDModel`       | `UUID`  | `GenerationType.UUID`                                                               |

The user entity extends `AbstractBaseUser<ID>` and declares its ID field itself. `essencium-backend-development` uses a `Long` ID with the sequence `hibernate_sequence`, `essencium-backend-development-uuid` a `UUID` ID.
