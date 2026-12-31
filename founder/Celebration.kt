package com.music.bitchord.founder

import kotlinx.serialization.json.*

internal data class Celebration(
    val title:String="Happy New Year",
    val signature:String="by Prem",
    val hint:String="Tap me!",
    val homePreview:Boolean=true,
    val fireworks:Boolean=true,
    val music:Boolean=true,
    val stories:Boolean=true,
    val playlistId:String="",
    val appId:String?=null,
    val labelWindow:PreviewLabel?=null
) {
    companion object {
        fun decode(data:JsonObject,old:Celebration):Celebration {
            fun flag(key:String,def:Boolean)=data[key]?.jsonPrimitive?.booleanOrNull ?: def
            fun label(o:JsonObject,key:String,limit:Int,fallback:String=""):String {
                val v=o[key]?.jsonPrimitive ?: return fallback
                require(v.isString && v.content.length in 1..limit && v.content.isNotBlank()
                    && v.content.none { it.isISOControl() })
                return v.content.trim()
            }
            // Optional metadata. A missing, disabled or invalid window is stable,
            // including cached campaigns from Android 2.4.6 and older.
            val window=(data["preview_label"] as? JsonObject)?.let { cfg ->
                fun field(key:String)=cfg[key] as? JsonPrimitive
                if(field("enabled")?.booleanOrNull!=true) return@let null
                PreviewLabel.schedule(
                    field("version_code")?.intOrNull ?: return@let null,
                    field("starts_ms")?.longOrNull ?: return@let null,
                    if("ends_ms" in cfg) field("ends_ms")?.longOrNull ?: return@let null else null
                )
            }
            val playlist=label(data,"playlist_id",128,old.playlistId)
            require(playlist.isEmpty() || playlist.matches(Regex("[A-Za-z0-9_-]{8,128}")))
            return Celebration(label(data,"greeting",40,old.title),label(data,"signature",30,old.signature),
                label(data,"tap_hint",18,old.hint),flag("preview_home",old.homePreview),
                flag("fireworks",old.fireworks),flag("playlist_enabled",old.music),
                flag("stories_enabled",old.stories),playlist,labelWindow=window)
        }
    }
}
