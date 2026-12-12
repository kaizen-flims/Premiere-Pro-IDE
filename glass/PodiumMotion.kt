package com.music.bitchord.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

// Shared controls run in both the host and the player windows. The Android
// host owns the capture layers. Never try to capture a layer inside itself.
@Immutable
data class PodiumMaterial(val enabled: Boolean, val motion: Boolean, val blur: Boolean)
val LocalPodiumMaterial = staticCompositionLocalOf { PodiumMaterial(false,false,false) }

object PodiumCurve {
    // Samples from Liquid Glass UI glass-dialog.tsx, CSS linear(), 600 ms.
    private val panel = floatArrayOf(0f,.094f,.303f,.54f,.752f,.914f,1.02f,1.076f,1.094f,
        1.089f,1.07f,1.048f,1.027f,1.011f,1f,.993f,.991f,.991f,.993f,.995f,1f)
    fun dialog(t: Float): Float {
        val x = t.coerceIn(0f,1f)*panel.lastIndex
        val i = x.toInt().coerceAtMost(panel.lastIndex-1)
        return panel[i] + (panel[i+1]-panel[i])*(x-i)
    }
    fun bell(t: Float): Float {
        val f = t.coerceIn(0f,1f)
        return 4f*f*(1f-f)
    }
    fun travel(t: Float): Float = t + .087f*bell(t)
    fun press(width: Float, height: Float, progress: Float): Float =
        1f + progress * min(.08f, 12f / maxOf(1f,width,height))
}

// One optical edge for panels, capsules and dials. Keep the centre clear.
// Caching the brushes avoids reallocating gradients on every spring frame.
private val rim = Brush.linearGradient(listOf(Color.White.copy(.62f),Color.White.copy(.12f),
    Color.White.copy(.035f),Color.White.copy(.28f),Color.White.copy(.42f)))
private val sheen = Brush.verticalGradient(0f to Color.White.copy(.104f),
    .29f to Color.White.copy(.026f),.7f to Color.Transparent,1f to Color.Black.copy(.048f))

fun Modifier.podiumFacet(shape: Shape = CircleShape, lit: Boolean = true): Modifier = composed {
    if (!LocalPodiumMaterial.current.enabled) this
    else this.border(.8.dp,rim,shape).then(if (lit) Modifier.background(sheen,shape) else Modifier)
}

fun Modifier.podiumFill(shape: Shape, fill: Color, transmission: Float = .13f): Modifier = composed {
    val material = LocalPodiumMaterial.current
    if (!material.enabled) this.background(fill,shape)
    else {
        val tint = if (material.blur) fill.copy(alpha = fill.alpha * (1f-transmission)) else fill
        this.border(.8.dp,rim,shape).background(tint,shape).background(sheen,shape)
    }
}

enum class PodiumOpen { Panel, Sheet, Drop, Toast, Field, Page }

