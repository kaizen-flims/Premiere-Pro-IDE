#!/usr/bin/env python3
"""Install the PodiumAir glass and motion system after branding, Encore and Cloud."""
import re
import shutil
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "glass"
project = Path(sys.argv[1]).resolve()
a = project / "app/src/main/java/com/music/bitchord"
u = a / "ui"
c = u / "components"
s = u / "screens"
j = project / "sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui"
shared = j / "components"
player = j / "player"
activity = a / "MainActivity.kt"
shutil.copyfile(root / "PodiumMotion.kt", shared / "PodiumMotion.kt")
shutil.copyfile(root / "PodiumNotice.kt", c / "PodiumNotice.kt")


def sub(p, old, new, count=1):
    t = p.read_text()
    if t.count(old) != count:
        raise SystemExit(f"{p.name} expected {count} matches, got {t.count(old)} for {old!r}")
    p.write_text(t.replace(old, new))


def region(p, start, end, new):
    t = p.read_text()
    i = t.index(start)
    k = t.index(end, i)
    p.write_text(t[:i]+new+t[k:])


# All persisted choices win. Enable by default only on RenderEffect devices.
prefs = a / "data/settings/AppSettings.kt"
sub(prefs, "prefs.getBoolean(KEY_LIQUID_GLASS, false)",
    "prefs.getBoolean(KEY_LIQUID_GLASS, android.os.Build.VERSION.SDK_INT >= 31)")
sub(project / "app/src/main/res/values/strings.xml",
    "Real refracting glass on the floating nav bar. Android 12+ only; uses more GPU.",
    "Live glass on controls, menus and Encore. Android 13 or later adds refraction. Uses more GPU.")
sub(activity, "                val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)", """                val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
                val noMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
                val noBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
                val material = PodiumMaterial(liquidGlassEnabled,liquidGlassEnabled && !noMotion,
                    liquidGlassEnabled && !noBlur && isGlassSupported())
                val defaultPress = androidx.compose.foundation.LocalIndication.current""")
sub(activity, "                    LocalAppBackdrop provides appBackdrop,", """                    LocalAppBackdrop provides appBackdrop,
                    LocalPodiumMaterial provides material,
                    LocalGlassWidget provides { spec, bounds, action, native -> KitControl(spec,bounds,action,native) },
                    androidx.compose.foundation.LocalIndication provides (if (material.motion) PodiumPress else defaultPress),""")
sub(activity, """                        appBackdrop = appBackdrop,
                    )
                }""", """                        appBackdrop = appBackdrop,
                    )
                    PodiumNotice.Host(Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                        .then(podiumNoticeInset()))
                }""")
region(activity, "                    // Tabs swap outright", "                    transitionSpec = {",
       "                    // Preserve the back stack while the incoming page settles.\n")
sub(activity, """                        if (tabSwap || libraryShowAllSwap) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                        }""", """                        when {
                            reducePlayerMotion -> EnterTransition.None togetherWith ExitTransition.None
                            glassActive && (tabSwap || libraryShowAllSwap) ->
                                (fadeIn(tween(170)) + androidx.compose.animation.slideInHorizontally(tween(235)) {
                                    if (initial is AppDestination.Tab && target is AppDestination.Tab &&
                                        initial.index > target.index) -it/22 else it/22
                                }) togetherWith fadeOut(tween(130))
                            glassActive -> (fadeIn(tween(210)) +
                                androidx.compose.animation.slideInVertically(tween(340)) { it / 19 } +
                                androidx.compose.animation.scaleIn(tween(340),.965f)) togetherWith
                                (fadeOut(tween(160)) + androidx.compose.animation.scaleOut(tween(220),.986f))
                            tabSwap || libraryShowAllSwap -> EnterTransition.None togetherWith ExitTransition.None
                            else -> fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                        }""")

# Adapt the existing backdrop shader. Keep the stock lower-cost fallback.
shader = c / "backdrop/internal/Shaders.kt"
src = shader.read_text()
start = src.index("float circleMap", src.index("internal val RoundedRectRefractionWithDispersionShaderString"))
end = src.index('"""',start)
src = src[:start]+(root / "Lens.agsl").read_text()+src[end:]
shader.write_text(src.replace("radiusAt(coord, cornerRadii)", "radiusAt(centeredCoord, cornerRadii)"))
lens = c / "backdrop/effects/Lens.kt"
sub(lens, """                    obtainRuntimeShader(
                        "RefractionWithDispersion",
                        RoundedRectRefractionWithDispersionShaderString
                    )""", """                    try {
                        obtainRuntimeShader("PodiumRoundedLens",RoundedRectRefractionWithDispersionShaderString)
                    } catch (_: IllegalArgumentException) {
                        // An incompatible driver still gets the live blur and optical edge.
                        return
                    }""")
glass = c / "LiquidGlass.kt"
for old,new in [("OPACITY = 0.4f","OPACITY = 0.60f"),("BLUR_RADIUS_DP = 8f","BLUR_RADIUS_DP = .35f"),
                ("LENS_HEIGHT = 0.5f","LENS_HEIGHT = 0.36f"),("LENS_AMOUNT = 0.5f","LENS_AMOUNT = 0.42f"),
                ("GLASS_RESOLUTION_SCALE = 0.33f","GLASS_RESOLUTION_SCALE = 0.42f"),
                ("1f + 0.5f * VIBRANCY","1f + 0.33f * VIBRANCY")]:
    sub(glass,old,new)
