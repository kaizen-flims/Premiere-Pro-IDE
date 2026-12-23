package com.music.bitchord.ui.replay.year

import android.graphics.Canvas as NativeCanvas
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.util.LruCache
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.lifecycle.repeatOnLifecycle
import com.music.bitchord.data.backup.LiveConfig
import com.music.bitchord.data.backup.LivePolicy
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.ReplayYearData
import java.time.YearMonth
import kotlin.math.sin

private fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p

@Composable
internal fun amberPhase(start: Float = 0f): State<Float> {
    val reduced by com.music.bitchord.data.settings.AppSettings.reduceAnimation.collectAsState()
    if (reduced) return rememberUpdatedState(start)
    val cycle = rememberInfiniteTransition(label = "Encore light")
    return cycle.animateFloat(start, start + 6.283185f, infiniteRepeatable(tween(7800, easing = LinearEasing)), label = "Amber")
}

internal fun NativeCanvas.amber(w: Float, h: Float, phase: Float, shade: Boolean) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    drawColor(0xfffd9d25.toInt())
    fun glow(x: Float, y: Float, r: Float, color: Int) {
        p.shader = RadialGradient(w*x, h*y, w*r, color, color and 0xffffff, Shader.TileMode.CLAMP)
        drawRect(0f, 0f, w, h, p)
    }
    glow(.78f + .26f*sin(phase), .75f, .85f, 0xffffb900.toInt())
    glow(.17f, .48f + .25f*sin(phase), .72f, 0xdfff722d.toInt())
    if (!shade) {
        glow(.92f, .13f, .62f, 0xffff762f.toInt())
        glow(.28f, 1f, .62f, 0xffffbd00.toInt())
        return
    }
    p.shader = LinearGradient(0f, h*.65f, 0f, h, 0, 0x790e0810, Shader.TileMode.CLAMP)
    drawRect(0f, h*.65f, w, h, p)
    val arc = Path().apply {
        moveTo(w*.27f, h*.36f)
        cubicTo(w*.64f, h*.38f, w*.88f, h*(.38f + .025f*sin(phase)), w*.985f, h*.184f)
    }
    p.style = Paint.Style.STROKE
    p.strokeCap = Paint.Cap.ROUND
    fun stroke(width: Float, color: Int, center: Float) {
        p.shader = RadialGradient(w*center, h*.32f, w*.34f, color, color and 0xffffff, Shader.TileMode.CLAMP)
        p.strokeWidth = w*width
        drawPath(arc, p)
    }
    for (i in 12 downTo 1) stroke(.006f*i, 0x36ff3650, .76f)
    for (i in 6 downTo 1) stroke(.004f*i, 0x56fffff8, .77f + sin(phase)*.09f)
}

// Cache one transparent glyph mask per year. Software mask filtering also
// works on API 26. Overlapping gradients feather the halo into the sharp
// stroke over the curved shoulders of the digits, without a clipping seam.
private val numerals = LruCache<Int, Bitmap>(3)

private fun yearInk(year: Int, regular: Typeface): Bitmap {
    numerals.get(year)?.let { return it }
    val bitmap = Bitmap.createBitmap(800,500,Bitmap.Config.ARGB_8888)
    val canvas = NativeCanvas(bitmap)
    val label = year.shortYear()
    val glyph = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = regular
        textSize = 555f
        letterSpacing = -.045f
        textScaleX = 700f / measureText(label).coerceAtLeast(1f)
    }
    fun veil(blur: Float, from: Float, to: Float, a: Int, b: Int) {
        glyph.maskFilter = if (blur > 0) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
        glyph.shader = LinearGradient(0f, from, 0f, to,
            (a shl 24) or 0xfff6e8, (b shl 24) or 0xfff6e8, Shader.TileMode.CLAMP)
        canvas.drawText(label,50f,450f,glyph)
    }
    veil(22f, 24f, 212f, 125, 0)
    veil(10f, 66f, 235f, 213, 0)
    veil(4f, 98f, 240f, 120, 0)
    veil(0f, 56f, 216f, 0, 255)
    numerals.put(year,bitmap)
    return bitmap
}

