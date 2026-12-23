package com.music.bitchord.data.backup

import kotlinx.serialization.json.*

internal data class LivePolicy(
    val prefetchTracks: Int = 2,
    val automaticQualitySearch: Boolean = true,
    val liquidGlassAllowed: Boolean = true,
    val announcement: String = "",
    val encoreEnabled: Boolean = true,
) {
    companion object {
        const val CACHE_MS = 24 * 60 * 60 * 1000L
        const val PREVIEW_PACKAGE = "com.dev.podium.air.encore"
        fun channel(packageName: String) = if (packageName == "com.podium.air") 1 else 2

        // A seasonal card must stay retired on first launch and after cache expiry.
        fun defaults(channel: Int) = LivePolicy(encoreEnabled = channel == 2)

        fun decode(body: String, channel: Int): LivePolicy {
            require(body.length <= 8192)
            val row = Json.parseToJsonElement(body).jsonArray.single().jsonObject
            fun value(key: String) = row.getValue(key).jsonPrimitive.also { require(!it.isString) }
            require(channel in 1..2 && value("id").int == channel)
            val count = value("prefetch_tracks").int
            require(count in 0..2)
            val notice = row.getValue("announcement").jsonPrimitive
            require(notice.isString)
            val message = notice.content
            require(message.codePointCount(0, message.length) <= 320 && message.none { it.isISOControl() })
            return LivePolicy(count, value("automatic_quality_search").boolean,
                value("liquid_glass_allowed").boolean, message.trim(), value("encore_enabled").boolean)
        }

        fun cached(body: String?, saved: Long, now: Long, channel: Int): LivePolicy {
            if (body == null || saved <= 0 || now < saved || now - saved >= CACHE_MS) return defaults(channel)
            // Never present an old bulletin on an offline launch.
            return runCatching { decode(body, channel).copy(announcement = "") }.getOrDefault(defaults(channel))
        }
    }
}
