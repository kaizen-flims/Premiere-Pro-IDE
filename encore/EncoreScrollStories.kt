package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.player.MeshPalette

/** A continuous vertically scrolling story, with section reveals driven by scroll position. */
@Composable
fun EncoreScrollStories(year: ReplayYear, onClose: () -> Unit, onShare: (YearSlide) -> Unit) {
    val slides = year.slides
    val listState = rememberLazyListState()
    val reduceMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val firstReveal = remember(year.year) { Animatable(0f) }

    LaunchedEffect(year.year, reduceMotion) {
        firstReveal.snapTo(0f)
        if (reduceMotion) firstReveal.snapTo(SCROLL_REVEAL_MS)
        else firstReveal.animateTo(SCROLL_REVEAL_MS, tween(1_250))
    }

    val currentIndex by remember(listState, slides.size) {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (slides.size - 1).coerceAtLeast(0)) }
    }
    val currentSlide = slides.getOrNull(currentIndex) ?: YearSlide.OPENER

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF070708)).statusBarsPadding().navigationBarsPadding()) {
        val pageHeight = maxHeight
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            itemsIndexed(slides, key = { _, slide -> slide.name }) { index, slide ->
                val pageProgress by remember(listState, index) {
                    derivedStateOf {
                        if (index == 0) {
                            1f
                        } else {
                            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                            if (info == null) 0f
                            else ((listState.layoutInfo.viewportEndOffset.toFloat() - info.offset.toFloat()) /
                                info.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                        }
                    }
                }
                val clock = remember(listState, index, reduceMotion, firstReveal) {
                    SlideClock(
                        elapsed = { if (index == 0) firstReveal.value else pageProgress * SCROLL_REVEAL_MS },
                        reduceMotion = reduceMotion,
                    )
                }
                val base = Color.hsv(slide.hue, 0.66f, 0.72f)
                val secondary = Color.hsv((slide.hue + 44f) % 360f, 0.62f, 0.66f)
                val palette = remember(slide) { MeshPalette(listOf(base, secondary)) }

                Box(
                    Modifier.fillMaxWidth().height(pageHeight).background(
                        Brush.linearGradient(
                            listOf(base.copy(alpha = 0.34f), Color(0xFF101014),
                                secondary.copy(alpha = 0.22f), Color(0xFF080809)),
                        ),
                    ),
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalSlideClock provides clock) {
                        YearSlideContent(slide = slide, year = year, palette = palette)
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("PODIUM AIR", color = Color.White.copy(alpha = 0.56f), fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("ENCORE ${year.year}", color = Color.White, fontSize = 15.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = { onShare(currentSlide) }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.IosShare, contentDescription = "Share this Encore section",
                    tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Encore",
                    tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(2.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    Modifier.fillMaxWidth((currentIndex + 1f) / slides.size.coerceAtLeast(1))
                        .height(2.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.90f)),
                )
            }
            Text(
                "${(currentIndex + 1).toString().padStart(2, '0')} / ${slides.size.toString().padStart(2, '0')}",
                color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

private const val SCROLL_REVEAL_MS = 2_200f
