package com.music.bitchord.ui.replay.year

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Home -> Encore landing page -> user-started vertical Replay journey. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplayYearHost(year: ReplayYear?, open: Boolean, onClose: () -> Unit) {
    var replayOpen by rememberSaveable { mutableStateOf(false) }
    var landingTransitionPlayed by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf<YearSlide?>(null) }

    LaunchedEffect(open) {
        if (!open) {
            replayOpen = false
            landingTransitionPlayed = false
            sharing = null
        }
    }

    year ?: return

    BackHandler(enabled = open && sharing == null) {
        if (replayOpen) replayOpen = false else onClose()
    }
    BackHandler(enabled = sharing != null) { sharing = null }

    if (open) {
        AnimatedContent(
            targetState = replayOpen,
            transitionSpec = {
                fadeIn(animationSpec = tween(360)) togetherWith
                    fadeOut(animationSpec = tween(240))
            },
            label = "encore-landing-to-replay",
        ) { showReplay ->
            if (showReplay) {
                EncoreScrollStories(
                    year = year,
                    onClose = { replayOpen = false },
                    onShare = { slide -> sharing = slide },
                )
            } else {
                EncoreLandingPage(
                    year = year,
                    onClose = onClose,
                    playOpeningTransition = !landingTransitionPlayed,
                    onEnterReplay = {
                        landingTransitionPlayed = true
                        replayOpen = true
                    },
                )
            }
        }
    }

    sharing?.let { slide ->
        ModalBottomSheet(
            onDismissRequest = { sharing = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            ReplayYearShareSheet(year = year, slide = slide, onDismiss = { sharing = null })
        }
    }
}