region(glass," * A third, which is what Echo", "private const val GLASS_RESOLUTION_SCALE",
       " * Keep enough pixels for the optical shoulder without rendering at screen scale.\n */\n")
sub(glass,"    return drawBackdrop(", """    val material = LocalPodiumMaterial.current
    val lift = rememberPodiumLift(material.motion)
    return this.then(lift.observer).drawBackdrop(""")
sub(glass,"refractionHeight = lensHeightPx,", "refractionHeight = lensHeightPx * (1f + .21f*lift.strength.value),")
sub(glass,"refractionAmount = lensAmountPx,", "refractionAmount = lensAmountPx * (1f + .31f*lift.strength.value),")
sub(glass,"            drawRect(color = surfaceTintColor, size = size)", """            drawRect(color = surfaceTintColor, size = size)
            lift.illuminate(this)""")
sub(glass,"    return clip(shape)", "    return podiumFacet(shape,false).clip(shape)")
sub(glass,"    return then(\n        HighlightElement(", "    return podiumFacet(shape).then(\n        HighlightElement(")
pill = c / "floatingtabbar/GlassSelectionPill.kt"
sub(pill,"private val LENS_HEIGHT = 12.dp","private val LENS_HEIGHT = 16.dp")
sub(pill,"private val LENS_AMOUNT = 14.dp","private val LENS_AMOUNT = 17.dp")
sub(pill,"                        chromaticAberration = true,","                        depthEffect = true,\n                        chromaticAberration = true,")

# Menu position is measured in the overlay's coordinates. Anchor the actual
# near edge even for bottom-up or left-handed menus and reverse on dismissal.
menu = c / "IosMenu.kt"
sub(menu,"    val surface = if (hazeFrost) {", """    val surface = if (hazeFrost && LocalPodiumMaterial.current.blur && backdrop == null) {
        shadowed.clip(IosMenuShape).liquidGlass(RoundedCornerShape(30.dp),fill)
    } else if (hazeFrost) {""")
sub(menu,"    return surface\n        .clip(IosMenuShape)","    return surface.podiumFacet(IosMenuShape,false)\n        .clip(IosMenuShape)")
sub(menu,"    shape = { shape },", """    shape = { if (shape == IosMenuShape) RoundedCornerShape(30.dp) else shape },""")
sub(menu,"        blur(MENU_BLUR.toPx() * MENU_BACKDROP_SCALE)", """        val optical = AppSettings.liquidGlass.value && !AppSettings.glassPerformance.value &&
            !AppSettings.reduceDynamicBlur.value &&
            (shape == IosMenuShape || shape is androidx.compose.foundation.shape.CornerBasedShape)
        blur((if (optical) 18.dp else MENU_BLUR).toPx() * MENU_BACKDROP_SCALE)
        if (optical) {
            lens(14.dp.toPx()*MENU_BACKDROP_SCALE, 12.dp.toPx()*MENU_BACKDROP_SCALE,
                depthEffect=true, chromaticAberration=true)
        }""")
sub(menu,"import com.music.bitchord.ui.components.backdrop.effects.blur",
    "import com.music.bitchord.ui.components.backdrop.effects.lens\nimport com.music.bitchord.ui.components.backdrop.effects.blur")
sub(menu,"    val progress = remember { Animatable(0f) }", """    val glassMotion = LocalPodiumMaterial.current.motion && !reduceMotion
    val progress = remember { Animatable(0f) }""")
sub(menu,"                    // Critically damped: it settles without overshooting.\n                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f)",
    "                    if (glassMotion) spring(.72f,365f) else spring(Spring.DampingRatioNoBouncy,600f)")
sub(menu,"            if (!reduceMotion) {\n                transformOrigin = TransformOrigin(1f, if (hangsDown) 0f else 1f)",
    """            if (glassMotion) {
                val anchorX = anchorBounds?.center?.x ?: (panelX + panel.width).toFloat()
                val anchorY = anchorBounds?.center?.y ?: (panelY + panel.height).toFloat()
                val x = (anchorX-panelX).coerceIn(0f,panel.width.toFloat())
                val y = if (hangsDown) 0f else panel.height.toFloat()
                transformOrigin = TransformOrigin(x/panel.width.coerceAtLeast(1),if (hangsDown) 0f else 1f)
                translationX = (anchorX-panelX-x)*(1f-p)
                translationY = (anchorY-panelY-y)*(1f-p)
                scaleX = .18f + .82f*p
                scaleY = .075f + .925f*PodiumCurve.travel(p)
            } else if (!reduceMotion) {
                transformOrigin = TransformOrigin(1f, if (hangsDown) 0f else 1f)""")
sub(menu,"                        .padding(vertical = 8.dp),\n                ) {\n                    content(menuItem)", """                        .graphicsLayer {
                            if (glassMotion) {
                                alpha = ((progress.value-.24f)*1.65f).coerceIn(0f,1f)
                                translationY = 9.dp.toPx()*(1f-progress.value)
                            }
                        }.padding(vertical = 8.dp),
                ) {
                    content(menuItem)""")