// The resting card and the window overlay use the same drawing code. During
// motion the lazy-list item reserves its height but draws no pixels.
internal fun NativeCanvas.lettering(
    bounds: RectF, width: Float, top: Float, t: Float, year: Int,
    bold: Typeface, regular: Typeface, caption: String
) {
    val w = bounds.width()
    val h = bounds.height()
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; color = -1; letterSpacing = -.045f }
    val targetSize = width*.066f
    paint.textSize = targetSize
    val x = width*.146f
    val yearX = x + paint.measureText("Encore ") + .003f*width
    val baseline = top + width*.15f
    paint.textSize = mix(w*.131f, targetSize, t)
    drawText("Encore", mix(bounds.left+w*.044f, x, t), mix(bounds.top+h*.296f, baseline, t), paint)
    val size = mix(w*.555f, targetSize, t)
    val y = mix(bounds.top+h*.708f, baseline, t)
    val left = mix(bounds.left+w*.035f, yearX, t)
    val sx = mix(w*.70f, width*.104f, t)/700f
    val sy = size/555f
    val dst = RectF(left-50f*sx, y-450f*sy, left+750f*sx, y+50f*sy)
    paint.isFilterBitmap = true
    drawBitmap(yearInk(year,regular),null,dst,paint)
    if (t >= .3f) return
    paint.alpha = (255*(1-t/.3f)).toInt()
    paint.typeface = regular
    paint.textScaleX = 1f
    paint.letterSpacing = .012f
    paint.textSize = w*.039f
    paint.textAlign = Paint.Align.CENTER
    val limit = w*.75f
    val words = caption.split(" ")
    val split = if (paint.measureText(caption) <= limit) words.size else
        (1 until words.size).minByOrNull {
            kotlin.math.abs(paint.measureText(words.take(it).joinToString(" ")) - paint.measureText(caption)/2)
        } ?: words.size
    fun line(s: String, ratio: Float) {
        drawText(TextUtils.ellipsize(s, paint, limit, TextUtils.TruncateAt.END).toString(),
            bounds.centerX(), bounds.top+h*ratio, paint)
    }
    line(words.take(split).joinToString(" "), if (split < words.size) .903f else .935f)
    if (split < words.size) line(words.drop(split).joinToString(" "), .947f)
}

@Composable
internal fun EncoreHome(state: EncoreState, year: ReplayYearData) {
    val preview = LocalContext.current.packageName == LivePolicy.PREVIEW_PACKAGE
    var inView by remember { mutableStateOf(false) }
    if (preview && inView && !state.opened) {
        val ready by com.music.bitchord.data.settings.AppSettings.onboardingComplete.collectAsState()
        val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        if (ready) LaunchedEffect(owner) {
            owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                // Only unlock the network request. The server determines visibility.
                kotlinx.coroutines.delay(10_000L)
                LiveConfig.startPreviewFetch()
            }
        }
    }
    val resources = LocalContext.current.resources
    val bold = remember { resources.getFont(R.font.sf_pro_display_semibold) }
    val regular = remember { resources.getFont(R.font.sf_pro_display_regular) }
    val caption = remember(year) { year.summary.caption }
    Box(Modifier.fillMaxWidth().padding(bottom = 18.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
        val card = Modifier.fillMaxWidth(.882f).aspectRatio(.75f)
            .onGloballyPositioned {
                if (preview) inView = it.boundsInWindow().height >= it.size.height * .5f
                val pos = it.positionInRoot()
                state.origin = Rect(pos.x, pos.y, pos.x+it.size.width, pos.y+it.size.height)
            }
        if (state.opened) Spacer(card) else {
            val phase = amberPhase(state.phase)
            Canvas(card.semantics { contentDescription = "Open Encore ${year.year}, $caption" }
                .clickable(role = Role.Button) { state.phase = phase.value; state.opened = true }) {
                val c = drawContext.canvas.nativeCanvas
                val box = RectF(0f, 0f, size.width, size.height)
                c.save()
                c.clipPath(Path().apply { addRoundRect(box, size.width*.035f, size.width*.035f, Path.Direction.CW) })
                c.amber(size.width, size.height, phase.value, true)
                c.lettering(box, size.width, 0f, 0f, year.year, bold, regular, caption)
                c.restore()
            }
        }
    }
}

