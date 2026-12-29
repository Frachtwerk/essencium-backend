# How to Contribute

## Reporting a bug or requesting a feature

Open an [issue](https://github.com/Frachtwerk/essencium-backend/issues/new/choose) with the bug report or feature request template. For a bug, include the Essencium version and the steps to reproduce it.

Do not report security vulnerabilities in an issue. Use [private vulnerability reporting](https://github.com/Frachtwerk/essencium-backend/security/advisories/new) or send an email to [essencium@frachtwerk.de](mailto:essencium@frachtwerk.de), see [SECURITY.md](https://github.com/Frachtwerk/essencium-backend/blob/main/SECURITY.md).

Issues labeled [`good first issue`](https://github.com/Frachtwerk/essencium-backend/labels/good%20first%20issue) are suitable for a first contribution.

## Submitting a change

1. Fork the repository and create a branch from `main`.
2. Make the change, including tests. The [README](https://github.com/Frachtwerk/essencium-backend#development) describes the local setup and how to run the tests.
3. Run `mvn spotless:apply` and `mvn verify` for the affected modules.
4. Open a pull request against `main`, see [Opening a pull request](pullrequest.md).

## Commit messages

- Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/), e.g. `fix: validate request body of the set-password endpoint`.
- Use the imperative mood and keep the first line at 72 characters or less.
- Reference issues and pull requests after the first line.
- Add `[ci skip]` to the title of commits that only change documentation. GitHub then starts no `push` or `pull_request` workflow for that commit, including the required checks and the documentation build (`docs.yml`). If it is the last commit of a pull request, the required checks stay pending and the pull request cannot be merged until a commit without `[ci skip]` is pushed. A commit on `main` with `[ci skip]` in its message is not deployed to GitHub Pages.

Types used in this repository: `feat`, `fix`, `docs`, `refactor`, `test`, `build`, `ci`, `chore`. Dependabot uses `build(deps)` and `build(deps-dev)`.

```text
fix: validate request body of the set-password endpoint

A missing or empty reset token and a password that violates
@StrongPassword are rejected with 400.

Closes #123
```

```text
docs: update authentication guide [ci skip]
```

## Changelog and migration notes

- Describe every user-facing change in [CHANGELOG.md](https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md), in the section of the current `-SNAPSHOT` version.
- If consuming applications have to change something, for example because a public class, constructor or method signature changed, describe the steps in [MIGRATION.md](https://github.com/Frachtwerk/essencium-backend/blob/main/MIGRATION.md).
- Update the documentation in `docs/content` for new or changed features (see `docs/README.md`).
