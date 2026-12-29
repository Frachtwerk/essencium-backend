# Mail

Essencium sends four mails through SMTP: the new-user mail (when a user is created without a password), the password reset mail, a notification on every login, and the contact form mail (`POST /v1/contact`). Templates are FreeMarker files, subjects are translation keys.

## Configuration

All sections below are expected; without them the application fails at startup or when a mail is sent. Copy them from the development application's `application.yaml`.

```yaml
mail:
  host: smtp.example.com
  port: 587
  username: noreply@example.com
  password: changeme
  smtp:
    auth: true
    start-tls: true
  default-sender:
    name: Example App
    address: noreply@example.com
  branding:
    logo: https://example.com/logo.png
    name: Example App
    url: https://app.example.com/
    primary-color: "#00b5d6"
    text-color: "#ffffff"
  new-user-mail:
    subject-key: mail.new-user.subject
    template: NewUserMessage.ftl
    reset-link: set-password?token=
  reset-token-mail:
    subject-key: mail.reset-token.subject
    template: ResetTokenMessage.ftl
    reset-link: set-password?token=
  new-login-mail:
    subject-key: mail.new-login.subject
    template: NewLoginMessage.ftl
  contact-mail:
    subject-prefix-key: mail.contact.subject.prefix
    recipients:
      - support@example.com
    template: ContactMessage.ftl
    locale: de
```

| Property                                                     | Default | Description                                                                                                        |
| ------------------------------------------------------------ | ------- | ------------------------------------------------------------------------------------------------------------------ |
| `mail.enabled`                                               | `true`  | `false` disables sending; mails are only logged.                                                                   |
| `mail.host`, `mail.port`, `mail.username`, `mail.password`   | -       | SMTP connection.                                                                                                   |
| `mail.smtp.auth`, `mail.smtp.start-tls`                      | -       | Set as `mail.smtp.auth` and `mail.smtp.starttls.enable` on the `JavaMailSender`.                                   |
| `mail.default-sender.name`, `.address`                       | -       | `From` of all mails.                                                                                               |
| `mail.debug-receiver.active`, `.address`                     | `false` | If active, every mail is sent to this address instead of the real recipients.                                      |
| `mail.branding.*`                                            | -       | Values available in the templates. `url` is the base of the links in the new-user and reset mails; a trailing `/` is added if missing. |
| `mail.<type>.enabled`                                        | `true`  | Switch per mail type (`new-user-mail`, `reset-token-mail`, `new-login-mail`, `contact-mail`).                      |
| `mail.<type>.template`                                       | -       | Template name below the classpath directory `templates/`.                                                          |
| `mail.<type>.subject-key`                                    | -       | Translation key of the subject (contact mail: `subject-prefix-key`).                                               |
| `mail.new-user-mail.reset-link`, `mail.reset-token-mail.reset-link` | - | Appended to `mail.branding.url`; the reset token is passed to the template separately.                          |
| `mail.contact-mail.recipients`                               | -       | Recipients of contact form mails. The sender of the form is set as `Reply-To`.                                     |
| `mail.contact-mail.locale`                                   | -       | Locale of template and subject of the contact mail.                                                                |

!!! warning

    The links in the new-user and reset mails are built from `mail.branding.url`, not from `app.url`. Point it to the frontend that serves the `set-password` page.

## Templates

Templates are loaded from the classpath directory `/templates` with FreeMarker's locale lookup: `NewUserMessage.ftl` resolves to `NewUserMessage_de.ftl` for a German user. The library contains `_de` and `_en` variants of `NewUserMessage`, `ResetTokenMessage`, `NewLoginMessage` and `ContactMessage`, plus `Header.ftl` and `Footer.ftl`. The new-user, reset and login mails use the user's locale. There are no variants without a locale suffix, so for users with another language the template is not found and the mail is not sent (the error is logged).

To use your own templates, put them into `src/main/resources/templates` of the application and reference their names in `mail.<type>.template`. The data model is:

| Mail                     | Variables                                                                         |
| ------------------------ | --------------------------------------------------------------------------------- |
| New user, password reset | `mailBranding`, `userMailAddress`, `resetLink`, `resetToken`, `subject`          |
| New login                | `mailBranding`, `email`, `subject`, `tokenRepresentation`                         |
| Contact                  | `mailBranding`, `contactRequest`                                                  |

## Subjects

Subjects are resolved through the translation table. The library seeds `mail.new-user.subject` (`{0}` is replaced by `mail.branding.name`), `mail.reset-token.subject` and `mail.contact.subject.prefix` for `de` and `en`. `mail.new-login.subject` is not seeded; without a translation the subject is `New Login`. Add or override keys with [application translation files](translations.md).

Sending errors are logged and reported to Sentry; they don't fail the request.
