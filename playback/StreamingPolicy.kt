package com.music.bitchord.data.sources

import com.music.bitchord.data.settings.AudioQuality

/** Streaming only. Preserve stored ceilings, the offline library and download preferences. */
internal object StreamingPolicy {
    fun external(kind: SourceKind) = kind.isUserAdded && kind.canServeLossless

    fun configured(configs: List<SourceConfig>) =
        configs.any { it.enabled && it.isComplete && external(it.kind) }

    // MEDIUM is the uncapped native YouTube tier. HIGH historically meant JioSaavn.
    fun quality(saved: AudioQuality, hasAddon: Boolean): AudioQuality = when {
        saved == AudioQuality.LOW -> AudioQuality.LOW
        saved == AudioQuality.LOSSLESS && hasAddon -> AudioQuality.LOSSLESS
        else -> AudioQuality.MEDIUM
    }

    fun request(saved: AudioQuality, hasAddon: Boolean): StreamRequest = when (val tier = quality(saved, hasAddon)) {
        AudioQuality.LOSSLESS -> StreamRequest.Lossless
        AudioQuality.LOW -> StreamRequest.Capped(tier.maxKbps)
        else -> StreamRequest.Best
    }

    fun options(hasAddon: Boolean) = buildList {
        add(AudioQuality.MEDIUM)
        if (hasAddon) add(AudioQuality.LOSSLESS)
        add(AudioQuality.LOW)
    }

    fun allowedForYouTube(kind: SourceKind, quality: AudioQuality) =
        kind == SourceKind.YOUTUBE || (quality == AudioQuality.LOSSLESS && external(kind))
}
