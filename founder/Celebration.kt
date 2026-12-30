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
    val appId:String?=null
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
            val playlist=label(data,"playlist_id",128,old.playlistId)
            require(playlist.isEmpty() || playlist.matches(Regex("[A-Za-z0-9_-]{8,128}")))
            return Celebration(label(data,"greeting",40,old.title),label(data,"signature",30,old.signature),
                label(data,"tap_hint",18,old.hint),flag("preview_home",old.homePreview),
                flag("fireworks",old.fireworks),flag("playlist_enabled",old.music),
                flag("stories_enabled",old.stories),playlist)
        }
    }
}
