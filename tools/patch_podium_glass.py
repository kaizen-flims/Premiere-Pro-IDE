#!/usr/bin/env python3
"""Configure the original BitChord / Kyant glass in the branded Android tree."""
from pathlib import Path
import shutil
import sys

root = Path(__file__).resolve().parents[1] / "glass"
project = Path(sys.argv[1]).resolve()
app = project / "app/src/main/java/com/music/bitchord"
c = app / "ui/components"
s = app / "ui/screens"
activity = app / "MainActivity.kt"
prefs = app / "data/settings/AppSettings.kt"
settings = s / "SettingsSheet.kt"
glass = c / "LiquidGlass.kt"
nav = c / "GlassNavBar.kt"
bar = c / "floatingtabbar/FloatingTabBar.kt"
pill = bar.with_name("GlassSelectionPill.kt")


def sub(p, old, new, count=1):
    text = p.read_text()
    if text.count(old) != count:
        raise SystemExit(f"{p.name} expected {count}, got {text.count(old)} for {old!r}")
    p.write_text(text.replace(old,new))


def region(p,start,end,replacement):
    text = p.read_text()
    i = text.index(start)
    j = text.index(end,i)
    p.write_text(text[:i]+replacement+text[j:])


def add_imports(path,*names):
    t = path.read_text()
    i = t.index("import ")
    path.write_text(t[:i]+''.join(f"import {n}\n" for n in names if f"import {n}\n" not in t)+t[i:])


shutil.copyfile(root / "GlassPreferences.kt",prefs.with_name("GlassPreferences.kt"))
shutil.copyfile(root / "GlassEditor.kt",s / "GlassEditor.kt")
sub(prefs,"    val liquidGlass = MutableStateFlow(false)", """    val liquidGlass = MutableStateFlow(false)
    val glassOptions = MutableStateFlow(GlassPreferences())
    fun setGlassOptions(next: GlassPreferences) {
        val safe = next.bounded()
        if (safe == glassOptions.value) return
        glassOptions.value = safe
        prefs.edit().putString("podium_glass_v1",safe.encode()).apply()
    }""")
sub(prefs,"        liquidGlass.value = prefs.getBoolean(KEY_LIQUID_GLASS, false)", """        liquidGlass.value = prefs.getBoolean(KEY_LIQUID_GLASS, android.os.Build.VERSION.SDK_INT >= 31)
        glassOptions.value = GlassPreferences.decode(prefs.all["podium_glass_v1"] as? String)""")

# Keep the upstream settings navigation, master flag and performance flags.
sub(settings,"    APPEARANCE(R.string.appearance),","    APPEARANCE(R.string.appearance),\n    GLASS(R.string.liquid_glass),")
sub(settings,"            APPEARANCE -> SfIcons.Appearance","            APPEARANCE -> SfIcons.Appearance\n            GLASS -> SfIcons.AutoAwesome")
t = settings.read_text()
i = t.index("            val liquidGlassTitle = ")
k = t.index("            // Left out where the player",i)
original = t[i:k]
settings.write_text(t[:i]+t[k:])
marker = "        if (shows(SettingsCategory.APPEARANCE))"
sub(settings, marker, """        if (shows(SettingsCategory.GLASS)) SearchableSettingsGroup(search, header = stringResource(R.string.liquid_glass)) {
"""+original+"""            row("dock","lens","controls","refraction","material","colours","icons","tint","motion","page","swipe","transition","position","glow","blur","chromatic","radius","vibrancy","shadow") {
                GlassEditor(liquidGlass,liquidGlassSupported,glassPerformance,reduceDynamicBlur)
            }
        }

"""+marker)

# Keep the upstream lens shader, resolution, motion, press handling and tint.
add_imports(glass,"com.music.bitchord.data.settings.GlassFinish","androidx.compose.foundation.shape.RoundedCornerShape",
            "androidx.compose.ui.draw.shadow")
region(glass,"/** Apple-matched defaults","private const val GLASS_RESOLUTION_SCALE",
       "// Preserve the original render scale on moving surfaces.\n")
