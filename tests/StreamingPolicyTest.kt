package com.music.bitchord.data.sources

import com.music.bitchord.data.settings.AudioQuality
import org.junit.Test

class StreamingPolicyTest {
    private val addon = SourceConfig(kind = SourceKind.ADDON, baseUrl = "https://example.invalid")
    private val defaults = listOf(SourceConfig(kind = SourceKind.YOUTUBE),
        SourceConfig(kind = SourceKind.JIOSAAVN, enabled = true))

    @Test fun noImplicitLosslessEvenAfterUpgrade() {
        for (saved in AudioQuality.entries) {
            val actual = StreamingPolicy.quality(saved, false)
            check(actual == if (saved == AudioQuality.LOW) AudioQuality.LOW else AudioQuality.MEDIUM)
            check(SourceKind.entries.filter { StreamingPolicy.allowedForYouTube(it, actual) } ==
                listOf(SourceKind.YOUTUBE))
        }
        check(AudioQuality.MEDIUM.maxKbps == Int.MAX_VALUE)
        check(AudioQuality.LOSSLESS !in StreamingPolicy.options(false))
    }

    @Test fun disabledOrUnconfiguredSourcesDoNotUnlockUpgrades() {
        check(!StreamingPolicy.configured(defaults))
        check(!StreamingPolicy.configured(defaults + addon.copy(enabled = false)))
        check(!StreamingPolicy.configured(defaults + addon.copy(baseUrl = "  ")))
        check(!StreamingPolicy.configured(defaults + addon.copy(kind = SourceKind.MODULE)))
    }

    @Test fun onlyUserAddedSourcesCanUpgrade() {
        check(StreamingPolicy.configured(defaults + addon))
        check(StreamingPolicy.configured(defaults + addon.copy(kind = SourceKind.CUSTOM_MODULE)))
        check(AudioQuality.LOSSLESS in StreamingPolicy.options(true))
        check(StreamingPolicy.quality(AudioQuality.LOSSLESS, true) == AudioQuality.LOSSLESS)
        check(StreamingPolicy.allowedForYouTube(SourceKind.ADDON, AudioQuality.LOSSLESS))
        check(!StreamingPolicy.allowedForYouTube(SourceKind.JIOSAAVN, AudioQuality.LOSSLESS))
        check(!StreamingPolicy.allowedForYouTube(SourceKind.MODULE, AudioQuality.LOSSLESS))
    }

    @Test fun explicitNativeQualityAndDataSaverStaySelected() {
        for (tier in listOf(AudioQuality.LOW, AudioQuality.MEDIUM)) {
            check(StreamingPolicy.quality(tier, true) == tier)
            check(!StreamingPolicy.allowedForYouTube(SourceKind.ADDON, tier))
        }
    }

    @Test fun noAddonRequestIsBestWithoutNetworkAccess() {
        check(StreamingPolicy.request(AudioQuality.LOSSLESS, false) == StreamRequest.Best)
        check(StreamingPolicy.request(AudioQuality.HIGH, false) == StreamRequest.Best)
        check(StreamingPolicy.request(AudioQuality.LOSSLESS, true) == StreamRequest.Lossless)
        check(StreamingPolicy.request(AudioQuality.LOW, true) == StreamRequest.Capped(64))
    }
}
