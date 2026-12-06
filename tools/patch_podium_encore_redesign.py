#!/usr/bin/env python3
"""Install the dedicated Encore landing and scroll-driven Replay UI."""
from pathlib import Path
import shutil
import sys

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1]

files = {
    "encore/EncoreHomeCard.kt": "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/EncoreHomeCard.kt",
    "encore/EncoreLandingPage.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/EncoreLandingPage.kt",
    "encore/EncoreScrollStories.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/EncoreScrollStories.kt",
    "encore/ReplayYearHost.kt": "app/src/main/java/com/music/bitchord/ui/replay/year/ReplayYearHost.kt",
}
for source, target in files.items():
    src = root / source
    dst = project / target
    if not src.is_file():
        raise SystemExit(f"Encore redesign source is missing: {src}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)

host = (project / files["encore/ReplayYearHost.kt"]).read_text(encoding="utf-8")
stories = (project / files["encore/EncoreScrollStories.kt"]).read_text(encoding="utf-8")
card = (project / files["encore/EncoreHomeCard.kt"]).read_text(encoding="utf-8")
assert "EncoreLandingPage(" in host and "EncoreScrollStories(" in host
assert "itemsIndexed(slides" in stories and "LazyColumn" in stories
assert "detectTapGestures" not in stories and "detectHorizontalDragGestures" not in stories
assert ".aspectRatio(1.72f)" in card
print("Podium Encore landing page, morph transition and scroll-driven Replay UI applied.")
