package com.music.bitchord.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.encore_26
import org.jetbrains.compose.resources.painterResource

/**
 * The exact supplied Encore ’26 artwork. The artwork is used as-is:
 * no recreated typography, gradient, trail, overlay, or crop.
 */
@Composable
fun EncoreHomeCard(badge: ReplayYearBadge, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1157f / 1536f)
            .clickable(role = Role.Button) { badge.onOpen() }
            .semantics { contentDescription = badge.contentDescription },
    ) {
        Image(
            painter = painterResource(Res.drawable.encore_26),
            contentDescription = "Podium Encore 2026",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
