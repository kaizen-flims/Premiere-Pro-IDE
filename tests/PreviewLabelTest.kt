package com.music.bitchord.founder

fun main() {
    val start=1798741800000L
    val week=604800000L
    val preview=checkNotNull(PreviewLabel.schedule(40,start))
    check(!preview.visible(39,start))
    check(!preview.visible(40,start-1))
    check(preview.visible(40,start))
    check(preview.visible(40,start+week-1))
    check(!preview.visible(40,start+week))
    check(!PreviewLabel.schedule(40,start)!!.visible(40,start+week+1))
    check(PreviewLabel.schedule(40,start,start+2*week)!!.visible(40,start+week))
    check(PreviewLabel.schedule(40,start,start)==null)
    check(PreviewLabel.schedule(40,Long.MAX_VALUE)==null)
    check(PreviewLabel.schedule(0,start)==null)
    println("Preview version targeting, cached expiry, boundaries and extension passed.")
}