sub(glass,"    val shapeProvider = ShapeProvider { shape }","""    val style by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val shapeProvider = ShapeProvider { shape }""")
sub(glass,"glassTint.copy(alpha = SURFACE_OPACITY)","glassTint.copy(alpha = style.surfaces.tint/100f)")
sub(glass,"            if (useGlass) {\n                HighlightElement(","            if (useGlass && style.surfaces.highlight) {\n                HighlightElement(")
sub(glass,"    val shapeProvider = remember(shape)","""    val options by AppSettings.glassOptions.collectAsStateWithLifecycle()
    if (!options.surfaces.highlight) return this
    val shapeProvider = remember(shape)""")
sub(glass,"    surfaceTint: Color? = null,","""    surfaceTint: Color? = null,
    backdropSource: Backdrop? = null,
    dockSurface: Boolean = false,""")
sub(glass,"    if (!isGlassSupported()) return this\n    val reduceDynamicBlur", """    if (!isGlassSupported()) return this
    val options by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val optics = if (dockSurface) options.bar else options.surfaces
    val outline = if(optics.radius==50) shape else RoundedCornerShape(percent=optics.radius)
    val reduceDynamicBlur""")
sub(glass,"    val backdrop = LocalAppBackdrop.current","    val backdrop = backdropSource ?: LocalAppBackdrop.current")
sub(glass,"    val blurRadiusDp = if (glassPerformance) FROST_BLUR_RADIUS_DP else BLUR_RADIUS_DP","""    val blurRadiusDp = when {
        glassPerformance -> FROST_BLUR_RADIUS_DP
        optics.finish.blurs -> optics.blur.toFloat()
        else -> 0f
    }""")
sub(glass,"(LENS_HEIGHT * LENS_MAX_DP).dp","optics.height.dp")
sub(glass,"(LENS_AMOUNT * LENS_MAX_DP).dp","optics.amount.dp")
sub(glass,"    val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = SURFACE_OPACITY)", """    val surfaceTintColor = (surfaceTint ?: themeTint).copy(alpha =
        if (surfaceTint != null && optics.tint==40) surfaceTint.alpha else optics.tint/100f)
    if (optics.finish == GlassFinish.Solid) {
        val solid = androidx.compose.ui.graphics.lerp(themeTint,MaterialTheme.colorScheme.surface,1f-optics.tint/100f)
        return this.then(if(optics.shadow) Modifier.shadow(6.dp,outline) else Modifier)
            .background(solid,outline).then(if(optics.highlight) Modifier.border(GLASS_EDGE_WIDTH,GLASS_EDGE_COLOR,outline) else Modifier)
    }""")
sub(glass,"        shape = { shape },","        shape = { outline },")
sub(glass,"            colorControls(saturation = 1f + 0.5f * VIBRANCY)","            if (optics.vibrancy) colorControls(saturation = 1.5f)")
sub(glass,"            blur(blurPx)","            if (blurPx>0f) blur(blurPx)")
sub(glass,"if (!glassPerformance && Build.VERSION.SDK_INT","if (optics.refracts && !glassPerformance && Build.VERSION.SDK_INT")
sub(glass,"depthEffect = true,","depthEffect = optics.depth,")
sub(glass,"chromaticAberration = true,","chromaticAberration = optics.spectrum,")
sub(glass,"        highlight = { Highlight.Default },\n        shadow = { Shadow.Default },","""        highlight = { if (optics.highlight) Highlight.Default else null },
        shadow = { if (optics.shadow) Shadow.Default else null },""")

add_imports(nav,"com.music.bitchord.data.settings.DockLayout","androidx.compose.ui.draw.shadow")
sub(nav,"    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)? = null,","    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)? = null,\n    preview: Boolean = false,")
sub(nav,"    val pillShape = remember { RoundedCornerShape(percent = 50) }","""    val options by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val pillShape = remember(options.bar.radius) { RoundedCornerShape(percent = options.bar.radius) }
    val compact = options.layout == DockLayout.Compact
    val atTop = options.topDock && !preview""")
sub(nav,"    val selectedColor = Color(0xFFE53935)","""    val selectedColor = options.accent?.let { Color(it or 0xff000000.toInt()) } ?: contentColor
    val halo = options.glowColor?.let { Color(it or 0xff000000.toInt()) } ?: selectedColor
    val restingColor = options.icons?.let { Color(it or 0xff000000.toInt()) } ?: contentColor""")
