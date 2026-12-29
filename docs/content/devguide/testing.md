# Testing

## Test layout

| Module                          | Directory                  | Runner              | Content                                                                                                                 |
| ------------------------------- | -------------------------- | ------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| `essencium-backend`             | `src/test/java`            | Surefire (`test`)   | Unit tests with JUnit Jupiter, Mockito and AssertJ                                                                            |
| `essencium-backend`             | `src/testIntegration/java` | Failsafe (`verify`) | Integration tests against `IntegrationTestApplication`, with PostgreSQL and Mailpit (Testcontainers), embedded LDAP and WireMock |
| `essencium-backend-development` | `src/test/java`            | Surefire (`test`)   | Tests of the example application, mostly `@SpringBootTest` against the started application                                                         |

Failsafe only picks up classes below the package `de.frachtwerk.essencium.backend.test.integration`. Integration tests extend `AbstractEssenciumIntegrationTest`, which starts the PostgreSQL and Mailpit containers, points `spring.datasource.*` and `mail.host`/`mail.port` at them and activates the profile `test_postgresql`; Docker must be running. Received mails can be checked with the `MailpitClient` from `mailpit()`.

## Running tests

```bash
# library and development application, including the formatting check
mvn -pl essencium-backend,essencium-backend-development -am verify

# unit tests only
mvn -pl essencium-backend test -Dskip.integration.tests

# integration tests only
mvn -pl essencium-backend verify -Dskip.unit.tests

# single test classes
mvn -pl essencium-backend test -Dtest='JwtTokenServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

!!! warning

    `-DskipTests` has no effect: Surefire and Failsafe set `skipTests` explicitly from `skip.unit.tests` and `skip.integration.tests`. Use `-Dskip.unit.tests` and `-Dskip.integration.tests`, or `-Dmaven.test.skip=true` to skip compiling and running all tests.

CI (`dev.yml` for pull requests, `main.yml` for `main`) runs the unit and integration tests of `essencium-backend` as separate jobs and the tests of both development applications.

## Testing against the development application

Security and endpoint behavior is tested in the development application, which starts the full application on a random port:

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SetPasswordTest {

  @LocalServerPort private int port;

  @Autowired private UserRepository userRepository;

  // requests with RestClient against http://localhost:{port}
}
```

Examples: `EndpointAccessCustomizerTest`, `ServletPathEndpointAccessTest`, `OpenApiSecurityTest` and `SetPasswordTest` in `essencium-backend-development/src/test/java`.

The `postman` directory contains a collection for API tests with newman, see [Postman-Collection](../architecture/components/postman.md).
