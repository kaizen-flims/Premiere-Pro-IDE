package com.music.bitchord.suite

import java.io.RandomAccessFile
import kotlin.math.*

enum class Probe(val label:String, val hz:Int, val seconds:Int) {
    Left("Left",440,2), Right("Right",440,2), Both("Both",440,2), Speaker("Speaker pulse",165,5)
}

fun probeSamples(probe:Probe, level:Double):ShortArray {
    val frames = 48000 * probe.seconds
    val out = ShortArray(frames * 2)
    for (i in 0 until frames) {
        val edge = minOf(i, frames-1-i, 960)/960.0
        val pulse = if(probe==Probe.Speaker) sin(PI*i/24000).pow(2) else 1.0
        val sample = (32767 * level.coerceIn(0.0,0.16) * edge * pulse *
            sin(2*PI*probe.hz*i/48000)).roundToInt().toShort()
        if(probe!=Probe.Right) out[i*2]=sample
        if(probe!=Probe.Left) out[i*2+1]=sample
    }
    return out
}

class Stats {
    var peak=0
    var rails=0L
    var count=0L
    private var energy=0.0
    fun add(value:Short) {
        val magnitude=abs(value.toInt())
        peak=max(peak,magnitude)
        energy+=magnitude.toDouble()*magnitude
        count++
        if(value==Short.MIN_VALUE || value==Short.MAX_VALUE) rails++
    }
    fun db(value:Double)=if(value==0.0) "−∞" else "%.2f".format(20*log10(value/32768))
    fun summary()="Peak  ${db(peak.toDouble())} dBFS\nRMS  ${db(sqrt(energy/count.coerceAtLeast(1)))} dBFS"
}

fun RandomAccessFile.finishWave(rate:Int, channels:Int) {
    val n=length()-44
    require(n in 1..(0xffffffffL-36) && n%(2*channels)==0L) { "Invalid or oversized WAV data" }
    fun u32(v:Int)=writeInt(Integer.reverseBytes(v))
    fun u16(v:Int)=writeShort(java.lang.Short.reverseBytes(v.toShort()).toInt())
    seek(0)
    writeBytes("RIFF")
    u32((36+n).toInt())
    writeBytes("WAVEfmt ")
    u32(16)
    u16(1)
    u16(channels)
    u32(rate)
    u32(rate*channels*2)
    u16(channels*2)
    u16(16)
    writeBytes("data")
    u32(n.toInt())
}
