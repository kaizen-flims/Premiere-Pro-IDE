package com.music.bitchord.ui.screens

import androidx.compose.runtime.Immutable

/** Home's entry point to the annual Podium Encore story. */
@Immutable
class ReplayYearBadge(
    val year: Int,
    val artworkUrl: String?,
    val contentDescription: String,
    val onOpen: () -> Unit,
)
