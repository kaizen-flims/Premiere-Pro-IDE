package com.music.bitchord.suite

import android.content.Context
import android.media.*
import android.net.Uri
import java.io.*
import java.nio.ByteOrder
import kotlin.math.*
import kotlinx.coroutines.*

fun playProbe(context:Context, probe:Probe, amplitude:Double, job:Job) {
    val manager=context.getSystemService(AudioManager::class.java)!!
    val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener { if(it<0) job.cancel() }.build()
    check(manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { "Audio output busy" }
    try {
        val samples=probeSamples(probe,amplitude)
        val track=AudioTrack.Builder().setAudioAttributes(attrs)
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(max(19200,AudioTrack.getMinBufferSize(48000,12,2))).build()
        try {
            job.ensureActive()
            track.play()
            var position=0
            val start=android.os.SystemClock.elapsedRealtime()
            while(track.playbackHeadPosition<samples.size/2) {
                job.ensureActive()
                check(android.os.SystemClock.elapsedRealtime()-start<10000) { "Audio output stalled" }
                if(probe==Probe.Speaker) check(track.routedDevice?.type==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                    "Select the built-in speaker and disconnect headphones"
                }
                val n=track.write(samples,position,min(1920,samples.size-position),AudioTrack.WRITE_NON_BLOCKING)
                check(n>=0) { "Output interrupted" }
                position+=n
                if(n==0) Thread.sleep(5)
            }
        } finally { track.release() }
    } finally { manager.abandonAudioFocusRequest(focus) }
}

fun decodeFile(context:Context, uri:Uri, output:File?, fromMs:Long, toMs:Long?, job:Job, quality:Boolean):String {
    val source=MediaExtractor()
    try {
        source.setDataSource(context,uri,null)
        val index=(0 until source.trackCount).firstOrNull {
            source.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true
        } ?: error("No supported audio stream")
        source.selectTrack(index)
        val format=source.getTrackFormat(index)
        fun number(key:String)=if(format.containsKey(key)) format.getInteger(key) else null
        val mime=format.getString(MediaFormat.KEY_MIME)!!
        val depth=number("bits-per-sample") ?: when(number(MediaFormat.KEY_PCM_ENCODING)){
            AudioFormat.ENCODING_PCM_16BIT -> 16
            AudioFormat.ENCODING_PCM_8BIT -> 8
            AudioFormat.ENCODING_PCM_FLOAT -> 32
            else -> null
        }
        var rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val stats=Stats()
        val decoder=MediaCodec.createDecoderByType(mime)
        try {
            format.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
            decoder.configure(format,null,null,0)
            decoder.start()
            val info=MediaCodec.BufferInfo()
            var ended=false
            var frames=0L
            var idle=0
            output?.let { RandomAccessFile(it,"rw") }.use { file ->
                file?.setLength(0)
                file?.seek(44)
                while(true) {
                    job.ensureActive()
                    check(++idle<1500) { "Decoder stalled" }
                    if(!ended) {
                        val i=decoder.dequeueInputBuffer(5000)
                        if(i>=0) {
                            val n=source.readSampleData(decoder.getInputBuffer(i)!!,0)
                            ended=n<0
                            decoder.queueInputBuffer(i,0,max(n,0),max(0L,source.sampleTime),
                                if(ended) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                            if(!ended) source.advance()
                            idle=0
                        }
                    }
                    val i=decoder.dequeueOutputBuffer(info,10000)
                    if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val pcm=decoder.outputFormat
                        val r=pcm.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        val c=pcm.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        check(frames==0L || (r==rate && c==channels)) { "Audio format changed midstream" }
                        rate=r
                        channels=c
                        check(!pcm.containsKey(MediaFormat.KEY_PCM_ENCODING) ||
                            pcm.getInteger(MediaFormat.KEY_PCM_ENCODING)==AudioFormat.ENCODING_PCM_16BIT) { "Unsupported PCM output" }
                        continue
                    }
                    if(i<0) continue
                    idle=0
                    val end=toMs?.let { it*rate/1000 } ?: Long.MAX_VALUE
                    if(info.size>0) {
                        val buf=decoder.getOutputBuffer(i)!!.order(ByteOrder.LITTLE_ENDIAN)
                        val size=info.size/(2*channels)
                        val first=(fromMs*rate/1000-frames).coerceIn(0,size.toLong()).toInt()
                        val last=(end-frames).coerceIn(0,size.toLong()).toInt()
                        if(last>first) {
                            buf.position(info.offset+first*channels*2)
                            buf.limit(info.offset+last*channels*2)
                            if(file!=null) {
                                while(buf.hasRemaining()) file.channel.write(buf)
                                check(file.length()<0xffffffffL) { "WAV exceeds 4 GB" }
                            } else while(buf.hasRemaining()) stats.add(buf.short)
                        }
                        frames+=size
                    }
                    decoder.releaseOutputBuffer(i,false)
                    if(frames>=end || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
                check(frames>fromMs*rate/1000) { "No audio in this range" }
                file?.finishWave(rate,channels)
            }
            val summary="$rate Hz  ·  $channels ch  ·  ${"%.2f".format(frames.toDouble()/rate)} s"
            if(output!=null) return "WAV ready · $rate Hz · $channels ch"
            val metadata=if(quality) """Container MIME  ${context.contentResolver.getType(uri) ?: "unknown"}
Codec  $mime
Bitrate  ${number(MediaFormat.KEY_BIT_RATE)?.let { "$it bps" } ?: "unknown"}
Source depth  ${depth?.let { "$it bit" } ?: "unknown"}
""" else ""
            return metadata+summary+"\n"+stats.summary()+"\n${stats.rails} full-scale samples (decoded PCM16). These can indicate clipping but do not establish sound quality."
        } finally { decoder.release() }
    } finally { source.release() }
}
