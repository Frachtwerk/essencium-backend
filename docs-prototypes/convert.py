#!/usr/bin/env python3
"""Convert a selection of Nextra pages (docs/pages) into Zensical and Starlight content.

Prototype only: it handles what the current docs use (Callout, Cards, _meta.js titles,
absolute links). Links to pages outside the selection point to the live Nextra site.

Usage: python3 docs-prototypes/convert.py
"""

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SRC = ROOT.parent / "docs" / "pages"
ZENSICAL = ROOT / "zensical" / "docs"
STARLIGHT = ROOT / "starlight" / "src" / "content" / "docs"
BASE = "/essencium-backend"
LIVE_SITE = "https://frachtwerk.github.io/essencium-backend"

# Nextra source -> (target slug, title). A slug ending in "index" is a section page.
PAGES = {
    "index.mdx": ("index", "Introduction"),
    "architecture/components/security.mdx": ("architecture/components/security", "Security"),
    "devguide/started/configuration.mdx": ("devguide/started/configuration/index", "Configuration"),
    "devguide/started/configuration/variables.mdx": (
        "devguide/started/configuration/variables",
        "Variables",
    ),
    "devguide/testing.mdx": ("devguide/testing", "Testing"),
}

# Nextra route (without leading slash) -> target slug
ROUTES = {src.removesuffix(".mdx").removesuffix("index").rstrip("/"): slug for src, (slug, _) in PAGES.items()}

ZENSICAL_ADMONITION = {"info": "info", "warning": "warning", "error": "danger", "default": "note"}
STARLIGHT_ASIDE = {"info": "note", "warning": "caution", "error": "danger", "default": "tip"}

CALLOUT_RE = re.compile(r'<Callout(?:\s+type="(\w+)")?\s*>\s*\n(.*?)\n\s*</Callout>', re.S)
CARDS_RE = re.compile(r"<Cards>(.*?)</Cards>", re.S)
CARD_RE = re.compile(r'<Cards\.Card\b.*?title="([^"]+)"\s+href="([^"]+)"\s*/>', re.S)
LINK_RE = re.compile(r"\]\((/[^)\s#]*)(#[^)\s]*)?\)")
IMPORT_RE = re.compile(r"^import .* from ['\"].*['\"]\n", re.M)


def resolve(route: str, page_route: str) -> str:
    """Make a Nextra href absolute (without leading slash)."""
    if route.startswith("/"):
        return route.strip("/")
    base = page_route.rsplit("/", 1)[0] if "/" in page_route else ""
    # Nextra resolves relative hrefs against the page URL, which has no trailing slash
    return f"{base}/{route}".strip("/")


def zensical_link(target_route: str, own_slug: str) -> str:
    slug = ROUTES.get(target_route)
    if slug is None:
        return f"{LIVE_SITE}/{target_route}"
    own_dir = Path(own_slug).parent
    return Path(slug + ".md").relative_to(own_dir, walk_up=True).as_posix()


def starlight_link(target_route: str) -> str:
    slug = ROUTES.get(target_route)
    if slug is None:
        return f"{LIVE_SITE}/{target_route}"
    path = slug.removesuffix("index").rstrip("/")
    return f"{BASE}/{path}/" if path else f"{BASE}/"


def strip_title(body: str, title: str) -> str:
    """Drop a leading heading that only repeats the page title."""
    m = re.match(r"\s*#{1,2} (.+)\n", body)
    if m and m.group(1).strip().lower() == title.lower():
        return body[m.end():]
    return body


def to_zensical(body: str, slug: str, page_route: str, title: str) -> str:
    def callout(m: re.Match) -> str:
        kind = ZENSICAL_ADMONITION.get(m.group(1) or "default", "note")
        text = "\n".join("    " + line.strip() if line.strip() else "" for line in m.group(2).splitlines())
        return f"!!! {kind}\n\n{text}"

    def cards(m: re.Match) -> str:
        items = [
            f"- [{t}]({zensical_link(resolve(h, page_route), slug)})" for t, h in CARD_RE.findall(m.group(1))
        ]
        return '<div class="grid cards" markdown>\n\n' + "\n".join(items) + "\n\n</div>"

    body = CALLOUT_RE.sub(callout, body)
    body = CARDS_RE.sub(cards, body)
    body = LINK_RE.sub(lambda m: f"]({zensical_link(m.group(1).strip('/'), slug)}{m.group(2) or ''})", body)
    return f"# {title}\n\n{body.lstrip()}"


def to_starlight(body: str, page_route: str, title: str) -> tuple[str, bool]:
    uses_components = False

    def callout(m: re.Match) -> str:
        kind = STARLIGHT_ASIDE.get(m.group(1) or "default", "tip")
        text = "\n".join(line.strip() for line in m.group(2).splitlines())
        return f":::{kind}\n{text}\n:::"

    def cards(m: re.Match) -> str:
        nonlocal uses_components
        uses_components = True
        items = [
            f'  <LinkCard title="{t}" href="{starlight_link(resolve(h, page_route))}" />'
            for t, h in CARD_RE.findall(m.group(1))
        ]
        return "<CardGrid>\n" + "\n".join(items) + "\n</CardGrid>"

    body = CALLOUT_RE.sub(callout, body)
    body = CARDS_RE.sub(cards, body)
    body = LINK_RE.sub(lambda m: f"]({starlight_link(m.group(1).strip('/'))}{m.group(2) or ''})", body)
    header = f"---\ntitle: {title}\n---\n\n"
    if uses_components:
        header += "import { CardGrid, LinkCard } from '@astrojs/starlight/components';\n\n"
    return header + body.lstrip(), uses_components


def main() -> None:
    for src, (slug, title) in PAGES.items():
        page_route = src.removesuffix(".mdx")
        body = IMPORT_RE.sub("", (SRC / src).read_text())
        body = strip_title(body, title)

        z = ZENSICAL / f"{slug}.md"
        z.parent.mkdir(parents=True, exist_ok=True)
        z.write_text(to_zensical(body, slug, page_route, title))

        content, mdx = to_starlight(body, page_route, title)
        s = STARLIGHT / f"{slug}.{'mdx' if mdx else 'md'}"
        s.parent.mkdir(parents=True, exist_ok=True)
        s.write_text(content)
        print(f"{src} -> {z.relative_to(ROOT)}, {s.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