held = c / "HeldContextMenu.kt"
sub(held,"    val progress = remember { Animatable(0f) }","    val flowing = LocalPodiumMaterial.current.motion\n    val progress = remember { Animatable(0f) }")
sub(held,"                    val scale = lerp(0.55f, 1f, p)\n                    scaleX = scale\n                    scaleY = scale",
    """                    val scale = lerp(if (flowing) .32f else .55f, 1f, p)
                    scaleX = scale
                    scaleY = if (flowing) lerp(.18f,1f,PodiumCurve.travel(p)) else scale""")

# Inline dialogs are siblings of the recorded main page. A separate Android
# window cannot safely read that layer, so those dialogs use a local surface.
for name in ["AccountAlerts", "AccountChannelDialog", "AccountProfileSelector", "AppLanguageDialog",
             "LyricsSourcesDialog", "TranslationLanguageDialog", "UpdateAvailableDialog", "MainActivity"]:
    p = activity if name == "MainActivity" else c / f"{name}.kt"
    kind = "Drop" if name in ["AccountProfileSelector", "MainActivity"] else "Panel"
    gate = "reduceDynamicBlur || !frosted" if name == "AccountAlerts" else "reduceDynamicBlur"
    sub(p, f""".clip(shape)
                .then(
                    if ({gate}) {{""", f""".podiumEnter(PodiumOpen.{kind})
                .podiumFacet(shape,false)
                .clip(shape)
                .then(
                    if (!({gate}) && LocalPodiumMaterial.current.blur) {{
                        Modifier.liquidGlass(shape,MaterialTheme.colorScheme.surface.copy(alpha=.66f))
                    }} else if ({gate}) {{""")
sub(c / "AudioPopupCard.kt",".clip(POPUP_CARD_SHAPE)",".podiumEnter().podiumFacet(POPUP_CARD_SHAPE,false).clip(POPUP_CARD_SHAPE)")
sub(c / "SongInfoDialog.kt",".clip(RoundedCornerShape(ALERT_CORNER))",
    ".podiumEnter().podiumFacet(RoundedCornerShape(ALERT_CORNER)).clip(RoundedCornerShape(ALERT_CORNER))")
sub(c / "DacVolumeHud.kt",".clip(RoundedCornerShape(percent = 50))",".podiumFacet().clip(RoundedCornerShape(percent = 50))")
sub(c / "MiniPlayer.kt",".clip(shape)",".podiumFacet(shape,false).clip(shape)")
sub(c / "QueueActionNotice.kt",".padding(bottom = 8.dp)",".padding(bottom = 8.dp).podiumFacet(RoundedCornerShape(16.dp),false)")
sub(s / "WearOsSettings.kt",".background(MaterialTheme.colorScheme.primary)\n            .clickable(enabled = enabled, onClick = onClick)",
    ".podiumFill(RoundedCornerShape(25.dp),MaterialTheme.colorScheme.primary,.04f)\n            .clickable(enabled = enabled, onClick = onClick)")
settings = s / "SettingsSheet.kt"
sub(settings,"""            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),""",
    """            .then(if (LocalPodiumMaterial.current.motion) Modifier.animateContentSize(
                animationSpec = androidx.compose.animation.core.spring(.83f,440f)) else Modifier)
            .clip(GroupShape)
            .podiumFill(GroupShape,MaterialTheme.colorScheme.surfaceVariant,.055f),""")
sub(settings,"""        Slider(
            value = sliderValue,""", """        val touch = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val held by touch.collectIsDraggedAsState()
        val material = LocalPodiumMaterial.current
        val cap by animateFloatAsState(if (held) 1f else 0f,
            if (material.motion) androidx.compose.animation.core.spring(.68f,510f) else androidx.compose.animation.core.snap(),
            label = "Preference slider")
        Slider(
            interactionSource = touch,
            thumb = {
                if (material.enabled) {
                    Box(Modifier.size((18 + cap*19).dp, (22 + cap*5).dp)
                        .podiumFill(androidx.compose.foundation.shape.CircleShape,
                            MaterialTheme.colorScheme.primary,.32f*cap))
                } else SliderDefaults.Thumb(interactionSource = touch,colors = colors)
            },
            value = sliderValue,""")
sub(settings,"import androidx.compose.runtime.Composable",
    "import androidx.compose.foundation.interaction.collectIsDraggedAsState\nimport androidx.compose.runtime.Composable")
# Settings and system switches share the same thumb trajectory.
switch = c / "IosSwitch.kt"
sub(switch,"    val position by animateFloatAsState(", """    val material = LocalPodiumMaterial.current
    val still = material.enabled && !material.motion
    val position by animateFloatAsState(""")
for ratio,stiffness in [("0.78","700"),("0.7","900")]:
    sub(switch,f"animationSpec = spring(dampingRatio = {ratio}f, stiffness = {stiffness}f)",
        f"animationSpec = if (still) androidx.compose.animation.core.snap() else spring(dampingRatio = {ratio}f, stiffness = {stiffness}f)")
sub(switch,"    val ltr =", """    val lift = if (material.motion) maxOf(PodiumCurve.bell(position),
        ((stretch-1f)*4f).coerceIn(0f,1f)) else 0f
    val ltr =""")
