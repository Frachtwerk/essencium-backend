# Deployment

<div class="grid cards" markdown>

- [Database](database.md): local PostgreSQL with Docker Compose
- [Essencium-Dev](development.md): Docker image and stack of the development application

</div>

An Essencium application is a Spring Boot JAR. Configuration can be passed as environment variables, see [Variables](../configuration/variables.md).

A built frontend can be packaged into the JAR, e.g. in `src/main/resources/public`. Essencium serves the static resource locations under `/**` and falls back to `index.html` for paths that match no file, so client-side routes of a single-page application work.

## Health Check and Info

Spring Boot Actuator is included. Which endpoints are exposed is up to the application; the development application exposes `health` and `info`:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: info, health
```

`/actuator/info` contains `version` (from the property `pom.version`), `upstreamVersion` (Essencium version), `javaVersion`, `serverTime` and `uptime`. The Dockerfile of the development application checks the health endpoint:

```dockerfile
HEALTHCHECK --interval=60s --timeout=30s --start-period=30s --retries=3 CMD curl --fail --silent localhost:8098/actuator/health | grep UP || exit 1
```

## Deploying under a Sub-Path

To serve the application at e.g. `https://example.org/myapp`, set the context path at run time with `SERVER_SERVLET_CONTEXT_PATH=/myapp`. The access rules, the refresh token cookie path and `/oauth2/**` follow the context path; `spring.mvc.servlet.path` is supported as well, see [Security](../../../architecture/components/security.md).

A reverse proxy must forward the prefix unchanged. A frontend packaged into the JAR must be built for the same base path.

Behind a reverse proxy, API token IP restrictions need `app.auth.token.trusted-proxies`, see [API Token IP Whitelist](../features/api-token-ip-whitelist.md#behind-a-reverse-proxy). For a PostgreSQL schema other than `public`, see [Database](../configuration/database.md).