fun Modifier.podiumEnter(kind: PodiumOpen = PodiumOpen.Panel): Modifier = composed {
    if (!LocalPodiumMaterial.current.motion) return@composed this
    val phase = remember(kind) { Animatable(0f) }
    LaunchedEffect(phase) {
        if (kind == PodiumOpen.Panel) phase.animateTo(1f,tween(600,easing=LinearEasing))
        else phase.animateTo(1f, spring(dampingRatio = if (kind == PodiumOpen.Drop) .71f else .79f,
            stiffness = if (kind == PodiumOpen.Field) 620f else 340f, visibilityThreshold = .001f))
    }
    this.graphicsLayer {
        val p = phase.value
        if (kind == PodiumOpen.Panel) {
            scaleX = .92f + .08f*PodiumCurve.dialog(p)
            scaleY = scaleX
            alpha = (p*3f).coerceIn(0f,1f)
            return@graphicsLayer
        }
        val tail = 1f-p
        alpha = (p*1.58f).coerceIn(0f,1f)
        transformOrigin = when (kind) {
            PodiumOpen.Drop -> TransformOrigin(.92f,.06f)
            PodiumOpen.Field -> TransformOrigin(1f,.5f)
            PodiumOpen.Toast, PodiumOpen.Sheet -> TransformOrigin(.5f,1f)
            else -> TransformOrigin(.5f,.58f)
        }
        val lift = when (kind) {
            PodiumOpen.Field -> .65f
            PodiumOpen.Drop -> .32f
            PodiumOpen.Sheet -> .045f
            PodiumOpen.Page -> .04f
            PodiumOpen.Toast -> .17f
            PodiumOpen.Panel -> .115f
        }
        scaleX = 1f - tail*lift + .018f*PodiumCurve.bell(p)
        scaleY = 1f - tail*lift*(if (kind == PodiumOpen.Drop) 1.75f else 1.12f)
        translationY = when (kind) {
            PodiumOpen.Field, PodiumOpen.Drop -> 0f
            PodiumOpen.Sheet -> 22.dp.toPx()
            PodiumOpen.Toast -> 28.dp.toPx()
            else -> min(44.dp.toPx(),size.height*.18f)
        } * tail
    }
}

private fun ContentDrawScope.pressFrame(value: Float, point: Offset) {
    if (abs(value) < .0001f || size.minDimension <= 0f || size.minDimension > 150.dp.toPx()) {
        drawContent()
        return
    }
    val p = value.coerceIn(-.35f,1f)
    val k = PodiumCurve.press(size.width/density,size.height/density,p)
    val focus = if (point.isSpecified) point else center
    val shift = (focus - center) * (.014f*p)
    withTransform({
        translate(shift.x,shift.y)
        scale(k,1f-(1f-k)*.82f,center)
    }) {
        this@pressFrame.drawContent()
        if (p > 0f) {
            val radius = (.9f*size.maxDimension).coerceIn(36.dp.toPx(),180.dp.toPx())
            drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(.16f*p),Color.Transparent),
                focus,radius),cornerRadius=CornerRadius(size.minDimension*.46f))
        }
    }
}

// InteractionSource preserves click semantics, keyboard activation and
// cancellation by a surrounding scrollable. No render loop when idle.
data object PodiumPress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Pressure(interactionSource)

    private class Pressure(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val value = Animatable(0f)
        private var origin = Offset.Unspecified
        private var job: Job? = null
        override fun onAttach() {
            coroutineScope.launch {
                value.snapTo(0f)
                source.interactions.collect { event ->
                    if (event !is PressInteraction) return@collect
                    if (event is PressInteraction.Press) origin = event.pressPosition
                    job?.cancel()
                    job = launch {
                        if (event is PressInteraction.Press) value.animateTo(1f,spring(.60f,256f))
                        else {
                            if (event is PressInteraction.Release && value.value < .45f) value.snapTo(.45f)
                            value.animateTo(0f,spring(.60f,256f))
                        }
                    }
                }
            }
        }
        override fun ContentDrawScope.draw() = pressFrame(value.value,origin)
    }
}

// For Material controls that own their own indication. Observe, never consume.
fun Modifier.podiumTouch(enabled: Boolean = true): Modifier = composed {
    if (!enabled || !LocalPodiumMaterial.current.motion) return@composed this
    var down by remember { mutableStateOf(false) }
    val amount = animateFloatAsState(if (down) 1f else 0f,
        spring(.60f,256f),label="Glass press")
    this.graphicsLayer {
        val k = PodiumCurve.press(size.width/density,size.height/density,amount.value)
        scaleX = k
        scaleY = k
    }.pointerInput(Unit) {
        awaitEachGesture {
            val start = awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
            down = true
            try {
                do {
                    val next = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == start.id } ?: break
                } while (next.pressed && (next.position-start.position).getDistance() < viewConfiguration.touchSlop)
            } finally { down = false }
        }
    }
}

