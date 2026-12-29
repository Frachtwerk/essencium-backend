# Sentry

`essencium-backend` includes `io.sentry:sentry-spring-boot-4`. Error reporting and tracing are configured with the SDK's own `sentry.*` properties; nothing is sent while `sentry.dsn` is empty. See the [Sentry documentation for Spring Boot](https://docs.sentry.io/platforms/java/guides/spring-boot/) for all options.

```yaml
sentry:
  dsn: https://<key>@sentry.example.com/<project-id>
  environment: production
  release: '@project.version@'
  traces-sample-rate: 0.1
  in-app-includes: de.frachtwerk.
```

`release: '@project.version@'` only works if Maven resource filtering is active for the file, as with `spring-boot-starter-parent`. Errors while sending mails are reported to Sentry as well.

## Essencium Properties

Essencium additionally reads `sentry.api-url`, `sentry.organization`, `sentry.project` and `sentry.token`. They are not used to send feedback; `SentryProxyController` only logs a warning at startup if one of them is missing.

## User Feedback

`POST /sentry/feedback` is public and forwards user feedback through the SDK (`Sentry.feedback()`), so it needs a configured DSN. The body is Sentry's `io.sentry.protocol.Feedback`:

```json
{
  "message": "The page did not load",
  "contactEmail": "jane@example.com",
  "name": "Jane Doe",
  "associatedEventId": "c3e0aefba2cd43c1b4570f96d14e14dc"
}
```

`associatedEventId` is the ID of the Sentry event the feedback refers to. The old format (`eventId`, `name`, `email`, `comments`) is still accepted at `POST /sentry/legacy-feedback`, which is deprecated for removal.

![Sentry feedback in the Sentry UI](../../../assets/images/sentryfeedback.png)

Set `essencium.overrides.sentry-proxy-controller: true` to remove the `/sentry` endpoints.
