"""Build android/app/src/main/assets/seed.json from the demo prose fixture."""

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROSE = ROOT / "fixtures" / "prose" / "the-last-light.md"
VECTORS = ROOT / "docs" / "design" / "exports" / "cover-vectors.json"
OUT = ROOT / "android" / "app" / "src" / "main" / "assets" / "seed.json"

# Author, category and format as shown in docs/design/UI-Reference.pdf.
# NON-EROTIC for work:60 and work:73 is inferred: the baseline names their
# formats (poetry, audio) but never states a category for either.
WORKS = {
    "work:21": ("Mara Vale", "NON-EROTIC", "story"),
    "work:6": ("Elias Reed", "ADVENTURE", "story"),
    "work:60": ("Ada North", "NON-EROTIC", "poetry"),
    "work:3": ("R. Linden", "ROMANCE", "story"),
    "work:73": ("Ivo Hart", "NON-EROTIC", "audio"),
    "work:55": ("Nora Field", "ILLUSTRATED", "story"),
}


def read_chapters(path):
    chapters = []
    for block in path.read_text(encoding="utf-8").split("\n\n"):
        lines = [line.strip() for line in block.splitlines() if line.strip()]
        if not lines:
            continue
        if lines[0].startswith("## "):
            chapters.append({"title": lines[0][3:].strip(), "paragraphs": []})
            lines = lines[1:]
        if lines:
            if not chapters:
                raise SystemExit(f"prose before the first chapter heading: {lines[0][:40]}")
            chapters[-1]["paragraphs"].append(" ".join(lines))
    return chapters


def main():
    chapters = read_chapters(PROSE)
    vectors = json.loads(VECTORS.read_text(encoding="utf-8"))
    missing = [v["key"] for v in vectors if v["key"] not in WORKS]
    if missing:
        raise SystemExit(f"no metadata for: {', '.join(missing)}")

    works = []
    for vector in vectors:
        author, category, content_type = WORKS[vector["key"]]
        works.append(
            {
                "key": vector["key"],
                "title": vector["title"],
                "author": author,
                "category": category,
                "contentType": content_type,
                "chapters": chapters if vector["key"] == "work:21" else [],
            }
        )

    seed = {"version": "seed-1", "works": works}
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(
        json.dumps(seed, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    for work in works:
        paragraphs = [p for c in work["chapters"] for p in c["paragraphs"]]
        print(
            f'{work["key"]:8} {work["title"]:22} {work["author"]:11} '
            f'{work["category"]:10} {work["contentType"]:6} '
            f'chapters={len(work["chapters"])} '
            f'paragraphs={len(paragraphs)} chars={sum(map(len, paragraphs))}'
        )


if __name__ == "__main__":
    main()
