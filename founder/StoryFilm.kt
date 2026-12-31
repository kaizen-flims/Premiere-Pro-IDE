package com.music.bitchord.founder

import android.content.Context
import android.graphics.*
import android.media.*
import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.view.Surface
import com.music.bitchord.R
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import kotlinx.coroutines.*

private const val WIDTH = 1080
private const val HEIGHT = 1920
private const val RATE = 30
private const val FRAMES = RATE * 10

/** The type stays still. The vinyl is rendered in a second pass for every presentation timestamp. */
private fun sleeve(ctx:Context,number:String,edition:Edition):Bitmap {
    val b=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888)
    val c=Canvas(b)
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val gold=edition.accent or 0xff000000.toInt()
    val white=0xfffff8e8.toInt()
    p.shader=RadialGradient(540f,840f,710f,intArrayOf(0xff4a2b0c.toInt(),0xff21180d.toInt(),
        0xff090807.toInt(),0xff060606.toInt()),floatArrayOf(0f,.42f,.75f,1f),Shader.TileMode.CLAMP)
    c.drawRect(0f,0f,1080f,1920f,p)
    p.shader=null
    p.textAlign=Paint.Align.CENTER
    fun label(text:String,y:Float,sz:Float,col:Int,face:String,spacing:Float=0f,style:Int=Typeface.NORMAL) {
        p.color=col
        p.typeface=Typeface.create(face,style)
        p.textSize=sz
        p.letterSpacing=spacing
        p.isSubpixelText=true
        p.textSize=sz*min(1f,960f/p.measureText(text).coerceAtLeast(1f))
        c.drawText(text,540f,y,p)
    }
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style=Paint.Style.STROKE
        strokeWidth=1.6f
        color=gold
    }
    // Keep the greeting, dedication and signature clear of Instagram's controls.
    // The rotating disc is confined to y=440..1240 in top-left coordinates.
    for (i in 0..3) {
        paint.alpha=if (i==3) 65 else 30
        c.drawCircle(540f,840f,346f+8f*i,paint)
    }
    paint.alpha=150
    c.drawLine(124f,284f,270f,284f,paint)
    c.drawLine(810f,284f,956f,284f,paint)
    label("FOUNDER’S EDITION",297f,36f,gold,"sans-serif-medium",.15f)
    label("Happy 2027!",420f,122f,white,"serif",-.034f,Typeface.BOLD)
    if(number.isNotBlank()) label("Nº   "+number,1265f,34f,gold,"sans-serif-medium",.12f)
    label("Thank you for being part of",1353f,56f,white,"sans-serif-medium",-.018f)
    label("Podium Air in 2026.",1420f,56f,white,"sans-serif-medium",-.018f)
    label("Here’s to many more years together.",1492f,47f,white,"serif",-.012f,Typeface.ITALIC)
    label("~ PREMM",1592f,64f,gold,"serif",.028f,Typeface.ITALIC)
    val credit="Founder of Podium Air"
    p.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    p.textSize=39f
    p.letterSpacing=.015f
    p.color=white
    val left=(WIDTH-p.measureText(credit)-49f)/2f
    ctx.getDrawable(R.drawable.founder_note)?.apply {
        setTint(white)
        setBounds(left.toInt(),1615,left.toInt()+37,1652)
        draw(c)
    }
    p.textAlign=Paint.Align.LEFT
    c.drawText(credit,left+49f,1648f,p)
    return b
}

