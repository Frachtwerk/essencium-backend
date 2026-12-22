# Release Process

## Version Management

The Essencium Backend follows Semantic Versioning (SemVer) with the format `MAJOR.MINOR.PATCH`:

- **MAJOR**: Breaking API changes
- **MINOR**: New functionality in a backward-compatible manner
- **PATCH**: Backward-compatible bug fixes

All work happens on `main`, which carries the next `-SNAPSHOT` version. There is no develop branch.

## Release Workflow

### 1. Prepare the release

Create a branch `release/X.Y.Z` from `main` and set the version in all modules:

```bash
mvn versions:set -DnewVersion=X.Y.Z -DgenerateBackupPoms=false
```

In the same branch:

- Rename the `` ## Version `X.Y.Z-SNAPSHOT` `` section in `CHANGELOG.md` to `` ## Version `X.Y.Z` `` and remove empty subsections.
- Do the same in `MIGRATION.md` if the release requires changes in consuming projects.

Open a pull request to `main`. CI (`dev.yml`) runs the unit and integration tests and tests both development applications.

### 2. Tag the release

After the merge, tag the merge commit on `main` and push the tag:

```bash
git tag vX.Y.Z <merge-commit>
git push origin vX.Y.Z
```

Push the tag from your own account. Tags created with the `GITHUB_TOKEN` do not trigger workflows.

### 3. Release workflow

The tag starts `.github/workflows/release_and_deploy.yml`, which:

- runs the unit and integration tests and a Trivy scan,
- creates the GitHub release, with the release notes taken from the matching `CHANGELOG.md` section,
- builds and pushes the demo images `ghcr.io/frachtwerk/essencium-backend-development` and `frachtwerk/essencium-backend-demo` with the tags `latest` and `X.Y.Z`,
- deploys `essencium-backend` to Maven Central (`mvn deploy -pl essencium-backend -Prelease`, signed with GPG).

No manual `mvn deploy` is needed. If the workflow did not start, run it manually via `workflow_dispatch` and select the release **tag** as the ref, not `main`: the workflow derives the version and the release from `github.ref`.

### 4. Next snapshot version

Open a second pull request that sets the next snapshot version and adds an empty CHANGELOG section for it:

```bash
mvn versions:set -DnewVersion=X.Y.(Z+1)-SNAPSHOT -DgenerateBackupPoms=false
```

## Hotfix Process

For critical bugs in a released version:

1. Fix the issue on `main` via a regular pull request.
2. Release a patch version as described above.

## Changelog Format

`CHANGELOG.md` uses one section per version. The release workflow splits the file at the line prefix `## Version ` (repository variable `VERSION_DIVIDER`), so keep this heading format:

```markdown
## Version `X.Y.Z`

### 🌟 Features

### 🐞 Bug Fixes

### 🔨 Dependency Upgrades
```