sub(switch,".background(track),",".podiumFill(CircleShape,track,.025f),")
sub(switch,"                    scaleX = stretch","""                    scaleX = stretch + .09f * lift
                    scaleY = 1f+.12f*lift""")
sub(switch,".background(Color.White, CircleShape)",".podiumFill(CircleShape,Color.White,.58f*lift)")
# Player, transport and expanded controls.
frost = player / "PlayerFrost.kt"
sub(frost,"    return clip(shape).then(", """    val opacity = if (LocalPodiumMaterial.current.blur) (slabAlpha*.86f).coerceAtLeast(.4f) else slabAlpha
    return podiumFacet(shape,false).clip(shape).then(""")
sub(frost,"MenuFrostDark.copy(alpha = slabAlpha)","MenuFrostDark.copy(alpha = opacity)")
sub(frost,"liveMenuFrost(hazeState!!, MenuFrostDark, slabAlpha)","liveMenuFrost(hazeState!!, MenuFrostDark, opacity)")
offset_sheet = player / "LyricsOffsetSheet.kt"
for drawer in [player / "PlayerDrawer.kt", offset_sheet]:
    sub(drawer,"    LaunchedEffect(Unit) { shown = true }",
        """    val stillDrawer by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { shown = true }""")
    sub(drawer,"            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },",
        """            enter = when {
                stillDrawer -> androidx.compose.animation.EnterTransition.None
                LocalPodiumMaterial.current.motion -> slideInVertically(spring(.82f,365f)) { it } +
                    androidx.compose.animation.fadeIn(tween(140)) +
                    androidx.compose.animation.scaleIn(spring(.84f,380f),.957f)
                else -> slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it }
            },""")
sub(offset_sheet, ".clip(DrawerShape)", ".podiumFacet(DrawerShape,false).clip(DrawerShape)")
sub(offset_sheet, ".background(Color.White.copy(alpha = 0.05f))",
    ".podiumFill(ControlShape,Color.White.copy(alpha = 0.05f))")
video = player / "MusicVideoLayout.kt"
sub(video, ".background(Color.Black.copy(alpha = 0.38f))",
    ".podiumFill(RoundedCornerShape(8.dp),Color.Black.copy(alpha = 0.38f))",2)
sub(video, ".background(Color.White.copy(alpha = if (active) 0.10f else 0.05f))",
    ".podiumFill(ROW_SHAPE,Color.White.copy(alpha = if (active) 0.10f else 0.05f))")
for sheet, count in [("AudioOutputSheet",5), ("ListenTogetherMembersSheet",2), ("LyricsProviderSheet",1)]:
    sub(player / f"{sheet}.kt",".clip(ROW_SHAPE)",".podiumFacet(ROW_SHAPE,false).clip(ROW_SHAPE)",count)
controls = player / "PlayerControls.kt"
sub(controls,"internal fun Modifier.glassRim(shape: Shape): Modifier = border(",
    "internal fun Modifier.glassRim(shape: Shape): Modifier = podiumFacet(shape).border(")
sub(controls,".background(Color.White.copy(alpha = 0.12f))",".podiumFill(CircleShape,Color.White.copy(alpha = 0.12f))")
sub(player / "MixViewPopup.kt",".clip(PopupShape)",".podiumFacet(PopupShape,false).clip(PopupShape)")
sub(player / "PlayerQueue.kt","""                enabled = !locked,
                modifier = Modifier.size(32.dp),""","""                enabled = !locked,
                modifier = Modifier.size(32.dp).podiumTouch(!locked).podiumFacet(RoundedCornerShape(10.dp)),""")
slider = player / "ThinSlider.kt"
sub(slider,"    val height by animateDpAsState(", """    val material = LocalPodiumMaterial.current
    val lift by animateFloatAsState(if (dragging) 1f else 0f,
        if (material.motion) spring(.65f,530f) else androidx.compose.animation.core.snap(),
        label = "Playhead lens")
    val height by animateDpAsState(""")
sub(slider,"""        // Composed only while switching or mixing.""","""        // Keep the lens outside the track clip. Its travel is purely visual.
        if (material.enabled && !sheenVisible) Canvas(Modifier.fillMaxWidth().height(activeHeight + 22.dp)) {
            podiumLens(value,lift)
        }
        // Composed only while switching or mixing.""")
eq = s / "EqualizerScreen.kt"
for color,count in [("puckColor",1),("knobColor",2)]:
    sub(eq,f"    val {color} = MaterialTheme.colorScheme.background",
        f"    val lensKnob = LocalPodiumMaterial.current.enabled\n    val {color} = MaterialTheme.colorScheme.background",count)
for name,point in [("puckColor","puckCentre"),("knobColor","Offset(centreX, knobY)"),("knobColor","Offset(knobX, centreY)")]:
    sub(eq,f"drawCircle(color = {name}, radius = inset, center = {point})",
        f"drawCircle(color = {name}, radius = inset, center = {point})\n        if (lensKnob) podiumKnob({point},inset)")
# Search, tabs and secondary choices.
search = shared / "SearchField.kt"
sub(search,".background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(11.dp))",
    ".podiumFill(RoundedCornerShape(18.dp),MaterialTheme.colorScheme.surfaceVariant)")
