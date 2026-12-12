package com.music.bitchord.ui.replay.year

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/** Render privately, then grant read access to the chosen files only. The
 * soundtrack belongs to in-app playback. Exports contain visual frames only. */
internal suspend fun exportEncore(context: Context, h: Highlights, cards: List<Moment>,
                                  art: Map<String,Bitmap>, video: Boolean): Intent = withContext(Dispatchers.Default) {
    require(cards.isNotEmpty() && cards.size <= 6)
    val folder = File(context.cacheDir,"shared").apply { mkdirs() }
    folder.listFiles()?.filter { it.name.startsWith("encore-") && it.lastModified() < System.currentTimeMillis()-86_400_000L }
        ?.forEach { it.delete() }
    val renderer = EncoreRenderer(context, h)
    art.forEach { (url,image) -> renderer.put(url,image) }
    val files = mutableListOf<File>()
    fun output(extension: String) = File.createTempFile("encore-${h.year.year}-", extension, folder).also { files.add(it) }
    try {
        if (video) encode(renderer, cards, output(".mp4"))
        else {
            val bitmap = Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            try {
                for (scene in cards) {
                    ensureActive()
                    renderer.draw(canvas,1080f,1920f,scene,.94f,true)
                    output(".png").outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                }
            } finally { bitmap.recycle() }
        }
        val uris = ArrayList(files.map { FileProvider.getUriForFile(context,"${context.packageName}.fileprovider",it) })
        val mime = if (video) "video/mp4" else "image/png"
        Intent(if (uris.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
            type = mime
            if (uris.size > 1) putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
            else putExtra(Intent.EXTRA_STREAM,uris.first())
            clipData = ClipData("Encore",arrayOf(mime),ClipData.Item(uris.first())).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } catch (e: Throwable) {
        files.forEach { it.delete() }
        throw e
    }
}

private const val W = 540
private const val H = 960
private const val FPS = 24

private suspend fun encode(renderer: EncoreRenderer, cards: List<Moment>, file: File) {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,W,H).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000)
        setInteger(MediaFormat.KEY_FRAME_RATE,FPS)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1)
    }
    val frame = Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888)
    val canvas = Canvas(frame)
    val pixels = IntArray(W*H)
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    var started = false
    try {
        codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        started = true
        val mux = MediaMuxer(file.absolutePath,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val info = MediaCodec.BufferInfo()
            var track = -1
            var frameNo = 0
            val perCard = FPS*4
            val total = perCard*cards.size
            var stalls = 0
            while (true) {
                coroutineContext.ensureActive()
                check(stalls++ < 600) { "Encoder stalled" }
                if (frameNo <= total) {
                    val input = codec.dequeueInputBuffer(10_000L)
                    if (input >= 0) {
                        val pts = frameNo*1_000_000L/FPS
                        if (frameNo == total) codec.queueInputBuffer(input,0,0,pts,MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else {
                            val scene = cards[frameNo/perCard]
                            val time = (frameNo%perCard).toFloat()/perCard
                            renderer.draw(canvas,W.toFloat(),H.toFloat(),scene,time,true)
                            frame.getPixels(pixels,0,W,0,0,W,H)
                            val image = requireNotNull(codec.getInputImage(input))
                            writeYuv(pixels,image)
                            codec.queueInputBuffer(input,0,W*H*3/2,pts,0)
                        }
                        frameNo++
                        stalls = 0
                    }
                }
                val index = codec.dequeueOutputBuffer(info,if (frameNo > total) 10_000L else 0L)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = mux.addTrack(codec.outputFormat)
                    mux.start()
                } else if (index >= 0) {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        mux.writeSampleData(track,requireNotNull(codec.getOutputBuffer(index)),info)
                    }
                    codec.releaseOutputBuffer(index,false)
                    stalls = 0
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            check(track >= 0)
            mux.stop()
        } finally { mux.release() }
    } finally {
        if (started) runCatching { codec.stop() }
        codec.release()
        frame.recycle()
    }
}

// Flexible YUV can be planar or interleaved, with independently padded rows.
private fun writeYuv(rgb: IntArray, image: Image) {
    val (luma,u,v) = image.planes
    val yb = luma.buffer
    val ub = u.buffer
    val vb = v.buffer
    val ys = luma.pixelStride
    val us = u.pixelStride
    val vs = v.pixelStride
    for (row in 0 until H) {
        var yi = yb.position()+row*luma.rowStride
        var ui = ub.position()+row/2*u.rowStride
        var vi = vb.position()+row/2*v.rowStride
        for (col in 0 until W) {
            val p = rgb[row*W+col]
            val r = (p shr 16) and 255
            val g = (p shr 8) and 255
            val b = p and 255
            yb.put(yi,(((66*r+129*g+25*b+128) shr 8)+16).toByte())
            yi += ys
            if ((row or col) and 1 == 0) {
                ub.put(ui,(((-38*r-74*g+112*b+128) shr 8)+128).toByte())
                vb.put(vi,(((112*r-94*g-18*b+128) shr 8)+128).toByte())
                ui += us
                vi += vs
            }
        }
    }
}
