"""Install the seasonal feature after the unchanged 2.4.1 motion overlay."""
import re
import shutil
import sys
from pathlib import Path

project=Path(sys.argv[1]).resolve()
root=Path(__file__).resolve().parents[1]
main=project/"app/src/main"
app=main/"java/com/music/bitchord"
src=root/"founder"
code=app/"founder"
assets=main/"assets/founder"
for d in [code,assets]: d.mkdir(parents=True,exist_ok=True)
for f in src.glob("*.kt"): shutil.copyfile(f,code/f.name)
for name in ("disc.vert","disc.frag","celebration.json"): shutil.copyfile(src/name,assets/name)

def once(path,old,new):
    s=path.read_text()
    if s.count(old)!=1: raise SystemExit(f"Founder hook {old!r} in {path} matched {s.count(old)}")
    path.write_text(s.replace(old,new))

home=project/"sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt"
activity=app/"MainActivity.kt"
settings=app/"ui/screens/SettingsSheet.kt"
p="com.music.bitchord.founder."
once(home,"    encoreCard: (@Composable () -> Unit)? = null,",
     "    encoreCard: (@Composable () -> Unit)? = null,\n    founderLogo: (@Composable () -> Unit)? = null,")
once(home,"                item { HomeTitle() }","""                item {
                    if (founderLogo == null) HomeTitle() else
                        Box(Modifier.padding(start = PAGE_GUTTER, top = HomeLogoInset, bottom = 22.dp)) {
                            founderLogo()
                        }
                }""")
once(activity,"encoreCard = encore?.card,","encoreCard = encore?.card,\n                                    founderLogo = { "+p+"HomeMark(selectedTab == TAB_HOME && detailStack.isEmpty() && appForeground && !showNowPlaying && route == null) },")
once(activity,"com.music.bitchord.data.backup.LiveAnnouncement()",
    "com.music.bitchord.data.backup.LiveAnnouncement()\n                "+p+"""FounderHost(
                    selectedTab == TAB_HOME && detailStack.isEmpty() && appForeground && !showNowPlaying && route == null,
                    controller != null,
                ) { programme ->
                    if (!ListenTogether.state.value.inParty && !CastController.state.value.casting && controller != null) {
                        val label="Founder Edition"
                        val songs=programme.songs.map {
                            it.copy(playbackSource=label,playbackSourceType=PlaybackSourceType.BROWSE,
                                playbackSourceId=programme.browseId)
                        }
                        QueueShuffle.disableForNextQueue()
                        playFrom(
                            songs, 0, QueueSource(label, PlaybackSourceType.BROWSE, programme.browseId),
                            boundedContext=programme.continuation != null,
                            continuationToken=programme.continuation,
                            fullQueue=programme.continuation==null && songs.size <= ChristmasProgress.FULL_QUEUE_MAX,
                        )
                    }
                }""")
once(settings,"                        title = accountTitle,","                        title = accountTitle,\n                        badge = "+p+"FounderStore.showBadge,")
once(settings,'            Text(\n                text = "Made with ❤️ by Prem",','            '+p+'FounderBadge()\n            Text(\n                text = "Made with ❤️ by Prem",')
anchor="        if (shows(SettingsCategory.APPEARANCE)) SearchableSettingsGroup(search, header = stringResource(R.string.appearance)) {"
once(settings,anchor,anchor+"""
            row("founder", "gold", "2027", "vinyl") {
                val club = com.music.bitchord.founder.FounderStore
                if (club.unlocked || club.preview) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = "Founder’s Edition ’27",
                        subtitle = when {
                            club.preview -> "Preview the gold record"
                            club.gold -> "Champagne Gold · Open your record"
                            else -> "Open your record and choose your colours"
                        },
                        onClick = { club.show(previewOnly = club.preview) },
                    )
                }
            }
            row("founder", "icon", "launcher") {
                com.music.bitchord.founder.IconChoice()
            }""")
# Apply as an override so turning the reward off restores the user's own palette.
for name,var in [("GlassNavBar","options"),("FloatingBottomBar","dockPrefs")]:
    path=app/("ui/components/"+name+".kt")
    once(path,"    val "+var+" by AppSettings.glassOptions.collectAsStateWithLifecycle()",
         """    val userOptics by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val """+var+""" = com.music.bitchord.founder.FounderStore.accent?.let { tone ->
        userOptics.copy(accent = tone, glowColor = tone)
    } ?: userOptics""")

# Re-use the supplied mark. Keep the normal launcher alias enabled by default.
path=re.search(r'\sd="([^"]+)"',(root/"branding/PodiumAir white.svg").read_text())[1]
res=main/"res/drawable"
for name,colour,sz in (("founder_note","#FFFFFFFF",1024),("founder_foil","#FFEECB89",1612)):
    pad=(sz-1024)//2
    (res/(name+".xml")).write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="{sz}" android:viewportHeight="{sz}">
    <group android:translateX="{pad}" android:translateY="{pad}">
        <path android:fillType="evenOdd" android:fillColor="{colour}" android:pathData="{path}"/>
    </group>
</vector>''')
(res/"founder_icon.xml").write_text('''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@android:color/black"/>
    <foreground android:drawable="@drawable/founder_foil"/>
</adaptive-icon>''')
manifest=main/"AndroidManifest.xml"
alias=re.search(r'<activity-alias\s+android:name="\.LauncherDefault".*?</activity-alias>',manifest.read_text(),re.S)[0]
alt=alias.replace('.LauncherDefault','.LauncherFounder').replace('android:enabled="true"','android:enabled="false"').replace('@drawable/legacy_icon','@drawable/founder_icon')
assert 'android:enabled="false"' in alt and 'founder_icon' in alt
once(manifest,alias,alias+"\n        "+alt)
print("Installed Founder's Edition, scheduled Home entry, account badge, optional icon and native GL scene.")

once(manifest, "<queries>", '<queries>\n        <package android:name="com.instagram.android" />')
filepaths=main/"res/xml/file_paths.xml"
assert 'path="shared/"' in filepaths.read_text()