private class Studio(context:Context,number:String,edition:Edition,window:Surface?) : java.io.Closeable {
    private val display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
    private var eglSurface=EGL_NO_SURFACE
    private var eglContext=EGL_NO_CONTEXT
    private val disc:Pressing
    private val program:Int
    private val paper:Int
    init {
        try {
            check(eglInitialize(display,null,0,null,0))
            val attributes=mutableListOf(EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,
                EGL_DEPTH_SIZE,16,EGL_SURFACE_TYPE,if(window==null) EGL_PBUFFER_BIT else EGL_WINDOW_BIT,
                EGL_RENDERABLE_TYPE,0x40)
            if(window!=null) attributes.addAll(listOf(0x3142,1)) // EGL_RECORDABLE_ANDROID
            attributes+=EGL_NONE
            val cfg=arrayOfNulls<EGLConfig>(1)
            check(eglChooseConfig(display,attributes.toIntArray(),0,cfg,0,1,IntArray(1),0))
            val config=checkNotNull(cfg[0])
            eglContext=eglCreateContext(display,config,EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE),0)
            eglSurface=if (window!=null) eglCreateWindowSurface(display,config,window,intArrayOf(EGL_NONE),0)
                else eglCreatePbufferSurface(display,config,intArrayOf(EGL_WIDTH,WIDTH,EGL_HEIGHT,HEIGHT,EGL_NONE),0)
            check(eglMakeCurrent(display,eglSurface,eglSurface,eglContext))
            disc=Pressing(context)
            program=glCreateProgram()
            fun shader(type:Int,code:String) {
                val id=glCreateShader(type)
                glShaderSource(id,"#version 300 es\n"+code)
                glCompileShader(id)
                val ok=IntArray(1)
                glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
                check(ok[0]!=0) { glGetShaderInfoLog(id) }
                glAttachShader(program,id)
                glDeleteShader(id)
            }
            shader(GL_VERTEX_SHADER,"""out vec2 uv;
                void main() {
                    vec2 p=vec2(float(gl_VertexID%2),float(gl_VertexID/2));
                    gl_Position=vec4(p*2.-1.,0.,1.);
                    uv=vec2(p.x,1.-p.y);
                }""")
            shader(GL_FRAGMENT_SHADER,"""precision highp float;
                in vec2 uv; uniform sampler2D art; out vec4 color;
                void main() { color=texture(art,uv); }""")
            glLinkProgram(program)
            val status=IntArray(1)
            glGetProgramiv(program,GL_LINK_STATUS,status,0)
            check(status[0]!=0) { glGetProgramInfoLog(program) }
            glUseProgram(program)
            glUniform1i(glGetUniformLocation(program,"art"),4)
            glGenTextures(1,status,0)
            paper=status[0]
            glActiveTexture(GL_TEXTURE4)
            glBindTexture(GL_TEXTURE_2D,paper)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
            val layout=sleeve(context,number,edition)
            GLUtils.texImage2D(GL_TEXTURE_2D,0,layout,0)
            layout.recycle()
        } catch(e:Throwable) { close();throw e }
    }
    fun frame(edition:Edition,index:Int) {
        glBindFramebuffer(GL_FRAMEBUFFER,0)
        glDisable(GL_DEPTH_TEST)
        glViewport(0,0,WIDTH,HEIGHT)
        glUseProgram(program)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        glViewport(140,680,800,800)
        disc.story(edition,index.toFloat()/FRAMES)
    }
    fun present(index:Int) {
        check(EGLExt.eglPresentationTimeANDROID(display,eglSurface,index*1_000_000_000L/RATE))
        check(eglSwapBuffers(display,eglSurface))
    }
    fun photo(out:File) {
        val pixels=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4).order(ByteOrder.nativeOrder())
        glReadPixels(0,0,WIDTH,HEIGHT,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
        check(glGetError()==GL_NO_ERROR)
        pixels.rewind()
        val image=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888)
        image.copyPixelsFromBuffer(pixels)
        val flip=Matrix().apply { setScale(1f,-1f) }
        val result=Bitmap.createBitmap(image,0,0,WIDTH,HEIGHT,flip,false)
        image.recycle()
        out.outputStream().buffered().use { check(result.compress(Bitmap.CompressFormat.PNG,100,it)) }
        result.recycle()
    }
    override fun close() {
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
        if (eglSurface!=EGL_NO_SURFACE) eglDestroySurface(display,eglSurface)
        if (eglContext!=EGL_NO_CONTEXT) eglDestroyContext(display,eglContext)
        eglReleaseThread()
        eglTerminate(display)
    }
}

private fun film(ctx:Context,number:String,edition:Edition,file:File,job:Job,progress:(Int)->Unit) {
    val mime=MediaFormat.MIMETYPE_VIDEO_AVC
    val format=MediaFormat.createVideoFormat(mime,WIDTH,HEIGHT).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        setInteger(MediaFormat.KEY_FRAME_RATE,RATE)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1)
        setInteger(MediaFormat.KEY_BIT_RATE,11_000_000)
        setInteger(MediaFormat.KEY_COLOR_STANDARD,MediaFormat.COLOR_STANDARD_BT709)
        setInteger(MediaFormat.KEY_COLOR_TRANSFER,MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        setInteger(MediaFormat.KEY_COLOR_RANGE,MediaFormat.COLOR_RANGE_LIMITED)
    }
    val codec=MediaCodec.createEncoderByType(mime)
    var input:Surface?=null
    var mux:MediaMuxer?=null
    try {
        codec.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface=codec.createInputSurface()
        input=surface
        codec.start()
        val mp4=MediaMuxer(file.absolutePath,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        mux=mp4
        var track=-1
        var written=0
        val info=MediaCodec.BufferInfo()
        fun drain(end:Boolean) {
            var attempts=0
            while(true) {
                job.ensureActive()
                val n=codec.dequeueOutputBuffer(info,if(end) 20_000L else 0L)
                when {
                    n==MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if(!end)return
                        check(++attempts<950) { "Video encoder stalled" }
                    }
                    n==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        check(track<0)
                        track=mp4.addTrack(codec.outputFormat)
                        mp4.start()
                    }
                    n>=0 -> {
                        try {
                            if(info.size>0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0) {
                                val data=checkNotNull(codec.getOutputBuffer(n))
                                data.position(info.offset)
                                data.limit(info.offset+info.size)
                                mp4.writeSampleData(track,data,info)
                                written++
                            }
                            if(info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0) return
                        } finally { codec.releaseOutputBuffer(n,false) }
                    }
                }
            }
        }
        Studio(ctx,number,edition,surface).use { scene->
            for(i in 0 until FRAMES) {
                job.ensureActive()
                drain(false)
                scene.frame(edition,i)
                scene.present(i)
                if(i%3==0)progress(i/3)
            }
            codec.signalEndOfInputStream()
            drain(true)
            check(written==FRAMES) { "Incomplete story" }
        }
        mp4.stop()
    } finally {
        runCatching { codec.stop() }
        codec.release()
        input?.release()
        mux?.release()
    }
}

internal suspend fun renderStory(ctx:Context,number:String,edition:Edition,video:Boolean,
                                  progress:(Int)->Unit={}):File=withContext(Dispatchers.IO) {
    val dir=File(ctx.cacheDir,"shared/founder").apply { mkdirs() }
    dir.listFiles()?.filter { it.lastModified()<System.currentTimeMillis()-86400000L }?.forEach { it.delete() }
    val out=File.createTempFile("PodiumAir-2027-",if(video) ".mp4" else ".png",dir)
    try {
        if(video) film(ctx,number,edition,out,currentCoroutineContext().job,progress)
        else Studio(ctx,number,edition,null).use { it.frame(edition,0); it.photo(out) }
        check(out.length()>1024)
        out
    } catch(e:Throwable) { out.delete();throw e }
}
