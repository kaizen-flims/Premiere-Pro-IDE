package com.music.bitchord.founder

/** A server-defined interval, never anchored to a particular install or fetch. */
internal data class PreviewLabel(val build:Int, val start:Long, val end:Long) {
    fun visible(versionCode:Int, now:Long) = versionCode==build && now in start until end

    companion object {
        const val WEEK=7L*24*60*60*1000
        fun schedule(build:Int, start:Long, until:Long?=null):PreviewLabel? {
            if(build<=0 || start<=0 || start>Long.MAX_VALUE-WEEK) return null
            val end=until ?: (start+WEEK)
            if(end<=start) return null
            return PreviewLabel(build,start,end)
        }
    }
}
