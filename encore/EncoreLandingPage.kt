package com.music.bitchord.ui.replay.year

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.lerp

@Composable
fun EncoreLandingPage(year: ReplayYear, onClose: () -> Unit, onEnterReplay: () -> Unit) {
    val opening = remember(year.year) { Animatable(0f) }
    LaunchedEffect(year.year) {
        opening.snapTo(0f)
        opening.animateTo(1f, tween(1_180, easing = FastOutSlowInEasing))
    }
    val revealPage = ((opening.value - 0.68f) / 0.32f).coerceIn(0f, 1f)

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF080808))) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).alpha(revealPage),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PODIUM AIR", color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp)
                    Text("ENCORE", color = Color.White, fontSize = 21.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(year.year.toString(), color = Color.White.copy(alpha = 0.76f),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(16.dp))
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Encore", tint = Color.White)
                }
            }

            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("YOUR YEAR IN MUSIC", color = Color(0xFFFFA52B), fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.4.sp)
                Text("A year worth\nplaying again.", color = Color.White, fontSize = 42.sp,
                    lineHeight = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.8).sp)
                Text("The artists, songs and moments that made ${year.year} yours.",
                    color = Color.White.copy(alpha = 0.64f), fontSize = 15.sp, lineHeight = 22.sp)
            }

            EncoreReplayEntryCard(year = year, onClick = onEnterReplay)

            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("MADE OF YOUR LISTENING", color = Color.White.copy(alpha = 0.48f),
                    fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Every play left a trace.", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Take the full journey through your most-played artists, songs, albums, genres and the little patterns hidden in your year.",
                    color = Color.White.copy(alpha = 0.62f), fontSize = 14.sp, lineHeight = 21.sp,
                )
            }
            Spacer(Modifier.height(26.dp))
        }

        if (opening.value < 0.999f) {
            EncoreOpeningMorph(year, opening.value, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun EncoreReplayEntryCard(year: ReplayYear, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(238.dp).clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFFB12B), Color(0xFFFF8615), Color(0xFFDB4B27), Color(0xFF8E2D32)),
                ),
            )
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val path = Path().apply {
                moveTo(size.width * 0.34f, size.height * 0.80f)
                cubicTo(size.width * 0.68f, size.height * 0.98f, size.width * 0.76f, size.height * 0.56f,
                    size.width * 1.04f, size.height * 0.15f)
            }
            drawPath(path, Brush.horizontalGradient(listOf(Color(0xFFFF482E), Color.White.copy(alpha = 0.92f), Color(0xFFFF3D57))),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PODIUM ENCORE", color = Color.White.copy(alpha = 0.84f), fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                Text(year.year.toString(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("REPLAY YOUR YEAR\nIN MUSIC", color = Color.White, fontSize = 28.sp,
                    lineHeight = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
                Text("THE FULL ENCORE EXPERIENCE", color = Color.White.copy(alpha = 0.82f),
                    fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
            }
            Row(
                Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.20f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("PLAY YOUR REPLAY", color = Color.White, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.size(8.dp))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun EncoreOpeningMorph(year: ReplayYear, progress: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val p = progress.coerceIn(0f, 1f)
        val compactWidth = maxWidth - 48.dp
        val compactHeight = compactWidth / 1.72f
        val width = lerp(compactWidth, maxWidth, p)
        val height = lerp(compactHeight, maxHeight, p)
        val top = lerp(maxHeight * 0.168f, 0.dp, p)
        val corner = lerp(28.dp, 0.dp, p)

        Box(
            Modifier.align(Alignment.TopCenter).offset(y = top).size(width = width, height = height)
                .clip(RoundedCornerShape(corner))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFA51A), Color(0xFFFF8814), Color(0xFFB85A12)))),
        ) {
            val artwork = year.data.summary.songs.firstOrNull()?.song?.thumbnailUrl
            if (artwork != null) {
                coil3.compose.AsyncImage(
                    model = artwork, contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(1f - p),
                )
            }
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.28f * (1f - p)), Color.Transparent,
                        Color.Black.copy(alpha = 0.58f * (1f - p))),
                ),
            ))
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.27f)
                .background(Color.White.copy(alpha = 0.14f * (1f - p))))
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.27f).align(Alignment.CenterEnd)
                .background(Color.White.copy(alpha = 0.32f * (1f - p))))

            Text("PODIUM AIR", Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 18.dp).alpha(1f - p),
                color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp)
            Text("ENCORE", Modifier.align(Alignment.TopStart).offset(x = 22.dp, y = lerp(height * 0.31f, 62.dp, p)),
                color = Color.White, fontSize = lerp(32.sp, 38.sp, p), fontWeight = FontWeight.Black,
                letterSpacing = (-1.8).sp)
            Text("’26", Modifier.align(Alignment.Center).alpha(1f - p), color = Color.White.copy(alpha = 0.95f),
                fontSize = 128.sp, lineHeight = 128.sp, fontWeight = FontWeight.Black, letterSpacing = (-8).sp)
            Text("’${year.year.toString().takeLast(2)}",
                Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 22.dp).alpha(p),
                color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            Text("YOUR YEAR IN MUSIC",
                Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 22.dp).alpha(1f - p),
                color = Color.White.copy(alpha = 0.90f), fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.8.sp)
            EncoreLightTrail(Modifier.fillMaxSize().alpha(p))
        }
    }
}

@Composable
private fun EncoreLightTrail(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.37f)
            cubicTo(size.width * 0.57f, size.height * 0.38f, size.width * 0.77f, size.height * 0.40f,
                size.width * 1.03f, size.height * 0.17f)
        }
        drawPath(path, color = Color(0xFFFF3C55).copy(alpha = 0.40f),
            style = Stroke(width = 20.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, color = Color.White.copy(alpha = 0.78f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
    }
}
