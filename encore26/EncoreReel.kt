package com.music.bitchord.ui.replay.year

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.replay.loadBitmap
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Composable
private fun Control(icon: ImageVector, label: String, modifier: Modifier, click: () -> Unit) {
    IconButton(onClick = click, modifier = modifier) {
        Box(Modifier.size(36.dp).encoreLens(), contentAlignment = Alignment.Center) {
            Icon(icon,label,Modifier.size(21.dp),tint=Color.White)
        }
    }
}

@Composable
internal fun EncoreReel(h: Highlights, reel: Boolean, share: Moment?, onShare: (Moment) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val renderer = remember(h) { EncoreRenderer(context, h) }
    var loaded by remember(h) { mutableIntStateOf(0) }
    LaunchedEffect(h) {
        val gate = Semaphore(3)
        h.images.forEach { url ->
            launch {
                val bitmap = gate.withPermit { withTimeoutOrNull(6500) {
                    withContext(Dispatchers.IO) { loadBitmap(context, url) }
                } }
                if (bitmap != null) renderer.put(url, bitmap)
                loaded++
            }
        }
    }
    Box(Modifier.fillMaxSize().podiumEnter(PodiumOpen.Page).background(Color.Black).safeDrawingPadding()
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        if (reel) Playback(h, renderer, { loaded }, share != null, onShare)
        if (share != null) ShareCards(h,renderer,loaded,share)
        Control(Icons.Rounded.Close, "Close", Modifier.align(Alignment.TopStart).padding(7.dp), onClose)
        Row(Modifier.align(Alignment.TopCenter).padding(top=21.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_logo), "PodiumAir", Modifier.size(16.dp),tint=Color.White)
            Spacer(Modifier.width(4.dp))
            Label("PodiumAir Encore ${h.year.year.shortYear()}", 12f)
        }
    }
}

@Composable
private fun Playback(h: Highlights, renderer: EncoreRenderer, loaded: () -> Int,
                     sharing: Boolean, onShare: (Moment) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val player = remember { YearClipPlayer(ctx,scope) }
    DisposableEffect(player) { onDispose { player.release() } }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val reduced by AppSettings.reduceAnimation.collectAsState()
    // Welcome, one page per highlight, then a handoff to the share picker.
    // Only a gesture or an explicit button press can turn a page.
    val pager = rememberPagerState(pageCount = { h.scenes.size + 2 })
    val index = pager.settledPage - 1
    val scene = h.scenes.getOrNull(index)
    val frames = remember(h) { h.scenes.map { mutableFloatStateOf(0f) } }
    var muted by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var paused by remember(index) { mutableStateOf(false) }
    val stopped = held || paused || pager.isScrollInProgress || sharing ||
        !lifecycle.isAtLeast(Lifecycle.State.STARTED)
    fun next() {
        if (pager.isScrollInProgress || sharing) return
        val target = (pager.settledPage+1).coerceAtMost(pager.pageCount-1)
        scope.launch {
            if (reduced) pager.scrollToPage(target) else pager.animateScrollToPage(target)
        }
    }
    LaunchedEffect(index) {
        if (index == h.scenes.size) {
            onShare(Moment.YEAR)
            pager.scrollToPage(h.scenes.size)
        }
    }
    LaunchedEffect(h) {
        val gate = Semaphore(2)
        h.scenes.mapNotNull { h.clip(it) }.distinctBy { it.videoId }.forEach { song ->
            launch { gate.withPermit { withTimeoutOrNull(5000) { BestParts.startFor(ctx,song) } } }
        }
    }
    LaunchedEffect(muted) { player.muted = muted }
    LaunchedEffect(stopped) { player.hold(stopped) }
    LaunchedEffect(index) {
        fun clip(m: Moment?) = m?.let { h.clip(it) }?.let { song ->
            val start = BestParts.known(song.videoId)?.startMs ?: 0L
            player.clipFor(song, (start-1500L).coerceAtLeast(0L))
        }
        player.play(clip(scene))
        delay(700)
        player.prime(clip(h.scenes.getOrNull(index+1)))
    }
    LaunchedEffect(index,stopped,reduced) {
        if (scene == null || stopped || reduced) return@LaunchedEffect
        val frame = frames[index]
        var last = withFrameNanos { it }
        while (frame.floatValue < 1f) {
            val now = withFrameNanos { it }
            frame.floatValue = revealFrame(frame.floatValue,now-last,scene)
            last = now
        }
        // Hold the fully readable frame indefinitely. Keep the page position
        // and reveal frame when the user swipes back or closes the share view.
    }
    val scenes = rememberEncoreLens()
    Box(Modifier.fillMaxSize()) {
        VerticalPager(state = pager, userScrollEnabled = !sharing, modifier = Modifier.fillMaxSize().recordEncore(scenes)) { page ->
            val pageScene = h.scenes.getOrNull(page-1)
            if (page == h.scenes.size + 1) {
                Box(Modifier.fillMaxSize().background(ink),contentAlignment = Alignment.Center) {
                    Label("Share your highlights",25f)
                }
            } else {
                Canvas(Modifier.fillMaxSize().graphicsLayer {
                    if (!reduced) {
                        val delta = (pager.currentPage-page)+pager.currentPageOffsetFraction
                        val depth = pageScale(delta)
                        scaleX = depth
                        scaleY = depth
                        alpha = (1f-kotlin.math.abs(delta)*.25f).coerceIn(.7f,1f)
                    }
                }.semantics { contentDescription = pageScene?.title ?: "Welcome to Encore" }
                    .pointerInput(page,sharing,index) {
                        if (!sharing) detectTapGestures(
                            onPress = { held = true; try { tryAwaitRelease() } finally { held = false } },
                            onTap = { if (page == 0) next() else paused = !paused })
                    }) {
                    loaded()
                    val t = if (reduced) .95f else frames.getOrNull(page-1)?.floatValue ?: 0f
                    renderer.draw(drawContext.canvas.nativeCanvas,size.width,size.height,pageScene,t)
                }
            }
        }
        if (scene != null) {
            if (scene != Moment.OUTRO) Column(Modifier.align(Alignment.CenterEnd).padding(end=7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                h.scenes.forEach { m ->
                    val dot by androidx.compose.animation.core.animateDpAsState(
                        if (m == scene) 19.dp else 6.dp,
                        if (reduced) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(.7f,500f),
                        label="Active highlight")
                    Box(Modifier.width(6.dp).height(dot).background(if (m==scene) Color.White else sub.copy(.38f), CircleShape))
                }
            }
            Control(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                if (muted) "Unmute" else "Mute", Modifier.align(Alignment.BottomStart).padding(8.dp)) { muted = !muted }
            Control(Icons.Rounded.IosShare, "Share", Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
                onShare(if (scene == Moment.OUTRO) Moment.RECAP else scene)
            }
            if (paused) Control(Icons.Rounded.PlayArrow,"Resume",Modifier.align(Alignment.Center)) { paused = false }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom=14.dp)
            .podiumEnter(PodiumOpen.Toast).encoreLens(scenes).clickable(onClickLabel = "Next", onClick = ::next)
            .padding(horizontal=14.dp,vertical=9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.KeyboardArrowUp,null,Modifier.size(18.dp),tint=Color.White)
            Spacer(Modifier.width(4.dp))
            Label(if (scene == Moment.OUTRO) "Swipe up to share" else "Swipe up",13f)

        }
    }
}

