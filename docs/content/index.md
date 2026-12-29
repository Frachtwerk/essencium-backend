# Essencium Backend

Essencium Backend is a Spring Boot library by Frachtwerk GmbH. An application adds it as a Maven dependency and gets user, role and right management, authentication (username and password, LDAP, OAuth 2 / OpenID Connect, API tokens), JWT session handling, translations, mail templates, Sentry integration and an OpenAPI description of all endpoints. Updates arrive as new library versions instead of code copied into each project.

It is built on Spring Boot 4.2 and requires Java 21 or newer. It is licensed under the LGPL 3.0 or later. The source is on [GitHub](https://github.com/Frachtwerk/essencium-backend).

<div class="grid cards" markdown>

- [Getting Started](getting-started.md)
- [Architecture](architecture/index.md)
- [Development Guide](devguide/index.md)
- [Migration Guide](migrationguide.md)
- [Contribution](contribution/index.md)
- [FAQ](faq/index.md)

</div>

The repository also contains two runnable example applications that use the library: `essencium-backend-development` with `Long` IDs and `essencium-backend-development-uuid` with `UUID` IDs. A front end is available as [Essencium Frontend](https://github.com/Frachtwerk/essencium-frontend).
