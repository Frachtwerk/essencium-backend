# Documentation framework prototypes

Two prototypes for replacing the Nextra docs in `docs/`, built from the same five pages:

| Page                                         | Why it is included                    |
| -------------------------------------------- | ------------------------------------- |
| `index`                                      | cards                                 |
| `architecture/components/security`           | warning callouts, wide tables, code   |
| `devguide/started/configuration` (+ section) | cards, section index, four nav levels |
| `devguide/started/configuration/variables`   | long YAML code blocks                 |
| `devguide/testing`                           | info callout                          |

The content is generated from `docs/pages` by `convert.py` (Callout, Cards, `_meta.js` titles and
absolute links). Links to pages that are not part of the prototype point to the live Nextra site.

```sh
python3 docs-prototypes/convert.py
```

## Zensical

```sh
cd docs-prototypes/zensical
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/zensical serve        # http://localhost:8000/essencium-backend/
.venv/bin/zensical build --clean  # output in site/
```

- Config: `zensical.toml`, navigation is explicit (`nav`).
- Callouts become admonitions (`!!! warning`), cards become grid cards.
- Plain Markdown, no JavaScript toolchain.

## Starlight

```sh
cd docs-prototypes/starlight
pnpm install
pnpm dev     # http://localhost:4321/essencium-backend/
pnpm build   # output in dist/
```

- Config: `astro.config.mjs`, navigation is explicit (`sidebar`).
- Callouts become asides (`:::caution`), cards become `<CardGrid>`/`<LinkCard>` (MDX).
- `sharp` is left out (only needed for raster image optimization). `css-select` and `css-what`
  are overridden because `svgo` (pulled in by Astro) pins vulnerable versions.

## Comparison (2026-12-29)

|                                | Nextra (`docs/`) | Zensical 0.1.8 | Starlight 0.43.4 / Astro 7.5.4 |
| ------------------------------ | ---------------- | -------------- | ------------------------------ |
| Packages                       | 725              | 11 (Python)    | 385                            |
| Known vulnerabilities          | 12               | 0 (pip-audit)  | 0 with overrides, 12 without   |
| Build time (5 pages)           | –                | 0.06 s         | 1.9 s                          |
| Output size                    | –                | 1.2 MB         | 1.6 MB                         |
| Search                         | built in         | built in       | built in (Pagefind)            |
| Components in Markdown         | MDX              | Markdown ext.  | MDX                            |
| Maturity                       | –                | 0.x            | 0.x, widely used               |