fun DrawScope.podiumLens(fraction: Float, progress: Float) {
    if (size.minDimension <= 0f) return
    val p = progress.coerceIn(0f,1.15f)
    val w = min(size.width, (10f + p*33f).dp.toPx())
    val h = (15f + p*11f).dp.toPx()
    val x = (size.width*fraction.coerceIn(0f,1f) - w*.5f).coerceIn(0f,size.width-w)
    val y = (size.height-h)*.5f
    val cr = CornerRadius(min(w,h)/2f)
    val origin = Offset(x,y)
    val bounds = Size(w,h)
    drawRoundRect(Color.Black.copy(.14f),origin+Offset(0f,1.5.dp.toPx()),bounds,cr)
    val alpha = (.95f-.66f*p).coerceIn(.16f,1f)
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(.94f),Color.White.copy(alpha),
        Color.White.copy(.84f)),y,y+h),origin,bounds,cr)
    drawRoundRect(Color.White.copy(.9f),origin,bounds,cr,style=Stroke(.85.dp.toPx()))
}

class PodiumLift(val observer: Modifier, val strength: State<Float>, private val centre: State<Offset>) {
    fun illuminate(scope: DrawScope) = with(scope) {
        val power = strength.value
        if (power > 0f && size.minDimension > 0f) {
            val relative = centre.value
            val source = Offset(relative.x*size.width,relative.y*size.height)
            drawRect(Brush.radialGradient(listOf(Color.White.copy(.12f*power),Color.Transparent),
                source,min(108.dp.toPx(),size.minDimension*1.7f)))
        }
    }
}

@Composable
fun rememberPodiumLift(motion: Boolean): PodiumLift {
    val centre = remember { mutableStateOf(Offset(.5f,.5f)) }
    var pressing by remember(motion) { mutableStateOf(false) }
    val power = animateFloatAsState(if (motion && pressing) 1f else 0f,
        spring(.60f,256f),label="Lens depth")
    val observer = if (!motion) Modifier else Modifier.pointerInput(motion) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
            pressing = true
            try {
                var point = down
                while (point.pressed) {
                    centre.value = Offset(point.position.x/size.width.coerceAtLeast(1),point.position.y/size.height.coerceAtLeast(1))
                    point = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                }
            } finally { pressing = false }
        }
    }
    return PodiumLift(observer,power,centre)
}

fun DrawScope.podiumKnob(at: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(.52f),Color.Transparent,Color.White.copy(.21f)),
        at - Offset(radius*.33f,radius*.3f),radius*1.4f),radius,at)
    drawCircle(Color.White.copy(.52f),radius,at,style=Stroke(.8.dp.toPx()))
}

fun Modifier.podiumInput(shape: Shape): Modifier = composed {
    val material = LocalPodiumMaterial.current
    if (!material.enabled) return@composed this
    var focus by remember { mutableStateOf(false) }
    val t = animateFloatAsState(if (focus) 1f else 0f,
        if (material.motion) spring(.7f,480f) else snap(),label="Field focus")
    this.onFocusChanged { focus = it.hasFocus }.graphicsLayer {
        scaleX = 1f + t.value*.006f
        scaleY = 1f + t.value*.034f
    }.border(if (focus) 1.25.dp else .65.dp, if (focus) Color(0xB5FF565E) else Color.White.copy(.24f),shape)
}

@Immutable
data class KitSpec(
    val kind:String, val items:List<String>, val value:Float,
    val low:Float=0f, val high:Float=1f, val step:Float=1f
) {
    fun accepts(v:Float):Boolean {
        if (!v.isFinite()) return false
        return when (kind) {
            "dock", "tabs" -> v==v.toInt().toFloat() && v.toInt() in items.indices
            "hero", "button" -> v==0f
            "range" -> v in low..high && step>0f
            "switch" -> v==0f || v==1f
            else -> false
        }
    }
}

typealias GlassWidget = @Composable (KitSpec, Modifier, (Float)->Unit, @Composable ()->Unit) -> Unit
val LocalGlassWidget = staticCompositionLocalOf<GlassWidget?> { null }
