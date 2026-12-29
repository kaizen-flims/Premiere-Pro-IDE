"""Add a local-only preview to the existing 2.4.1 Home logo."""
import hashlib
import re
import shutil
import sys
from pathlib import Path

project = Path(sys.argv[1]).resolve()
root = Path(__file__).resolve().parents[1]
main = project / "app/src/main"
app = main / "java/com/music/bitchord"
home = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt"
activity = app / "MainActivity.kt"
src = root / "founder"
assets = main / "assets/founder"
code = app / "founder"

def digest(files):
    return {p: hashlib.sha256(p.read_bytes()).digest() for p in files}

# Only the two composition sites can change. Guard every other existing file.
roots = [main, project / "sharedUi/src"]
baseline = digest(p for folder in roots for p in folder.rglob("*")
                  if p.is_file() and p not in {home, activity})
assert not code.exists() and not assets.exists()
code.mkdir(parents=True)
assets.mkdir(parents=True)
for name in ("FounderUi.kt", "Turntable.kt"):
    shutil.copyfile(src / name, code / name)
for name in ("disc.vert", "disc.frag"):
    shutil.copyfile(src / name, assets / name)

def once(path, old, new):
    text = path.read_text()
    if text.count(old) != 1:
        raise SystemExit(f"{path.name} expected one match for {old!r}")
    path.write_text(text.replace(old, new))

once(home, "    encoreCard: (@Composable () -> Unit)? = null,", """    encoreCard: (@Composable () -> Unit)? = null,
    newYearLogo: (@Composable (content: @Composable (Modifier) -> Unit) -> Unit)? = null,""")
once(home, "                item { HomeTitle() }", """                item {
                    if (newYearLogo == null) HomeTitle()
                    else newYearLogo { tapModifier -> HomeTitle(tapModifier) }
                }""")
once(home, "private fun HomeTitle() {", "private fun HomeTitle(tapModifier: Modifier = Modifier) {")
once(home, ".size(HomeLogoBox),", ".size(HomeLogoBox).then(tapModifier),")
once(activity, "encoreCard = encore?.card,", """encoreCard = encore?.card,
                                    newYearLogo = { logo -> com.music.bitchord.founder.PreviewLogo(logo) },""")

# Use the existing Podium Air mark for the record label.
path = re.search(r'\sd="([^"]+)"', (root / "branding/PodiumAir white.svg").read_text())[1]
note = main / "res/drawable/founder_note.xml"
assert not note.exists()
note.write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="1024" android:viewportHeight="1024">
    <path android:fillType="evenOdd" android:fillColor="#FFFFFFFF" android:pathData="{path}"/>
</vector>''')
assert baseline == digest(baseline), "Preview modified a 2.4.1 file outside the Home entry"
for file in ("GlassNavBar.kt", "FloatingBottomBar.kt", "GlassDynamics.kt"):
    assert (app / "ui/components" / file) in baseline
print(f"Preview integrity passed. {len(baseline)} original files unchanged, including both docks and motion.")
