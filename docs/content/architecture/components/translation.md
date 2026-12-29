# Translations

Translations are key-value pairs per locale, stored in the database and served to clients, e.g. as JSON for the frontend. Mails use them as well (`mailTranslation-*.properties`).

Classes: `Translation` (entity), `TranslationDto`, `TranslationService`, `TranslationFileService` (import and export), `TranslationController`.

## Initial translations

`DefaultTranslationInitializer` loads on every start:

- the library defaults `classpath:default_translation/translation-de.properties`, `translation-en.properties`, `mailTranslation-de.properties` and `mailTranslation-en.properties`
- all application files matching `classpath:translation/*-<language>.properties` with a two-letter language code, e.g. `src/main/resources/translation/app-en.properties`

The locale is taken from the file name suffix. Only keys that do not exist yet for that locale are inserted, so changes made via the API are kept.

=== "translation/app-en.properties"

    ```properties
    btn.cancel=Cancel
    btn.create=Create
    ```

=== "translation/app-de.properties"

    ```properties
    btn.cancel=Abbrechen
    btn.create=Erstellen
    ```

## Endpoints

`TranslationController` is mapped to `/v1/translations`. It is not registered if `essencium.overrides.translation-controller` is `true`.

| Endpoint                               | Required right       | Description                                                                            |
| -------------------------------------- | -------------------- | -------------------------------------------------------------------------------------- |
| `GET /v1/translations`                 | public               | all translations grouped by key                                                        |
| `GET /v1/translations/{locale}?type=…` | public               | all translations of a locale as file, `type` = `json` (default), `properties`, `xliff` |
| `GET /v1/translations/file?type=…`     | public               | all locales as one file: JSON, ZIP of `.properties` files, or XLIFF                    |
| `GET /v1/translations/locales`         | public               | available locales, each with the language names in all available locales               |
| `POST /v1/translations` (JSON)         | `TRANSLATION_UPDATE` | create or update one translation (`TranslationDto`: `locale`, `key`, `value`)          |
| `POST /v1/translations` (multipart)    | `TRANSLATION_UPDATE` | import a file (`file`, `locale`); `.properties` and `.xliff`/`.xlf` are supported      |
| `PUT /v1/translations/{locale}/{key}`  | `TRANSLATION_UPDATE` | set one value, the request body is the value                                           |
| `PUT /v1/translations/{locale}`        | `TRANSLATION_UPDATE` | set several values, body is a map of keys to values                                    |
| `DELETE /v1/translations/delete/{key}` | `TRANSLATION_DELETE` | delete a key in all locales                                                            |
| `OPTIONS /v1/translations/**`          | –                    | allowed methods                                                                        |

The `GET` endpoints are public because of the default access rule `permit(GET, "/v1/translations/**")` (see [Security](security.md#public-and-protected-endpoints)). To require a login, remove it in an `EndpointAccessCustomizer` with `removePublic`.

## Database model

Table `FW_TRANSLATION` (default naming strategy), primary key `(locale, key)`.

| Column   | Description                        |
| -------- | ---------------------------------- |
| `locale` | e.g. `de`, `en`                    |
| `key`    | translation key, e.g. `btn.cancel` |
| `value`  | text, mapped as `LONGVARCHAR`      |

## Output

`GET /v1/translations`:

```json
{
  "btn.cancel": [
    { "locale": "de", "key": "btn.cancel", "value": "Abbrechen" },
    { "locale": "en", "key": "btn.cancel", "value": "Cancel" }
  ]
}
```
