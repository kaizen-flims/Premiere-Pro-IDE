package com.music.bitchord.data.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class DockLayout { Adaptive, Expanded, Compact, Classic }

@Serializable
enum class GlassFinish { Liquid, Frosted, Clear, Solid;
    val blurs get() = this == Liquid || this == Frosted
    val bends get() = this == Liquid || this == Clear
}

@Serializable
data class GlassOptics(
    val radius: Int = 50,
    val blur: Int = 8,
    val height: Int = 24,
    val amount: Int = 24,
    val tint: Int = 40,
    val depth: Boolean = true,
    val spectrum: Boolean = true,
    val vibrancy: Boolean = true,
    val highlight: Boolean = true,
    val shadow: Boolean = true,
    val finish: GlassFinish = GlassFinish.Liquid,
) {
    fun bounded(lens: Boolean = false) = copy(
        radius=radius.coerceIn(0,50), blur=blur.coerceIn(0,if(lens) 24 else 32),
        height=height.coerceIn(0,if(lens) 32 else 48), amount=amount.coerceIn(0,if(lens) 32 else 48),
        tint=tint.coerceIn(0,100))
    val refracts get() = finish.bends && height > 0 && amount > 0
}

@Serializable
data class GlassPreferences(
    val layout: DockLayout = DockLayout.Adaptive,
    val top: Boolean = false,
    val glow: Boolean = false,
    val accent: Int? = null,
    val glowColor: Int? = null,
    val icons: Int? = null,
    val bar: GlassOptics = GlassOptics(),
    val surfaces: GlassOptics = GlassOptics(),
    val lens: GlassOptics = GlassOptics(blur=0,height=12,amount=14,tint=14,depth=false,vibrancy=false),
    val lensEnabled: Boolean = true,
    val bendIcons: Boolean = true,
    val bendBar: Boolean = true,
    val slides: Boolean = true,
    val slideMs: Int = 360,
) {
    val topDock get() = top && layout != DockLayout.Classic
    fun bounded() = copy(bar=bar.bounded(),surfaces=surfaces.bounded(),lens=lens.bounded(true),
        accent=accent?.and(0xffffff),glowColor=glowColor?.and(0xffffff),icons=icons?.and(0xffffff),slideMs=slideMs.coerceIn(180,600))
    fun encode() = codec.encodeToString(bounded())
    companion object {
        private val codec = Json { ignoreUnknownKeys=true; coerceInputValues=true; encodeDefaults=true }
        fun decode(text: String?): GlassPreferences =
            if (text.isNullOrBlank()) GlassPreferences()
            else runCatching { codec.decodeFromString<GlassPreferences>(text).bounded().let { old ->
                // v1 encoded the default red even when the user never chose a colour.
                if (!text.contains("\"glowColor\"") && old.accent == 0xe53935)
                    old.copy(accent=null, glowColor=if(old.glow) old.accent else null)
                else old
            } }.getOrDefault(GlassPreferences())
    }
}

// The remembered tab remains meaningful when a detail screen covers it.
// Popping within one tab reverses the push. In RTL the physical direction flips.
fun pageDirection(fromTab: Int, toTab: Int, fromDepth: Int, toDepth: Int, rtl: Boolean): Int {
    val forward = if (fromTab != toTab) toTab > fromTab else toDepth >= fromDepth
    return if (forward != rtl) 1 else -1
}
