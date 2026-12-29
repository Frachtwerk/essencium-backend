# Main Class

The library's beans, entities, repositories and `@ConfigurationProperties` classes live in `de.frachtwerk.essencium.backend`. Spring only finds them if the main class scans this package. The development application uses (its `info` attribute of `@OpenAPIDefinition` omitted):

```java
@SpringBootApplication(scanBasePackages = {"de.frachtwerk.essencium.backend"})
@EntityScan(basePackages = {"de.frachtwerk.essencium.backend"})
@ConfigurationPropertiesScan(basePackages = {"de.frachtwerk.essencium.backend"})
@EnableJpaRepositories(basePackages = {"de.frachtwerk.essencium.backend"})
@EnableAspectJAutoProxy
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    in = SecuritySchemeIn.HEADER)
@OpenAPIDefinition(
    servers = {@Server(url = "${app.url:localhost:8098}")},
    security = {@SecurityRequirement(name = "bearerAuth")})
public class SpringBootApp {

  public static void main(String[] args) {
    SpringApplication.run(SpringBootApp.class, args);
  }
}
```

`EntityScan` is `org.springframework.boot.persistence.autoconfigure.EntityScan` (Spring Boot 4).

If the application's own classes are in a different package, list both packages in all four annotations, e.g. `scanBasePackages = {"de.frachtwerk.essencium.backend", "com.example.myapp"}`.

The `bearerAuth` security scheme and the global security requirement are what Essencium's OpenAPI customizer works with: it removes the requirement from public operations, see [OpenAPI Security Requirements](../../../architecture/components/security.md#openapi-security-requirements).

## Maven JVM Options

The Essencium repository contains a `.mvn/jvm.config` with the following content. It is needed when google-java-format runs inside the Maven JVM (Essencium uses it through the Spotless plugin), because the formatter accesses internal `jdk.compiler` APIs. Applications that don't run google-java-format in Maven don't need it.

```text
--add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED
```
