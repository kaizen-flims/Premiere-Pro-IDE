package com.music.bitchord.ui.replay.year

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.toImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.content.Intent
import android.graphics.Bitmap
import com.music.bitchord.ui.replay.ShareAction
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.saveToGallery
import java.util.Locale

/**
 * Apple Replay-style final selection page. Up to six individual 9:16 cards
 * can be selected and exported as separate image attachments.
 */
@Composable
fun EncoreShareSelectionSheet(
    year: ReplayYear,
    slides: List<YearSlide>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected = remember(slides) { slides.toMutableStateList() }
    val bitmaps = remember { mutableStateMapOf<YearSlide, Bitmap>() }
    var saving by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Share your year in music.",
                color = Color.White,
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Select up to 6 cards.",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
            )
        }

        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.height(214.dp),
        ) {
            itemsIndexed(slides, key = { _, slide -> slide.name }) { _, slide ->
                val isSelected = slide in selected
                EncoreShareThumbnail(
                    year = year,
                    slide = slide,
                    selected = isSelected,
                    onBitmapReady = { bitmaps[slide] = it },
                    onClick = {
                        if (isSelected) {
                            selected.remove(slide)
                        } else if (selected.size < 6) {
                            selected.add(slide)
                        }
                    },
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${selected.size} of 6 selected",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "9:16 STORY CARDS",
                color = Color.White.copy(alpha = 0.40f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
        }

        val allReady = selected.isNotEmpty() && selected.all { bitmaps.containsKey(it) } && !saving && !sharing
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShareAction(
                label = if (saved) "Saved" else "Share Image",
                icon = if (saved) Icons.Rounded.Check else Icons.Rounded.IosShare,
                accent = true,
                enabled = allReady,
                busy = sharing,
                busyLabel = "Preparing",
                modifier = Modifier.weight(1f),
            ) {
                val images = selected.mapNotNull { bitmaps[it] }
                if (images.size != selected.size) return@ShareAction
                scope.launch {
                    sharing = true
                    val uris = selected.mapIndexedNotNull { index, slide ->
                        val bitmap = bitmaps[slide] ?: return@mapIndexedNotNull null
                        cacheForSharing(
                            context,
                            bitmap,
                            fileName = "podium-encore-${year.year}-${index + 1}-${slide.name.lowercase(Locale.ROOT)}.png",
                        )
                    }
                    if (uris.size == selected.size) {
                        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = "image/png"
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share your Encore"))
                        onDismiss()
                    }
                    sharing = false
                }
            }
            ShareAction(
                label = "Save Image",
                icon = Icons.Rounded.Download,
                accent = false,
                enabled = allReady,
                busy = saving,
                busyLabel = "Saving",
                saved = saved,
                modifier = Modifier.weight(1f),
            ) {
                val images = selected.mapNotNull { bitmaps[it] }
                if (images.size != selected.size) return@ShareAction
                scope.launch {
                    saving = true
                    var allSaved = true
                    selected.forEachIndexed { index, slide ->
                        val bitmap = bitmaps[slide] ?: return@forEachIndexed
                        val ok = saveToGallery(
                            context,
                            bitmap,
                            "podium-encore-${year.year}-${index + 1}-${slide.name.lowercase(Locale.ROOT)}",
                        )
                        allSaved = allSaved && ok
                    }
                    saved = allSaved
                    saving = false
                }
            }
        }

        Text(
            "Share Video",
            color = Color.White.copy(alpha = 0.35f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        )
        Text(
            "Video export will be added separately. Your selected cards are ready as individual story images.",
            color = Color.White.copy(alpha = 0.38f),
            fontSize = 10.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        )
    }
}

@Composable
private fun EncoreShareThumbnail(
    year: ReplayYear,
    slide: YearSlide,
    selected: Boolean,
    onBitmapReady: (Bitmap) -> Unit,
    onClick: () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    var captured by remember(year, slide) { mutableStateOf(false) }

    Box(
        Modifier
            .width(118.dp)
            .fillMaxHeight()
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF27212A))
            .clickable(onClick = onClick),
    ) {
        // Capture the full card canvas at 405 x 720 dp while showing it as a
        // compact preview. The file therefore uses the same card composition.
        EncoreStoryScene(
            year = year,
            slide = slide,
            modifier = Modifier
                .requiredSize(405.dp, 720.dp)
                .graphicsLayer {
                    scaleX = 118f / 405f
                    scaleY = 118f / 405f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
            active = true,
        )

        Box(
            Modifier.align(Alignment.TopEnd).padding(7.dp)
                .size(22.dp).clip(CircleShape)
                .background(if (selected) Color(0xFFB14A5D) else Color.Black.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White,
                    modifier = Modifier.size(14.dp))
            }
        }

        if (selected) {
            Box(Modifier.fillMaxSize().border(2.dp, Color(0xFFDA8390), RoundedCornerShape(10.dp)))
        }
    }

    LaunchedEffect(year, slide) {
        delay(1_300)
        if (!captured) {
            runCatching {
                layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            }.getOrNull()?.let(onBitmapReady)
            captured = true
        }
    }
}
