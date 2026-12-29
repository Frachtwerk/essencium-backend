# Maven POM Configuration

Use the Spring Boot version that `essencium-backend` is built with as parent. Essencium 4.1.0 is built with Spring Boot 4.2.1 and Java 21; Spring Boot upgrades are listed under "Dependency Upgrades" in the [CHANGELOG](https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md).

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
</parent>
```

`essencium-backend` is published to Maven Central:

```xml
<dependency>
    <groupId>de.frachtwerk</groupId>
    <artifactId>essencium-backend</artifactId>
    <version>4.1.0</version>
</dependency>
```

The library brings Spring Web MVC, Security (including LDAP, OAuth2 client and resource server), Data JPA, Validation, Cache, AspectJ, FreeMarker, Actuator, springdoc-openapi and the Sentry SDK. It does not include a JDBC driver, see [Database](database.md).

## ID Models

No separate ID model dependency is needed. `essencium-backend` contains the base classes `UUIDModel`, `SequenceIdModel` and `IdentityIdModel` in `de.frachtwerk.essencium.backend.model`, see [User Models](../user/index.md).