sub(search,".size(28.dp)",".size(28.dp).podiumEnter(PodiumOpen.Field).podiumFacet()")
sub(s / "DetailScreen.kt",".clip(PILL_SHAPE)",".podiumEnter(PodiumOpen.Field).podiumFacet(PILL_SHAPE).clip(PILL_SHAPE)")
tabs = shared / "PillSegmentedControl.kt"
sub(tabs,".background(trackColor)",".podiumFill(TrackShape,trackColor,.08f)")
sub(tabs,"        val pillStart by animateFloatAsState", """        val liquid = LocalPodiumMaterial.current.motion
        val pillStart by animateFloatAsState""")
sub(tabs,"""                            .clip(PillShape)
                            .background(pillColor),""","""                            .graphicsLayer {
                                val dist = kotlin.math.abs(pillStart-starts[selected])/pillWidth.coerceAtLeast(1f)
                                val wave = if (liquid) PodiumCurve.bell(dist.coerceAtMost(1f)) else 0f
                                scaleX = 1f + .105f*wave
                                scaleY = 1f - .055f*wave
                            }
                            .clip(PillShape)
                            .podiumFill(PillShape,pillColor,.13f),""")
sub(shared / "SourceQualityBadge.kt","Row(modifier, verticalAlignment",
    "Row(modifier.podiumFacet().padding(horizontal=5.dp,vertical=2.dp), verticalAlignment")
sub(shared / "Common.kt",".clip(RoundedCornerShape(22.dp))",".podiumFacet(RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))")

sub(c / "PlaylistPickerSheet.kt",".background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(11.dp))",
    ".podiumInput(RoundedCornerShape(16.dp)).podiumFill(RoundedCornerShape(16.dp),MaterialTheme.colorScheme.surfaceVariant)",3)
sub(shared / "Common.kt",".background(container, RoundedCornerShape(11.dp))",
    ".podiumInput(RoundedCornerShape(15.dp)).podiumFill(RoundedCornerShape(15.dp),container)")
sub(c / "FrostedTopBar.kt","""            .height(TOP_CONTROL_SIZE)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)""",
    """            .height(TOP_CONTROL_SIZE)
            .podiumEnter(PodiumOpen.Field).podiumInput(shape)
            .clip(shape)
            .podiumFill(shape,MaterialTheme.colorScheme.surfaceVariant)""")
sub(search,".podiumFill(RoundedCornerShape(18.dp)",".podiumInput(RoundedCornerShape(18.dp)).podiumFill(RoundedCornerShape(18.dp)")
sub(c / "TranslationLanguageDialog.kt",".heightIn(min = ACTION_HEIGHT)\n            .padding(horizontal = 16.dp, vertical = 9.dp)",
    ".heightIn(min = ACTION_HEIGHT).podiumInput(androidx.compose.foundation.shape.CircleShape)\n            .padding(horizontal = 16.dp, vertical = 9.dp)")
sub(player / "PlayerLyrics.kt",".background(Color.White.copy(alpha = discAlpha))",
    ".podiumFill(CircleShape,Color.White.copy(alpha = discAlpha))",2)
onboarding = u / "onboarding/OnboardingScreen.kt"
sub(onboarding, ".height(64.dp)\n            .clip(CircleShape)",
    ".height(64.dp).podiumInput(CircleShape)\n            .clip(CircleShape)")
sub(onboarding, ".background(if (primary) Color.White else Color.White.copy(alpha = 0.16f))",
    ".podiumFill(CircleShape,if (primary) Color.White else Color.White.copy(alpha = 0.16f),.025f)")
sub(onboarding, ".background(Color.White.copy(alpha = 0.16f))\n            .clickable(onClick = onClick)",
    ".podiumFill(CircleShape,Color.White.copy(alpha = 0.16f))\n            .clickable(onClick = onClick)")
sub(s / "ListenTogetherScreen.kt",".background(MaterialTheme.colorScheme.surfaceVariant, CODE_CELL_SHAPE)",
    ".podiumFill(CODE_CELL_SHAPE,MaterialTheme.colorScheme.surfaceVariant)")

import textwrap
# Use the original WebGL widgets only where their full host is in the viewport.
shutil.copyfile(root / "KitView.kt", c / "KitView.kt")
for asset in ("index.html","notices/Liquid-Glass-UI.txt"):
    if not (project / "app/src/main/assets/glass" / asset).is_file():
        raise SystemExit("Run webglass/build.sh before patching glass")

nav = c / "GlassNavBar.kt"
sub(nav,"    FloatingTabBar(\n","""    androidx.compose.runtime.CompositionLocalProvider(LocalDockLabels provides tabs.map { it.label }) {
    FloatingTabBar(
""")
ending = """                tab(key = index, icon = icon, title = title, onClick = onClick)
            }
        }
    }"""
sub(nav,ending,ending+"\n    }")
bar = c / "floatingtabbar/FloatingTabBar.kt"
sub(bar,"    val showPill = selectedTabIndex >= 0 && tabWidthPx > 0f","""    val showPill = selectedTabIndex >= 0 && tabWidthPx > 0f
    val webLabels = LocalDockLabels.current
    var webReady by remember { mutableStateOf(false) }
    val webEligible = webLabels.size == tabCount && tabCount == 5 && selectedTabIndex >= 0
    val useWeb = webEligible && webReady""")
