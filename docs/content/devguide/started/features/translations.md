# Translations

Translations are stored in the database and served by `/v1/translations` (see [Translations](../../../architecture/components/translation.md)). `DefaultTranslationInitializer` seeds them on startup from properties files.

The library seeds `default_translation/mailTranslation-{de,en}.properties` (mail subjects, see [Mail](mail.md)); its `translation-{de,en}.properties` are empty, UI translations belong to the frontend.

Applications add their own seed files in `src/main/resources/translation/`. The file name must end in `-xx.properties` with a two-letter lower-case language code, e.g. `myapp-en.properties`, `myapp-de.properties`:

```properties
btn.cancel=Cancel
mail.new-login.subject=New login to Example App
```

- Only keys that don't exist in the database for that locale are inserted. Changing a value in a seed file has no effect on a database that already contains the key; change it through the API instead.
- If a key is new and present both in a library file and an application file, the application's value is used.
- Keys missing from the seed files are not deleted from the database.
