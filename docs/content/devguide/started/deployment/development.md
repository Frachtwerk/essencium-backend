# Development Application in Docker

## Prebuilt Image

Each release publishes the development application as `frachtwerk/essencium-backend-demo` (Docker Hub) and `ghcr.io/frachtwerk/essencium-backend-development`, tagged `latest` and with the version; `unstable` is built from `main`. `docker/docker-compose.yaml` starts it with PostgreSQL, pgAdmin and Mailpit:

```bash
cd docker
docker compose up -d
```

| Service              | Address                 | Notes                                                   |
| -------------------- | ----------------------- | ------------------------------------------------------- |
| `app`                | <http://localhost:8098> | Profiles `development, postgres`                        |
| `db` (PostgreSQL 19) | `localhost:5432`        | Database, user and password `essencium`                 |
| `pgadmin`            | <http://localhost:5050> | `devnull@frachtwerk.de` / `essencium`                   |
| `mailpit`            | <http://localhost:8025> | Receives the application's mails (`MAIL_HOST: mailpit`); SMTP is only reachable inside the Compose network |

All ports are bound to `127.0.0.1`. The initial users are those of `essencium.init.users` in the application's `application.yaml`, e.g. `devnull@frachtwerk.de` / `adminAdminAdmin`.

```yaml
services:
  app:
    image: frachtwerk/essencium-backend-demo
    restart: unless-stopped
    environment:
      SPRING_PROFILES_ACTIVE: development, postgres
      APP_URL: localhost:8098
      SPRING_DATASOURCE_URL: jdbc:postgresql://db:5432/essencium
      SPRING_DATASOURCE_USERNAME: essencium
      SPRING_DATASOURCE_PASSWORD: essencium
      MAIL_HOST: mailpit
    ports:
      - "127.0.0.1:8098:8098"

  db:
    image: postgres:19
    restart: unless-stopped
    environment:
      TZ: Europe/Berlin
      POSTGRES_DB: essencium
      POSTGRES_USER: essencium
      POSTGRES_PASSWORD: essencium
    ports:
      - "127.0.0.1:5432:5432"
    volumes:
      - postgres-data:/var/lib/postgresql
```

The file additionally sets resource limits and defines the `pgadmin` and `mailpit` services.

## Building the Image Locally

`docker/build_docker_image.sh` builds the library and the development application, extracts the layered JAR and builds the image `essencium-backend-development`. Run it from the repository root or from `docker/`:

```bash
sh docker/build_docker_image.sh
```

The script runs:

```bash
mvn -f essencium-backend/pom.xml clean install -Dmaven.test.skip=true
mvn -f essencium-backend-development/pom.xml clean package -Dmaven.test.skip=true
cd essencium-backend-development/target && java -Djarmode=tools -jar *.jar extract --layers --destination ./extracted && cd ..
docker build -t essencium-backend-development .
```

To run the local build with the Compose file, change `image:` of the `app` service to `essencium-backend-development`.

The image (`essencium-backend-development/Dockerfile`, also used for release images) is based on `eclipse-temurin:25-jre-alpine-3.23`, runs as an unprivileged user, exposes port `8098` and passes `JAVA_OPTS` to the JVM. The `unstable` image is built with the multi-stage `Dockerfile-builder` in the repository root.