sub(bar,"if (showPill && (!glassPill","if (!useWeb && showPill && (!glassPill")
sub(bar,"                        .onSizeChanged { rowSize = it }","""                        .onSizeChanged { rowSize = it }
                        .then(if (useWeb) Modifier.graphicsLayer { alpha=0f }.clearAndSetSemantics {} else Modifier)""")
sub(bar,"        if (glassPill && showPill && !pill.isFlat) {","""        if (webEligible) {
            KitSurface(KitSpec("dock",webLabels,selectedTabIndex.toFloat()),
                Modifier.matchParentSize(), { webReady = it }) { index ->
                tabs.getOrNull(index.toInt())?.onClick?.invoke()
            }
        }
        if (!useWeb && glassPill && showPill && !pill.isFlat) {""")

# Retain the Compose implementation for scrolling, unavailable and large-text options.
raw = tabs.read_text()
i = raw.index("        Box(\n",raw.index("val scrolls ="))
k = raw.index("\n    }\n}",i)
tabs.write_text(raw[:i]+"""        val native: @Composable () -> Unit = {
"""+textwrap.indent(raw[i:k],"    ")+"""
        }
        val widget = LocalGlassWidget.current
        if (widget != null && liquid && !scrolls && enabled && disabled.isEmpty() && selected != null) {
            widget(KitSpec("tabs",options,selected.toFloat()), Modifier.fillMaxWidth().height(38.dp), {
                if (it.toInt() != selected) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(it.toInt())
                }
            }, native)
        } else native()"""+raw[k:])

raw = settings.read_text()
i = raw.index("        val touch = androidx.compose.runtime.remember",raw.index("fun SliderRow("))
end = "            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),\n        )"
k = raw.index(end,i)+len(end)
settings.write_text(raw[:i]+"""        val divisions = if (steps > 0) steps+1 else 1000
        KitControl(KitSpec("range",listOf(title),sliderValue,valueRange.start,valueRange.endInclusive,
                (valueRange.endInclusive - valueRange.start)/divisions),
            Modifier.padding(start = ICON_SIZE + ICON_GAP).fillMaxWidth().height(56.dp),
            { onSliderValue(it.coerceIn(valueRange)) }) {
"""+textwrap.indent(raw[i:k].replace(end,"        )"),"    ")+"""
        }"""+raw[k:])
sub(settings,"checked = liquidGlass,","web = true,\n                            checked = liquidGlass,")
sub(switch,"    enabled: Boolean = true,","    enabled: Boolean = true,\n    web: Boolean = false,")
sub(switch,"    val dark = MaterialTheme.colorScheme.background", """    if (web && enabled && onCheckedChange != null && LocalPodiumMaterial.current.motion) {
        KitControl(KitSpec("switch", listOf("Liquid Glass"), if (checked) 1f else 0f),
            modifier.size(86.dp,52.dp), { onCheckedChange(it==1f) }) {
            IosSwitch(checked,onCheckedChange,enabled=enabled)
        }
        return
    }
    val dark = MaterialTheme.colorScheme.background""")

# Liquid Glass UI's MENU springs use angular frequency 2π/period and
# damping 1-bounce. The two leading edges travel independently of size.
sub(menu,"import kotlinx.coroutines.flow.first","import kotlinx.coroutines.launch\nimport kotlinx.coroutines.flow.first")
sub(menu, "    val progress = remember { Animatable(0f) }", """    val progress = remember { Animatable(0f) }
    val edgeA = remember { Animatable(0f) }
    val sizeA = remember { Animatable(0f) }
    val edgeX = remember { Animatable(0f) }
    val sizeX = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }""")
sub(menu,"            progress.animateTo(\n", """            if (glassMotion) {
                fade.snapTo(1f)
                launch { edgeA.animateTo(1f,spring(.53f,213.51f,.001f)) }
                launch { sizeA.animateTo(1f,spring(1f,362.52f,.001f)) }
                launch { edgeX.animateTo(1f,spring(.72f,135.39f,.001f)) }
                launch { sizeX.animateTo(1f,spring(.80f,117.36f,.001f)) }
            }
            progress.animateTo(
""")
sub(menu, "            progress.animateTo(0f, tween(durationMillis = if (reduceMotion) 100 else 170, easing = FastOutSlowInEasing))", """            if (glassMotion) {
                launch { fade.animateTo(0f,tween(120)) }
                for (axis in listOf(edgeA,sizeA,edgeX,sizeX)) {
                    launch { axis.animateTo(0f,spring(.90f,125.89f,.001f)) }
                }
                progress.animateTo(0f,spring(.90f,125.89f,.001f))
            } else progress.animateTo(0f,tween(if (reduceMotion) 100 else 170,easing=FastOutSlowInEasing))""")