sub(nav,"    val unselectedColor = contentColor.copy(alpha = 0.65f)","    val unselectedColor = restingColor")
sub(nav,"if (scanBounds == null && isSelected) selectedColor else contentColor","if (scanBounds == null && isSelected) selectedColor else restingColor")
sub(nav,"    val glassSurface: @Composable () -> Modifier = { Modifier.liquidGlass(shape = pillShape) }","""    val glassSurface: @Composable () -> Modifier = { Modifier.liquidGlass(shape=pillShape,dockSurface=true) }
    val miniSurface: @Composable () -> Modifier = {
        Modifier.liquidGlass(shape=RoundedCornerShape(percent=options.surfaces.radius))
    }""")
sub(nav,".then(glassSurface())",".then(miniSurface())",2)
sub(nav,"            .windowInsetsPadding(floatingBarInsets)\n            .padding(horizontal = NAV_BAR_GUTTER)\n            .padding(bottom = NAV_BAR_LIFT)","""            .then(if (preview || atTop) Modifier else Modifier.windowInsetsPadding(floatingBarInsets))
            .padding(horizontal = if(preview) 6.dp else NAV_BAR_GUTTER)
            .padding(bottom = if(preview || atTop) 0.dp else NAV_BAR_LIFT)
            .then(if(options.glow) Modifier.shadow(16.dp,pillShape,clip=false,ambientColor=halo,
                spotColor=halo) else Modifier)""")
sub(nav,"            indicatorColor = Color(0xFFE53935).copy(alpha = 0.14f),","            indicatorColor = selectedColor.copy(alpha=options.lens.tint/100f),")
sub(nav,"        sizes = FloatingTabBarDefaults.sizes(","""        shapes = FloatingTabBarDefaults.shapes(tabBarShape=pillShape,
            tabShape=RoundedCornerShape(percent=options.lens.radius),
            accessoryShape=RoundedCornerShape(percent=options.surfaces.radius)),
        sizes = FloatingTabBarDefaults.sizes(""")
sub(nav,"tabExpandedContentPadding = PaddingValues(vertical = TAB_VERTICAL_PADDING)","tabExpandedContentPadding = PaddingValues(vertical = if(compact) 11.dp else TAB_VERTICAL_PADDING)")
sub(nav,"contentKey = remember(selectedIndex, tabs, contentColor) {\n            listOf(selectedIndex, tabs, contentColor)","contentKey = remember(selectedIndex, tabs, contentColor,options) {\n            listOf(selectedIndex, tabs, contentColor, options)")
sub(nav,"            val title = @Composable {\n                Text(","            val title = @Composable {\n                if (!compact) Text(")

# The selected capsule stays above the bar so the travelling red reveal
# continues to sample both the actual icon row and its own exported backdrop.
sub(bar,"    val glassPill = isGlassSupported() && !reduceDynamicBlur","""    val glassPrefs by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val glassPill = isGlassSupported() && !reduceDynamicBlur && glassPrefs.lensEnabled &&
        glassPrefs.bar.finish.bends""")
add_imports(pill,"com.music.bitchord.ui.components.backdrop.effects.blur")
sub(pill,"    val shape = remember { RoundedCornerShape(percent = 50) }","""    val options by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val shape = remember(options.lens.radius) { RoundedCornerShape(percent=options.lens.radius) }""",2)
sub(pill,"    val backdrop = remember(page, barGlass, tabRow, fillColor, glassPerformance) {\n        SelectionPillBackdrop(page, barGlass, tabRow) {","""    val o = options.lens
    val active = !glassPerformance && o.refracts && Build.VERSION.SDK_INT >= 33
    val backdrop = remember(page,barGlass,tabRow,fillColor,glassPerformance,options,active,motion) {
        SelectionPillBackdrop(page,barGlass,tabRow,!active || options.bendBar,!active || options.bendIcons) {""")
