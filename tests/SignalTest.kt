package com.music.bitchord.suite

import java.io.*

fun main(){
    for(p in Probe.entries) {
        val data=probeSamples(p,1.0)
        check(data.size==96000*p.seconds)
        check(data.max() in 5000..5243)
        check(data.first()==0.toShort() && data.last()==0.toShort())
        for(i in data.indices step 2) when(p){
            Probe.Left -> check(data[i+1].toInt()==0)
            Probe.Right -> check(data[i].toInt()==0)
            else -> check(data[i]==data[i+1])
        }
    }
    val stats=Stats()
    listOf(Short.MIN_VALUE,Short.MAX_VALUE,0.toShort()).forEach(stats::add)
    check(stats.rails==2L && stats.peak==32768)
    val f=File.createTempFile("probe",".wav")
    try {
        RandomAccessFile(f,"rw").use {
            it.seek(44)
            it.write(ByteArray(96000))
            it.finishWave(48000,1)
        }
        javax.sound.sampled.AudioSystem.getAudioInputStream(f).use {
            check(it.format.channels==1 && it.frameLength==48000L && it.format.sampleRate==48000f)
        }
    } finally { f.delete() }
    println("Probe routing, ramps, peak counts and WAV round trip passed")
}