sub(menu,"spring(.72f,365f)", "spring(.82f,44.68f,.001f)")
region(menu,"                translationX = (anchorX-panelX-x)", "            } else if (!reduceMotion) {","""                val sx = (anchorBounds?.width ?: 36.dp.toPx()).coerceIn(1f,panel.width.coerceAtLeast(1).toFloat()) / panel.width.coerceAtLeast(1)
                val sy = (anchorBounds?.height ?: 36.dp.toPx()).coerceIn(1f,panel.height.coerceAtLeast(1).toFloat()) / panel.height.coerceAtLeast(1)
                scaleX = sx + (1f-sx)*sizeX.value
                scaleY = sy + (1f-sy)*sizeA.value
                val leadX = if (x > panel.width*.5f) -x else panel.width-x
                translationX = (anchorX-panelX-x)*(1f-edgeX.value) + leadX*(edgeX.value-sizeX.value)*(1f-sx)
                translationY = (anchorY-panelY-y)*(1f-edgeA.value) + (if (hangsDown) 1f else -1f)*panel.height*(edgeA.value-sizeA.value)*(1f-sy)
""")
sub(menu, "alpha = ((progress.value-.24f)*1.65f).coerceIn(0f,1f)", """val t = ((progress.value-.30f)/.4f).coerceIn(0f,1f)
                                alpha = t*t*(3f-2f*t)*fade.value""")

sub(lens, "    chromaticAberration: Boolean = false", "    chromaticAberration: Boolean = false,\n    press: Float = 0f")
sub(lens, '                    setFloatUniform("chromaticAberration", 1f)', '''                    setFloatUniform("press",press)
                    setFloatUniform("chromaticAberration", 1f)''')
sub(glass, "                    chromaticAberration = true,", """                    press = lift.strength.value,
                    chromaticAberration = true,""")
sub(glass, "        highlight = { Highlight.Default },\n        shadow = { Shadow.Default },\n        onDrawSurface",
    "        highlight = if (glassPerformance || Build.VERSION.SDK_INT < 33) ({ Highlight.Default }) else null,\n        shadow = { Shadow.Default },\n        onDrawSurface")
sub(glass, "val blurRadiusDp = if (glassPerformance) FROST_BLUR_RADIUS_DP else BLUR_RADIUS_DP", """val blurRadiusDp = when {
        glassPerformance -> FROST_BLUR_RADIUS_DP
        Build.VERSION.SDK_INT < 33 -> 8f
        surfaceTint != null -> 10.25f
        else -> BLUR_RADIUS_DP
    }""")

# Source Switch.tsx is 137 x 60 design units with an 81 x 51 moving cap.
for old,new in [("ThumbWidth = 40.dp","ThumbWidth = 37.8.dp"),
                ("ThumbHeight = 24.dp","ThumbHeight = 23.8.dp"),
                ("ThumbPadding = 2.dp","ThumbPadding = 2.1.dp"),
                ("checked && dark ->","""material.enabled && checked -> Color(0xFF3291FF)
            material.enabled -> if (dark) Color(0xFF34353B) else Color(0xFFC6C5C9)
            checked && dark ->"""),
                ("else spring(dampingRatio = 0.78f, stiffness = 700f)","else if (material.motion) spring(.70f,225f) else spring(.78f,700f)"),
                ("else spring(dampingRatio = 0.7f, stiffness = 900f)","else if (material.motion) spring(.60f,256f) else spring(.70f,900f)"),
                ("scaleX = stretch + .09f * lift","scaleX = if (material.motion) 1f+.55f*lift else stretch"),
                ("scaleY = 1f+.12f*lift","scaleY = 1f+.55f*lift")]:
    sub(switch,old,new)

# One original button per page. Preserve any provider-supplied sign-in glyph.
raw = onboarding.read_text()
i = raw.index("    val interaction = remember",raw.index("private fun PillButton("))
k = raw.index("\n}",i)
onboarding.write_text(raw[:i]+"""    val native: @Composable () -> Unit = {
"""+textwrap.indent(raw[i:k],"    ")+"""
    }
    if (enabled && leading == null && LocalPodiumMaterial.current.motion) {
        KitControl(KitSpec("button",listOf(label),if (primary) 1f else 0f),
            Modifier.fillMaxWidth().height(56.dp),{ onClick() },native)
    } else native()"""+raw[k:])

