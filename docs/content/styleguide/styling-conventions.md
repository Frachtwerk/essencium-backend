# Coding Conventions

## Formatting

Java sources in `src/main/java`, `src/test/java` and `src/testIntegration/java` are formatted with [google-java-format](https://github.com/google/google-java-format) via [Spotless](https://github.com/diffplug/spotless):

```bash
mvn spotless:apply   # format
mvn spotless:check   # check, also runs in mvn verify
```

Run it from the repository root or with `-pl` for every module you changed, including both development applications.

Pull requests fail the required check `spotless-check` (`licence-check.yml`) on unformatted code. Do not format by hand; whatever `spotless:apply` produces is the convention. `mvn spotless:install-git-pre-push-hook` installs a Git hook that runs the check before each push.

The Spotless configuration in the root `pom.xml` also:

- rejects wildcard imports, including static ones (`forbidWildcardImports`),
- removes unused imports (`removeUnusedImports`),
- sorts imports (`importOrder`).

## License headers

Every Java file starts with the LGPL header from `license-header.txt`; `spotless:apply` adds it to files that lack it.

Every `.yml` and `.yaml` file (except `pnpm-lock.yaml`, outside `target`) must start with the same header as a comment. The first line must be exactly

```yaml
# Copyright (C) 2026 Frachtwerk GmbH, Leopoldstraße 7C, 76133 Karlsruhe.
```

This is the required check `yml-licence-header-check`. Copy the header from an existing YAML file.

## Exceptions

Throw the exceptions from `de.frachtwerk.essencium.backend.model.exception`. `GlobalExceptionHandler` maps them to RFC 9457 `ProblemDetail` responses (`application/problem+json`):

| Exception                    | Status |
| ---------------------------- | ------ |
| `ResourceNotFoundException`  | 404    |
| `InvalidInputException`      | 400    |
| `ResourceUpdateException`    | 400    |
| `DuplicateResourceException` | 409    |
| `NotAllowedException`        | 403    |
| `TokenInvalidationException` | 500    |
| `TranslationFileException`   | 500    |

These exceptions carry no `@ResponseStatus`; the status comes from the handler. Application exceptions may declare `@ResponseStatus`, which `FallbackExceptionHandler` honours. Custom error codes for the `type` field implement `ProblemErrorCode`, see `ErrorCode` for the built-in codes. Details are in the `4.0.0` section of [MIGRATION.md](https://github.com/Frachtwerk/essencium-backend/blob/main/MIGRATION.md).

## Queries

Repository queries use JPQL with positional or named parameters, e.g. in `SessionTokenRepository`:

```java
@Query("SELECT t FROM SessionToken t WHERE t.id IN ?1")
```

Filtering for list endpoints uses JPA specifications (`repository.specification`), see [Specification](../architecture/components/specification.md).