sub(pill,"                if (!glassPerformance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {","""                if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (o.blur > 0) blur(o.blur.dp.toPx()*motion.material)""")
sub(pill,"refractionHeight = LENS_HEIGHT.toPx()","refractionHeight = o.height.dp.toPx()")
sub(pill,"refractionAmount = LENS_AMOUNT.toPx()","refractionAmount = o.amount.dp.toPx()")
sub(pill,"                        chromaticAberration = true,","                        depthEffect = o.depth,\n                        chromaticAberration = o.spectrum,")
sub(pill,"            highlight = {","""            onDrawSurface = {
                // Keep excluded icons sharp above the refracted body.
                val coords=backdrop.lastPosition
                if (active && !options.bendIcons && coords != null && coords.isAttached) {
                    val scope=this
                    with(tabRow) { scope.drawBackdrop(scope,coords,null) }
                }
            },
            highlight = {""")
sub(pill,"if (alpha > 0f) Highlight.","if (o.highlight && alpha > 0f) Highlight.")
sub(pill,"if (alpha > 0f) PILL_SHADOW","if (o.shadow && alpha > 0f) PILL_SHADOW")
sub(pill,"private val LENS_HEIGHT = 12.dp\nprivate val LENS_AMOUNT = 14.dp\n","")
sub(pill,"    private val tabs: Backdrop,","    private val tabs: Backdrop,\n    private val useBar: Boolean,\n    private val useTabs: Boolean,")
sub(pill,"    override val isCoordinatesDependent: Boolean = true","    var lastPosition: LayoutCoordinates? = null\n    override val isCoordinatesDependent: Boolean = true")
sub(pill,"        with(page) { drawBackdrop","        lastPosition=coordinates\n        with(page) { drawBackdrop")
sub(pill,"        with(bar) { drawBackdrop","        if (useBar) with(bar) { drawBackdrop")
sub(pill,"        with(tabs) { drawBackdrop","        if (useTabs) with(tabs) { drawBackdrop")

# Keep direction in each AnimatedContent state so changing the current tab
# cannot change the outgoing page's identity during an interrupted transition.
add_imports(activity, "com.music.bitchord.data.settings.DockLayout",
            "com.music.bitchord.data.settings.pageDirection",
            "com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarInlineBehavior",
            "androidx.compose.ui.platform.LocalLayoutDirection")
sub(activity, "class MainActivity : AppCompatActivity() {","""private data class PageFrame(val page:AppDestination, val tab:Int, val depth:Int)

class MainActivity : AppCompatActivity() {""")
sub(activity,"    val navBarScroll = rememberFloatingTabBarScrollConnection()", """    val options by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val glassDock = glassActive && options.layout != DockLayout.Classic
    val topDock = glassDock && options.topDock
    val dockAlignment = if (topDock) Alignment.TopCenter else Alignment.BottomCenter
    val mirroredPages = LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val navBarScroll = rememberFloatingTabBarScrollConnection(inlineBehavior =
        if (options.layout == DockLayout.Adaptive) FloatingTabBarInlineBehavior.OnScrollDown
        else FloatingTabBarInlineBehavior.Never)
    var dockReserve by remember { mutableIntStateOf(0) }""")
sub(activity,"                Box(Modifier.weight(1f).fillMaxHeight()) {\n                    AnimatedContent(","""                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val topSpace = if(topDock) with(LocalDensity.current) { dockReserve.toDp() } else 0.dp
                    Box(Modifier.fillMaxSize().padding(top=topSpace)) {
                    AnimatedContent(""")
sub(activity,"                        targetState = when {\n                            visibleEntry", """                        targetState = PageFrame(when {
                            visibleEntry""")
region(activity, "                            else -> AppDestination.Tab(selectedTab)", "                        modifier = Modifier\n                            .hazeSource(hazeState)", """                            else -> AppDestination.Tab(selectedTab)
                        },selectedTab,navigator.entries.size+detailStack.size),
                        contentKey = { it.page.key },
                        transitionSpec = {
                            val from=initialState
                            val to=targetState
                            if (reducePlayerMotion || !options.slides || from.page.key==to.page.key) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val sign=pageDirection(from.tab,to.tab,from.depth,to.depth,mirroredPages)
                                val curve=androidx.compose.animation.core.CubicBezierEasing(.22f,.8f,.22f,1f)
                                androidx.compose.animation.slideInHorizontally(tween(options.slideMs,easing=curve)) {
                                    it*sign
                                } togetherWith androidx.compose.animation.slideOutHorizontally(tween(options.slideMs,easing=curve)) {
                                    -it*sign
                                }
                            }
                        },
""")
sub(activity, '                        label = "content",\n                    ) { destination ->','''                        label = "content",
                    ) { frame ->
                        val destination=frame.page''')
