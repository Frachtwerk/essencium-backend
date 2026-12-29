# Essencium documentation

The documentation is built with [Zensical](https://zensical.org). Pages are Markdown files in
`content/`, the navigation and theme are configured in `zensical.toml`.

## Local development

Requires Python 3.10 or newer.

```bash
cd <repo>/docs
python3 -m venv .venv
.venv/bin/pip install --only-binary :all: --require-hashes -r requirements.txt
.venv/bin/zensical serve
```

Then open http://localhost:8000/essencium-backend/. Changes are picked up automatically.

## Writing pages

- Add the page to `nav` in `zensical.toml`, otherwise it does not appear in the navigation.
  A section page is the `index.md` of its folder.
- Link to other pages with relative paths to the Markdown file, e.g. `[Security](../components/security.md)`.
  The build reports links to pages that do not exist.
- Images go to `content/assets/images/`.
- Notes and warnings: [admonitions](https://zensical.org/docs/authoring/admonitions/) (`!!! info`, `!!! warning`).
- Cards: [grids](https://zensical.org/docs/authoring/grids/) (`<div class="grid cards" markdown>`).

## Building

```bash
.venv/bin/zensical build --clean --strict
```

The site is written to `site/`. `--strict` fails on warnings such as broken links, as in CI.

## Deployment

`.github/workflows/docs.yml` builds the documentation for pull requests and deploys it to GitHub Pages
on pushes to `main`.

## Dependencies

`requirements.in` lists the direct dependency, `requirements.txt` pins all packages with hashes.
Dependabot updates both. To update manually:

```bash
.venv/bin/pip install pip-tools
.venv/bin/pip-compile --generate-hashes --strip-extras --no-header requirements.in
```
