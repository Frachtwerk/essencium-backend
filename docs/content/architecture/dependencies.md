# Dependencies

The parent POM inherits from `spring-boot-starter-parent` (4.2.1), which manages most versions. Versions of the other libraries are defined as properties in the root `pom.xml`. The library is compiled with `java.version` 21.

## Compile and runtime dependencies of `essencium-backend`

| Dependency                                                           | Used for                                                                                                       |
| -------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- |
| `spring-boot-starter-webmvc`                                         | REST controllers                                                                                               |
| `spring-boot-starter-data-jpa`                                       | entities and repositories                                                                                      |
| `spring-boot-starter-validation`                                     | Bean Validation of DTOs and properties, custom validators (`@StrongPassword`, `@ValidEmail`, `@ValidIpOrCidr`) |
| `spring-boot-starter-security`                                       | filter chain, method security (`@Secured`, `@PreAuthorize`)                                                    |
| `spring-boot-starter-security-oauth2-client`                         | OAuth2 / OpenID Connect login                                                                                  |
| `spring-boot-starter-security-oauth2-resource-server`                | declared, not referenced directly by library code                                                              |
| `spring-boot-starter-data-ldap`, `spring-security-ldap`              | LDAP login (`LdapContextConfig`, `LdapUserContextMapper`)                                                      |
| `spring-boot-starter-actuator`                                       | health and info endpoints, `EssenciumInfoContributor`                                                          |
| `spring-boot-starter-cache`                                          | `@EnableCaching` (`CachingConfig`), `@Cacheable` translation file creators                                       |
| `spring-boot-starter-freemarker`                                     | mail templates (`src/main/resources/templates/*.ftl`)                                                          |
| `spring-boot-starter-aspectj`                                        | `UserTokenInvalidationAspect`                                                                                  |
| `spring-boot-configuration-processor` (optional)                     | metadata for the `@ConfigurationProperties` classes                                                            |
| `org.eclipse.angus:jakarta.mail`                                     | sending mails                                                                                                  |
| `jakarta.servlet-api`                                                | servlet API                                                                                                    |
| `org.apache.httpcomponents.client5:httpclient5`                      | declared, not referenced directly by library code                                                              |
| `io.jsonwebtoken:jjwt-api`, `jjwt-impl` and `jjwt-jackson` (runtime) | creating and verifying JWTs (`JwtTokenService`)                                                                |
| `net.kaczmarzyk:specification-arg-resolver`                          | resolving filter query parameters into JPA `Specification`s, see [Specification](components/specification.md)  |
| `com.nulab-inc:zxcvbn`                                               | password strength estimation for `@StrongPassword`                                                             |
| `net.sf.okapi.lib:okapi-lib-xliff2`                                  | XLIFF import and export of translations                                                                        |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui`                  | OpenAPI document and Swagger UI                                                                                |
| `io.sentry:sentry-spring-boot-4`                                     | error reporting to Sentry, Sentry feedback proxy                                                               |
| `org.hibernate.orm:hibernate-processor`                              | generates the JPA static metamodel (`AbstractBaseUser_`, …)                                                    |
| `org.projectlombok:lombok`                                           | generated getters, setters, builders and constructors                                                          |

## Test dependencies

`spring-boot-starter-test`, `spring-boot-starter-webmvc-test`, `spring-security-test`, `wiremock-spring-boot`, Testcontainers (`testcontainers-junit-jupiter`, `testcontainers-postgresql`) with the PostgreSQL driver and Flyway, and `unboundid-ldapsdk` for an embedded LDAP server. They are test-scoped and not passed on to applications. See [Testing](../devguide/testing.md).

No JDBC driver is included; add the driver for your database, see [Database Setup](../devguide/seeding-database.md).
