# Postman Collection

The `postman` directory of the repository contains:

| File                                             | Content                                                                                                                     |
| ------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------- |
| `Essencium Backend.postman_collection.json`      | example requests for the endpoints, grouped into Auth, Users, Rights, Roles, Translations, Misc, Example and SentryFeedback |
| `Essencium Environment.postman_environment.json` | variables `BASE_URL` (`http://localhost:8098`), `TOKEN_ENDPOINT` (`/auth/token`), `ADMIN_USER`, `ADMIN_PASSWORD`            |
| `api-test.postman_collection.json`               | API tests (public, login, authenticated requests) run with newman                                                           |

A pre-request script of the collection checks the global `TOKEN` against `GET /v1/users/me` before each request and, on `401`, logs in with the admin credentials of the environment and stores the new token in `TOKEN`. Import both the collection and the environment into Postman and select the environment; see `postman/README.md`.

`docker/newman/docker-compose.yml` starts the development application image and runs `api-test.postman_collection.json` with `postman/newman` against it once the health check passes. Build and start it with `docker/newman/build_docker_image.sh`, see `docker/newman/README.md`. The script exits unless the repository directory is named `backend`.
