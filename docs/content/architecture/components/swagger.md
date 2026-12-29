# OpenAPI and Swagger UI

The library depends on `springdoc-openapi-starter-webmvc-ui`. The OpenAPI document is served at `/v3/api-docs`, Swagger UI at `/swagger-ui/index.html`; both paths are public by default (see [Security](security.md#public-and-protected-endpoints)).

The development applications disable both in `application.yaml` and enable them in the profile `development`:

```yaml
springdoc:
  api-docs:
    enabled: true
  swagger-ui:
    enabled: true
```

With this profile, Swagger UI of the development application is available at <http://localhost:8098/swagger-ui/index.html>.

The application defines the security scheme and the global security requirement, e.g. in the development application:

```java
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    in = SecuritySchemeIn.HEADER)
@OpenAPIDefinition(security = {@SecurityRequirement(name = "bearerAuth")})
public class SpringBootApp { ... }
```

Essencium registers `PublicEndpointsOpenApiCustomizer` (bean `publicEndpointsOpenApiCustomizer` in `EssenciumOpenApiConfig`), which removes or adjusts the security requirement of public endpoints according to the access rules. Do not set security annotations on Essencium operations yourself, see [OpenAPI Security Requirements](security.md#openapi-security-requirements).