sub(activity,"                    // Whichever bar is drawing reports", "                    } // page and its top controls\n\n                    // Whichever bar is drawing reports")
sub(activity,"                        barsHeight = { floatingBarsHeight.intValue },\n                        modifier = Modifier.align(Alignment.BottomCenter),","""                        barsHeight = { floatingBarsHeight.intValue },
                        modifier = Modifier.align(dockAlignment),""")
sub(activity,"                    if (glassActive) Column(\n                        modifier = Modifier\n                            .align(Alignment.BottomCenter)","""                    if (glassDock) Column(
                        modifier = Modifier
                            .align(dockAlignment)""")
sub(activity,"                            .onSizeChanged { floatingBarsHeight.intValue = it.height },\n                    ) {\n                        QueueActionNoticeHost(queueNotice)\n                        // Liquid glass", """                            .onSizeChanged { floatingBarsHeight.intValue = it.height }
                            .then(if(topDock) Modifier.statusBarsPadding()
                                .onSizeChanged { dockReserve=it.height }.padding(vertical=6.dp) else Modifier),
                    ) {
                        QueueActionNoticeHost(queueNotice)
                        // Liquid glass""")
sub(activity, "                        FloatingBottomBar(\n","""                        CompositionLocalProvider(LocalLiquidGlassEnabled provides false) {
                        FloatingBottomBar(
""")
sub(activity,"                            onActiveTabTap = onActiveTabTap,\n                        )\n                    }","""                            onActiveTabTap = onActiveTabTap,
                        )
                        }
                    }""")
print("Native glass editor, original dock renderer and directional slides installed.")

classic = c / "FloatingBottomBar.kt"
add_imports(classic, "androidx.compose.ui.draw.shadow")
sub(classic, "    val redAccent = Color(0xFFE53935)", """    val dockPrefs by AppSettings.glassOptions.collectAsStateWithLifecycle()
    val redAccent = dockPrefs.accent?.let { Color(it or 0xff000000.toInt()) } ?: glassContentColor()
    val halo = dockPrefs.glowColor?.let { Color(it or 0xff000000.toInt()) } ?: redAccent""")
sub(classic,"val iconBaseTint = if (useGlass) glassTint else MaterialTheme.colorScheme.onSurface",
    "val iconBaseTint = dockPrefs.icons?.let { Color(it or 0xff000000.toInt()) } ?: glassTint")
sub(classic,"            .padding(bottom = NAV_BAR_LIFT)", """            .padding(bottom = NAV_BAR_LIFT)
            .then(if(dockPrefs.glow) Modifier.shadow(16.dp,pillShape,clip=false,
                ambientColor=halo,spotColor=halo) else Modifier)""")

# Keep the interaction changes as a reviewable Kotlin diff against the pinned
# post-branding tree. No additional audio suite or microphone access is installed.
import subprocess
subprocess.run(
    ["git", "apply", "--whitespace=error", "--directory=" + project.name,
     str(root.parent / "tools/controls-2027.patch")],
    cwd=project.parent, check=True,
)
print("Installed anchored menus, glass controls, lyrics motion and artist recommendations.")

subprocess.run(
    ["git", "apply", "--whitespace=error", "--directory=" + project.name,
     str(root.parent / "tools/elastic-motion.patch")],
    cwd=project.parent, check=True,
)
print("Installed spring-driven menus and ripple-free player controls.")

subprocess.run(
    ["git", "apply", "--whitespace=error", "--directory=" + project.name,
     str(root.parent / "tools/live-glass.patch")],
    cwd=project.parent, check=True,
)
print("Installed anchored glass, continuous dock tracking and floating audio output.")
