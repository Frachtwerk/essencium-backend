# Getting Started

Requirements: Java 21 or newer and a database with a JDBC driver. The example applications use PostgreSQL or an in-memory H2 database.

## Add the dependency

Use the Spring Boot version that Essencium is built with as parent and add `essencium-backend`. Release `4.1.0` uses Spring Boot `4.2.1`; the latest version is listed on [Maven Central](https://central.sonatype.com/artifact/de.frachtwerk/essencium-backend) and in the [CHANGELOG](https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md). Details: [POM](devguide/started/configuration/pom.md).

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
</parent>

<dependencies>
    <dependency>
        <groupId>de.frachtwerk</groupId>
        <artifactId>essencium-backend</artifactId>
        <version>4.1.0</version>
    </dependency>
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
</dependencies>
```

The library does not include a JDBC driver. The example applications also use H2 and Flyway, see their `pom.xml` and [Database](devguide/started/configuration/database.md).

## Scan the Essencium packages

Essencium's beans, entities, repositories and configuration properties live in `de.frachtwerk.essencium.backend`. List this package next to your own in the main class:

```java
@SpringBootApplication(scanBasePackages = {"com.example.app", "de.frachtwerk.essencium.backend"})
@EntityScan(basePackages = {"com.example.app", "de.frachtwerk.essencium.backend"})
@EnableJpaRepositories(basePackages = {"com.example.app", "de.frachtwerk.essencium.backend"})
@ConfigurationPropertiesScan(basePackages = {"com.example.app", "de.frachtwerk.essencium.backend"})
public class Application {
  public static void main(String[] args) {
    SpringApplication.run(Application.class, args);
  }
}
```

The library does not define an OpenAPI security scheme. The `SpringBootApp` class of `essencium-backend-development` declares `bearerAuth` with `@SecurityScheme` and makes it the global requirement with `@OpenAPIDefinition`; Essencium then removes it from public operations (see [Security](architecture/components/security.md#openapi-security-requirements)). Copy both annotations if your OpenAPI document should show authentication.

## Implement the user model

Essencium does not ship a concrete user entity. The application provides it, together with its repository, service, controller and assembler:

| Class            | Extends                                                            |
| ---------------- | ------------------------------------------------------------------ |
| `User`           | `AbstractBaseUser<ID>`                                             |
| `UserRepository` | `BaseUserRepository<User, ID>`                                     |
| `UserService`    | `AbstractUserService<User, EssenciumUserDetails<ID>, ID, UserDto>` |
| `UserController` | `AbstractUserController<...>`                                      |
| `UserAssembler`  | `AbstractRepresentationAssembler<User, UserRepresentation>`        |

The ID type is `Long` or `UUID`. Copy the classes from `essencium-backend-development` (`Long`) or `essencium-backend-development-uuid` (`UUID`) and adapt them. Details: [User Models](devguide/started/user/index.md) and [Own User](devguide/started/user/ownuser.md).

## Configure the application

The library ships no `application.yaml`. Start from `application.yaml` and the profile files in `essencium-backend-development/src/main/resources`, see [Profiles](devguide/started/configuration/profiles.md). The properties without which the application does not start are listed under [Minimal Configuration](devguide/started/configuration/variables.md#minimal-configuration); in addition, set the datasource and the `mail.*` server settings.

## Next steps

<div class="grid cards" markdown>

- [Getting Started in detail](devguide/started/index.md)
- [Security](architecture/components/security.md)
- [Architecture](architecture/index.md)

</div>