@Composable
internal fun EncoreHost(state: EncoreState, pauseMusic: () -> Unit, play: (List<Song>, Int) -> Unit) {
    if (!state.opened) return
    val home = state.home ?: return
    var closing by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf(home) }
    var month by remember { mutableStateOf<YearMonth?>(null) }
    val highlights = remember(data, month) { Highlights(data, month) }
    var reel by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<Moment?>(null) }
    var replayKey by remember { mutableIntStateOf(0) }
    val motion = remember { Animatable(0f) }
    val dashboardVisible by remember { derivedStateOf { motion.value >= .56f } }
    val moving by remember { derivedStateOf { motion.value < 1f } }
    val reduceMotion by com.music.bitchord.data.settings.AppSettings.reduceAnimation.collectAsState()
    val phase = amberPhase(state.phase)
    val resources = LocalContext.current.resources
    val bold = remember { resources.getFont(R.font.sf_pro_display_semibold) }
    val regular = remember { resources.getFont(R.font.sf_pro_display_regular) }
    val origin = remember { state.origin }
    val caption = remember { home.summary.caption }
    var root by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    LaunchedEffect(closing) {
        if (reduceMotion) {
            motion.snapTo(if (closing) 0f else 1f)
            if (closing) state.opened = false
        } else if (closing) {
            motion.animateTo(0f, tween((motion.value*540).toInt(), easing = FastOutSlowInEasing))
            state.phase = phase.value
            state.opened = false
        } else motion.animateTo(1f, tween(OPEN_MS, easing = LinearEasing))
    }
    BackHandler {
        when {
            share != null -> share = null
            reel -> reel = false
            else -> closing = true
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { root = it.positionInRoot() }
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        val w = maxWidth
        val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        val safe = with(androidx.compose.ui.platform.LocalDensity.current) { top.toPx() }
        if (dashboardVisible) {
            // Occlude the feed completely while the two backgrounds blend.
            Spacer(Modifier.fillMaxSize().background(ink))
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = dashboardReveal(motion.value) }) {
                EncoreDashboard(highlights, state.years,
                    onYear = { data = it; month = null }, onMonth = { month = it },
                    onReel = { pauseMusic(); replayKey++; reel = true },
                    onShare = { share = Moment.YEAR },
                    onPlay = { play(highlights.queue, it); closing = true },
                    onBack = { closing = true })
                Icon(painterResource(R.drawable.ic_logo), "PodiumAir", tint = Color.White,
                    modifier = Modifier.padding(start = w*.059f, top = top + w*.086f).size(w*.075f))
            }
        }
        // Decorative only. A full-window accessibility node would hide all
        // dashboard controls from TalkBack, even after the backdrop fades.
        Canvas(Modifier.fillMaxSize()) {
            val p = motion.value
            val t = openingStep(p,.025f,.94f)
            val c = drawContext.canvas.nativeCanvas
            val from = origin.translate(androidx.compose.ui.geometry.Offset(-root.x, -root.y))
            if (p < 1f) {
                val b = openingStep(p,0f,.56f)
                val box = RectF(mix(from.left,0f,b), mix(from.top,0f,b),
                    mix(from.right,size.width,b), mix(from.bottom,size.height,b))
                val radius = from.width*.035f*(1f-b)
                c.save()
                c.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
                c.translate(box.left, box.top)
                val layer = c.saveLayerAlpha(0f,0f,box.width(),box.height(),(255*(1f-dashboardReveal(p))).toInt())
                c.amber(box.width(), box.height(), phase.value, true)
                c.restoreToCount(layer)
                c.restore()
            }
            c.lettering(RectF(from.left,from.top,from.right,from.bottom), size.width, safe, t,
                if (closing) home.year else data.year, bold, regular, caption)
        }
        if (moving) Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
        if (reel || share != null) key(replayKey) {
            EncoreReel(highlights, reel, share, onShare = { share = it },
                onClose = { if (share != null) share = null else reel = false })
        }
    }
}
