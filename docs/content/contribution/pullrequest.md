# Opening a pull request

Open pull requests against `main`. There is no pull request template; the description should state what changes and why, list the issues it closes (`Closes #123`), and mention anything consuming applications have to do.

If the pull request leaves parts of the original issue open, create issues for them and link them in the description.

## Checklist

- User-relevant changes are listed in [CHANGELOG.md](https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md) under the current `-SNAPSHOT` version.
- Steps consuming projects must take are described in [MIGRATION.md](https://github.com/Frachtwerk/essencium-backend/blob/main/MIGRATION.md). This includes renamed public classes, new constructor parameters and changed method signatures, since all public classes of `essencium-backend` are library API.
- Documentation in `docs/content` is updated.
- `spotless:apply` was run (see [Coding Conventions](../styleguide/styling-conventions.md#formatting)).
- Security changes are covered by tests in the development application, e.g. `EndpointAccessCustomizerTest`.

## Review

At least one reviewer is assigned and should start the review within 24 hours, or hand it to someone else.

## Merge requirements

The ruleset for `main` requires:

- one approving review; new pushes dismiss earlier approvals,
- all review threads resolved,
- a linear history (squash or rebase merge),
- the status checks `unit-tests`, `integration-tests`, `Jacoco Merge Results`, `Test Demo Application`, `Test Demo Application (UUID-based)`, `Analyze (java)`, `CodeQL`, `spotless-check` and `yml-licence-header-check`.

The tests run in `dev.yml`, the formatting and license checks in `licence-check.yml`, the CodeQL analysis (`Analyze (java)`) in `codeql.yml`; `CodeQL` is the code scanning result GitHub reports for it. The documentation build (`build` in `docs.yml`) is not a required check. If the last commit contains `[ci skip]`, these workflows do not run and the required checks stay pending. Only organization admins and the repository roles Maintain and Admin can merge into `main` (ruleset `main-merge`).