# Install modifiers on the pinned Material calls without changing callbacks,
# validation, hit targets, multi-line lambdas or trailing content. Only named
# 'modifier' arguments at call depth one are candidates.
def arguments(text, start):
    depth = 0
    at = start
    fields = []
    for match in re.finditer(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|[(){}[\],]', text[start:], flags=re.S):
        ch = match[0]
        if len(ch) != 1:
            continue
        pos = start + match.start()
        if depth == 0 and ch in ',)':
            fields.append((at,pos))
            if ch == ')':
                return fields, pos
            at = pos+1
        elif ch in '({[':
            depth += 1
        elif ch in ')}]':
            depth -= 1
    raise ValueError(text[start:start+80])


def modify_calls(text, path):
    stats = {}
    # Nested calls are handled inside-out so updated argument endpoints
    # are always measured from the current source.
    pattern = r'(?<![\w.])(Button|TextButton|IconButton|AlertDialog|OutlinedTextField|DropdownMenu|ModalBottomSheet)\('
    for m in reversed(list(re.finditer(pattern,text))):
        kind = m[1]
        prefix = text[text.rfind("\n",0,m.start())+1:m.start()].strip()
        if prefix.startswith(("//","*","fun ","private fun ")):
            continue
        args,end = arguments(text,m.end())
        body = text[m.end():end]
        if kind == "ModalBottomSheet" and "nowPlayingSheetState" in body:
            continue  # Full-screen player already follows the dock's measured art.
        mod_end = None
        enabled = "true"
        for start,stop in args:
            arg = re.sub(r"//[^\n]*","",text[start:stop]).strip()
            if re.match(r"modifier\s*=",arg):
                mod_end = stop
            if re.match(r"enabled\s*=",arg):
                enabled = arg.split("=",1)[1].strip()
        corner = "androidx.compose.foundation.shape.RoundedCornerShape"
        suffix = {
            "Button": f".podiumTouch({enabled}).podiumFacet()",
            "IconButton": f".podiumTouch({enabled})",
            "TextButton": f".podiumTouch({enabled})",
            "AlertDialog": f".podiumEnter().podiumFacet({corner}(28.dp),false)",
            "OutlinedTextField": f".podiumInput({corner}(8.dp))",
            "DropdownMenu": f".podiumEnter(PodiumOpen.Drop).podiumFacet({corner}(18.dp),false)",
            "ModalBottomSheet": f".podiumEnter(PodiumOpen.Sheet).podiumFacet({corner}(topStart=28.dp,topEnd=28.dp),false)",
        }[kind]
        if mod_end:
            text = text[:mod_end].rstrip()+suffix+text[mod_end:]
        else:
            joiner = " " if body.rstrip().endswith(",") else ", "
            new = joiner + "modifier = androidx.compose.ui.Modifier"+suffix
            if kind == "DropdownMenu" and "shape =" not in body:
                new += f", shape = {corner}(18.dp)"
            text = text[:end].rstrip()+new+text[end:]
        stats[kind] = stats.get(kind,0)+1
    return text,stats


# Explicit no-ripple targets need the same feedback. Do not animate the
# click catchers that sit under a popup, the scrim, or an entire player.
interactive = {"IosMenu","CastDialog","AudioPipelineDialog","GlassNavBar","FloatingBottomBar","Common",
               "PlayerControls","PlayerLyrics","PillSegmentedControl","AccountAlerts","AccountChannelDialog",
               "AppLanguageDialog","LyricsSourcesDialog","TranslationLanguageDialog","UpdateAvailableDialog",
               "AudioOutputSheet","ListenTogetherMembersSheet","LyricsProviderSheet","LyricsOffsetSheet"}
totals = {}
for file in [activity,*u.rglob("*.kt"),*j.rglob("*.kt")]:
    if file.stem in ("PodiumNotice","PodiumMotion"):
        continue
    raw = file.read_text()
    data,counts = modify_calls(raw,file)
    for key,count in counts.items():
        totals[key] = totals.get(key,0)+count
    if file.stem in interactive:
        for m in reversed(list(re.finditer(r'\.clickable\(',data))):
            fields,end = arguments(data,m.end())
            args = data[m.end():end]
            if re.search(r'onClick\s*=\s*(onDismiss|\{\s*\})',args) or "indication = null" not in args:
                continue
            enabled = next((data[i:k].split("=",1)[1].strip() for i,k in fields
                            if re.match(r"\s*enabled\s*=",data[i:k])), "true")
            data = data[:m.start()]+f".podiumTouch({enabled})"+data[m.start():]
    if file == activity or file.stem in ("SettingsSheet","PartyServerEditor","AppLanguageDialog"):
        data = re.sub(r'\b(?:android\.widget\.)?Toast\s*\.makeText\(', "PodiumNotice.makeText(",data)
    imports = set()
    for name in ["podiumFacet","podiumTouch","podiumFill","podiumEnter","PodiumOpen","LocalPodiumMaterial",
                 "PodiumCurve","PodiumMaterial","podiumInput","podiumLens","podiumKnob","PodiumNotice",
                 "PodiumPress","podiumNoticeInset","rememberPodiumLift","LocalGlassWidget","KitControl","KitSpec","KitSurface","LocalDockLabels"]:
        if re.search(r"\b"+name+r"\b",data) and "package com.music.bitchord.ui.components\n" not in data:
            imports.add("com.music.bitchord.ui.components."+name)
    if file == settings:
        imports.add("androidx.compose.animation.animateContentSize")
    if file == activity:
        imports.add("com.music.bitchord.ui.components.liquidGlass")
    if file == bar:
        imports.update(["androidx.compose.ui.semantics.clearAndSetSemantics","androidx.compose.runtime.mutableStateOf"])
    if file == tabs:
        imports.add("androidx.compose.foundation.layout.height")
        imports.add("androidx.compose.ui.graphics.graphicsLayer")
    if file == shared / "SourceQualityBadge.kt":
        imports.add("androidx.compose.foundation.layout.padding")
    if counts:
        imports.add("androidx.compose.ui.unit.dp")
    for name in sorted(imports,reverse=True):
        if f'import {name}\n' not in data and f'import {name.rsplit(".",1)[0]}.*' not in data:
            data = data.replace("\nimport ",f"\nimport {name}\nimport ",1)
    if raw != data:
        file.write_text(data)
assert totals.get("AlertDialog",0) >= 9 and totals.get("Button",0) >= 9
print("Glass controls installed",totals)

sub(glass, "    surfaceTint: Color? = null,", """    surfaceTint: Color? = null,
    backdropSource: Backdrop? = null,""")
sub(glass,"    val backdrop = LocalAppBackdrop.current", "    val backdrop = backdropSource ?: LocalAppBackdrop.current")
