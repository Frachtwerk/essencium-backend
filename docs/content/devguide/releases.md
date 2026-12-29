# Deployment

This page covers deploying an application built on Essencium. Releasing Essencium itself is described in the [Release Process](../maintainerguide/release-process.md).

## Packaging

Deploy the application as an executable Spring Boot JAR in a Docker container behind a reverse proxy. A frontend can be packaged into the JAR under `src/main/resources/public`: `StaticResourceConfig` serves static resources and falls back to `index.html` for unknown paths, so client-side routing works.

The development application's `Dockerfile` (`essencium-backend-development/Dockerfile`) is a working example: it copies the layers that the release workflow extracted beforehand with `java -Djarmode=tools -jar *.jar extract --layers --destination ./extracted`, runs as a non-root user and defines a health check. `Dockerfile-builder` in the repository root does the Maven build and the extraction in a multi-stage build.

## Health check

With `management.endpoints.web.exposure.include: info, health` the actuator endpoints `/actuator/health` and `/actuator/info` are available. `EssenciumInfoContributor` adds `version` (from the property `pom.version`), `upstreamVersion` (the `Implementation-Version` of the Essencium JAR), `javaVersion`, `serverTime` and `uptime` to `/actuator/info`.

```dockerfile
HEALTHCHECK --interval=60s --timeout=30s --start-period=30s --retries=3 CMD curl --fail --silent localhost:8098/actuator/health | grep UP || exit 1
```

## Deploying under a sub-path

To serve the application at e.g. `https://example.org/myapp`, set the context path at run time:

```bash
SERVER_SERVLET_CONTEXT_PATH=/myapp
```

The access rules, the refresh token cookie path and the token renewal endpoint take the context path and a servlet path (`spring.mvc.servlet.path`) into account. The frontend must be built for the same sub-path.

The reverse proxy must not strip the prefix. Example Traefik label:

```yaml
labels:
  traefik.http.routers.myapp.rule: 'Host(`example.org`) && PathPrefix(`/myapp`)'
```

## PostgreSQL schema

To use a schema other than `public`, add `currentSchema` to the JDBC URL:

```text
jdbc:postgresql://localhost:5432/database?currentSchema=my_schema
```