@Composable
private fun ShareCards(h: Highlights, renderer: EncoreRenderer, loaded: Int, initial: Moment) {
    val pager = rememberPagerState(initialPage = h.cards.indexOf(initial).coerceAtLeast(0), pageCount = { h.cards.size })
    var selected by remember { mutableStateOf(emptySet<Moment>()) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun send(video: Boolean) {
        val cards = h.cards.filter { it in selected }
        val art = renderer.copyArt()
        exporting = true
        message = if (video) "Rendering video…" else "Preparing images…"
        scope.launch {
            try {
                val intent = exportEncore(ctx,h,cards,art,video)
                ensureActive()
                ctx.startActivity(android.content.Intent.createChooser(intent,"Share Encore"))
                message = ""
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                message = if (video) "Couldn’t encode video on this device. Try an image." else "Couldn’t share images."
            } finally { exporting = false }
        }
    }
    val current = h.cards[pager.currentPage]
    val enabled = selected.isNotEmpty() && !exporting && loaded >= h.images.size
    val reduced by AppSettings.reduceAnimation.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize().podiumEnter(PodiumOpen.Sheet)
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
        .background(if (current==Moment.YEAR) Color(0xff404040)
        else Color(current.tone).copy(alpha=.95f).compositeOver(Color.Black))) {
        val viewport = maxWidth
        val width = minOf(viewport*.567f,maxHeight*.30f)
        Column(Modifier.fillMaxSize().padding(top = 56.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            Label("Share your ${if (h.month == null) "year" else "month"} in\nmusic.", 24f, lines=2, center=true)
            Label("Select up to ${h.cards.size} cards.", 13f, color=sub)
            HorizontalPager(state = pager, contentPadding = PaddingValues(horizontal = (viewport-width)/2),
                pageSpacing = viewport*.065f, modifier = Modifier.height(width*16f/9f)) { i ->
                val m = h.cards[i]
                Box(Modifier.fillMaxSize().graphicsLayer {
                    if (!reduced) {
                        val delta = (pager.currentPage-i)+pager.currentPageOffsetFraction
                        val depth = 1f-(1f-pageScale(delta))*2.2f
                        scaleX = depth
                        scaleY = depth
                        rotationY = (delta*8f).coerceIn(-8f,8f)
                        cameraDistance = 20f*density
                    }
                }.podiumFacet(RoundedCornerShape(14.dp),false).clip(RoundedCornerShape(14.dp)).clickable(enabled = !exporting) {
                    selected = if (m in selected) selected-m else selected+m
                }.semantics { contentDescription = m.title + if (m in selected) ", selected" else "" }) {
                    key(loaded) {
                        Canvas(Modifier.fillMaxSize()) {
                            renderer.draw(drawContext.canvas.nativeCanvas,size.width,size.height,m,.94f,true)
                        }
                    }
                    Box(Modifier.align(Alignment.BottomEnd).padding(12.dp).size(23.dp)
                        .encoreLens().border(1.dp,Color.White,CircleShape), contentAlignment = Alignment.Center) {
                        if (m in selected) Icon(Icons.Rounded.Check,"Selected",tint=Color.White)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                h.cards.forEach { Box(Modifier.size(5.dp).background(if (current == it) Color.White else sub.copy(.4f),CircleShape)) }
            }
            if (message.isNotBlank() || loaded < h.images.size) Label(message.ifBlank { "Loading artwork…" },12f,lines=2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(false,true).forEach { video ->
                    Row(Modifier.encoreLens().clickable(enabled = enabled) { send(video) }
                        .padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        val tint = if (enabled) Color.White else sub.copy(.4f)
                        Icon(if (video) Icons.Rounded.Videocam else Icons.Rounded.Image,null,Modifier.size(17.dp),tint=tint)
                        Label(if (video) " Share Video" else " Share Image",14f,color=tint)
                    }
                }
            }
        }
    }
}
