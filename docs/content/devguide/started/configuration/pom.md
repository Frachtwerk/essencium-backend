## Maven POM Configuration

### Overview

The Project Object Model (POM) file in Maven contains information about the project and various configuration details used by Maven to build the project. It includes details about the project's dependencies, build directories, plugins, goals, etc.

### POM Dependencies

For a project, we recommend using the same Spring-Boot version as the `essencium-backend`:

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>@{spring.version}</version>
</parent>
```

The actual version of `essencium-backend` can be found in our Maven Repository:

```xml
<groupId>de.frachtwerk</groupId>
<artifactId>essencium-backend</artifactId>
<version>@{essencium.version}</version>
```

### ID Models

No separate ID model dependency is needed. `essencium-backend` contains the base classes `UUIDModel`, `SequenceIdModel` and `IdentityIdModel` in `de.frachtwerk.essencium.backend.model`.
