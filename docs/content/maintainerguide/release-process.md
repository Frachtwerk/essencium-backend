# Release Process

## Version Management

Versions have the format `MAJOR.MINOR.PATCH`. Minor and patch releases can also contain changes marked ⚠️ breaking change ⚠️ in `CHANGELOG.md` (e.g. `4.1.0`, `2.0.7`).

All work happens on `main`, which carries the next `-SNAPSHOT` version. There is no develop branch.

## Release Workflow

### 1. Prepare the release

Create a branch `release/X.Y.Z` from `main` and set the version in all modules:

```bash
mvn versions:set -DnewVersion=X.Y.Z -DgenerateBackupPoms=false
```

In the same branch:

- Rename the `-SNAPSHOT` section in `CHANGELOG.md` to `` ## Version `X.Y.Z` `` (the snapshot version can differ, e.g. `4.0.3-SNAPSHOT` became `4.1.0`) and remove empty subsections.
- If `MIGRATION.md` has a section for this release, set its heading to `` ## Version `X.Y.Z` `` as well.

Open a pull request to `main`. CI (`dev.yml`) runs the unit and integration tests and tests both development applications.

### 2. Tag the release

After the merge, tag the commit the pull request created on `main` and push the tag:

```bash
git tag vX.Y.Z <commit>
git push origin vX.Y.Z
```

Push the tag from your own account. Tags created with the `GITHUB_TOKEN` do not trigger workflows. The ruleset `tags-create` allows only organization admins and the repository roles Maintain and Admin to create `v*` tags.

### 3. Release workflow

The tag starts `.github/workflows/release_and_deploy.yml`, which:

- runs the unit and integration tests and a Trivy scan,
- creates the GitHub release, with the release notes taken from the first version section of `CHANGELOG.md` at the tagged commit,
- builds and pushes the demo images `ghcr.io/frachtwerk/essencium-backend-development` and `frachtwerk/essencium-backend-demo` with the tags `latest` and `X.Y.Z`,
- deploys `essencium-backend` to Maven Central (`mvn deploy -pl essencium-backend -Prelease`, signed with GPG).

No manual `mvn deploy` is needed. If the workflow did not start, run it manually via `workflow_dispatch` and select the release **tag** as the ref, not `main`: the workflow derives the version and the release from `github.ref`.

### 4. Next snapshot version

Open a second pull request that sets the next snapshot version (after `4.1.0` it was `4.2.0-SNAPSHOT`) and adds an empty CHANGELOG section for it:

```bash
mvn versions:set -DnewVersion=<next-version>-SNAPSHOT -DgenerateBackupPoms=false
```

## Builds from `main`

Every push to `main` (`main.yml`) runs the tests and publishes the demo images with the tag `unstable`. Changes below `docs/` are deployed to GitHub Pages by `docs.yml`.

## Hotfix Process

Only the latest release is maintained (`SECURITY.md`). Fix the bug on `main` via a regular pull request and release a patch version as described above.

## Changelog Format

`CHANGELOG.md` uses one section per version. The release workflow treats every line containing `## Version ` as a section boundary (the default of `VERSION_DIVIDER`, which is not set as a repository variable), so keep this heading format:

```markdown
## Version `X.Y.Z`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades
```
