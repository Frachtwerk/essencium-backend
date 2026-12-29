# Development Setup

Setting up the repository to work on Essencium itself. To use Essencium in an application, see [Getting Started](../getting-started.md).

Requirements: JDK 21 or later (the POM compiles with `release 21`, CI uses Temurin 25), Maven, Docker for the integration tests. In IntelliJ, install the Lombok and google-java-format plugins.

```bash
# library and development application
mvn -pl essencium-backend,essencium-backend-development -am verify

# run the development application (profiles development, h2; port 8098)
mvn -pl essencium-backend -am install -Dmaven.test.skip=true
mvn -pl essencium-backend-development spring-boot:run
```

The development application starts with the profiles from its `application.yaml` (`development, h2`). Further profiles in `essencium-backend-development/src/main/resources` are `postgres`, `ldap`, `oauth`, `mssql`, `local`, `debug_h2` and `sentry-debug`; see [Profiles](../devguide/started/configuration/profiles.md). Default users are seeded from `essencium.init.users`, e.g. `devnull@frachtwerk.de` / `adminAdminAdmin`.

Formatting: [Coding Conventions](../styleguide/styling-conventions.md). Tests: [Testing](../devguide/testing.md). Commits and pull requests: [How to Contribute](contribute.md), [Opening a pull request](pullrequest.md).
