package com.music.bitchord.founder

import kotlinx.serialization.json.*

internal data class Edition(
    val enabled:Boolean=true, val preview:Boolean=true,
    val start:Long=1798741800000L, val end:Long=1799346600000L,
    val hint:String="Something golden awaits. Try tapping the Podium Air logo on your homepage.",
    val hintSeconds:Int=8,
    val message:String="You made a little app I built for myself part of your day. Thank you for listening.",
    val accent:Int=0xEECB89, val dust:Int=96, val revealMs:Int=2150,
    val badge:String="Founder ’27", val pressing:Int=1,
    val event:Celebration=Celebration(),
) {
    fun active(now:Long) = enabled && now in start until end
    fun canPreview(now:Long) = enabled && preview && now<start
    companion object {
        fun decode(body:String,backup:Celebration):Edition {
            require(body.length<=32768)
            val o=Json.parseToJsonElement(body).jsonArray.single().jsonObject
            fun prop(k:String)=o.getValue(k).jsonPrimitive
            fun copy(k:String,max:Int)=prop(k).let {
                require(it.isString && it.content.isNotBlank() && it.content.length<=max &&
                    it.content.none(Char::isISOControl))
                it.content.trim()
            }
            val start=prop("starts_ms").long
            val end=prop("ends_ms").long
            require(start>0 && end>start && end-start<=90L*86400000L)
            val hex=copy("accent",6)
            require(hex.matches(Regex("[0-9a-fA-F]{6}")))
            return Edition(prop("enabled").boolean,prop("preview").boolean,start,end,
                copy("hint",130),prop("hint_seconds").int.coerceIn(3,30),
                copy("message",170),hex.toInt(16),prop("dust").int.coerceIn(0,192),
                prop("reveal_ms").int.coerceIn(900,4500),copy("badge",24),prop("pressing").int.coerceIn(1,2),
                Celebration.decode(o["celebration"]?.jsonObject ?: buildJsonObject {},backup)
                    .copy(appId=o["instagram_app_id"]?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.matches(Regex("[0-9]{5,24}")) }))
        }
    }
}
