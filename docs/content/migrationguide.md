# Migration Guide

The steps required for each version are kept in [MIGRATION.md](https://github.com/Frachtwerk/essencium-backend/blob/main/MIGRATION.md) in the repository, all changes in [CHANGELOG.md](https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md). Both have one section per version, newest first. MIGRATION.md only lists versions that require changes in consuming applications.

To upgrade:

1. Read the MIGRATION.md sections of every version between your current and the target version, in ascending order. Changes marked ⚠️ breaking change ⚠️ in the CHANGELOG can require code changes, also in minor and patch releases.
2. Set the new `essencium-backend` version and, if it changed, the `spring-boot-starter-parent` version used by Essencium (see the root `pom.xml` of the release tag).
3. Apply the migration steps, then build and run your tests.
4. Check database changes against a copy of your production data before deploying. Essencium itself ships no schema migrations; `essencium-backend-development` has Flyway scripts in `src/main/resources/migrations` (enabled in the `postgres` profile).

Only the latest release receives fixes, including security fixes (see [SECURITY.md](https://github.com/Frachtwerk/essencium-backend/blob/main/SECURITY.md)).
