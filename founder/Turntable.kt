package com.music.bitchord.founder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.TextureView
import com.music.bitchord.R
import kotlin.math.*

/** Only the visible record owns a GL context. No worker survives the surface. */
internal class Turntable(
    context: Context, private val campaign: Edition, private val quiet: Boolean,
    private val onFirstFrame: () -> Unit, private val onFailure: () -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener {
    @Volatile var roomOpacity = 0f
    @Volatile var rotating = false
    @Volatile var parked = false
    private var engine: Engine? = null
    private var previous = 0f
    private var lastTime = 0L
    private var lastTick = 0L
    private var arc = 0f
    @Volatile private var holding = false
    @Volatile private var drag = 0f
    @Volatile private var fling = 0f
    @Volatile private var lean = 0f
    @Volatile private var visibleNow = true
    @Volatile private var revision = 0L

    init {
        isOpaque=false
        surfaceTextureListener = this
        isClickable = true
        contentDescription = "Spin the gold record"
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        visibleNow = visibility == VISIBLE
    }

    override fun performClick(): Boolean {
        super.performClick()
        fling = if (quiet) 0f else -4.8f
        if (quiet) drag -= .35f
        revision++
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x - width / 2f
        val y = height / 2f - event.y
        val angle = atan2(y,x)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                holding = true
                fling = 0f
                arc = 0f
                if (!quiet) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            MotionEvent.ACTION_MOVE -> {
                val dt = (event.eventTime - lastTime).coerceAtLeast(1L)
                val d = atan2(sin(angle - previous),cos(angle - previous))
                if (hypot(x,y) > width * .044f) {
                    drag += d
                    arc += abs(d)
                    fling = if (quiet) 0f else (.60f*fling+.40f*d*1000f/dt).coerceIn(-13f,13f)
                    lean = if (quiet) 0f else (y/height*1.9f).coerceIn(-1f,1f)
                    if (!quiet && arc > .52f && event.eventTime-lastTick > 90L) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        lastTick=event.eventTime
                        arc = 0f
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val ended = event.actionMasked == MotionEvent.ACTION_UP
                if (!ended || event.eventTime-lastTime > 85L) fling=0f
                if (ended && event.eventTime-event.downTime < 220L && arc < .035f) performClick()
                lean=0f
                holding = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        revision++
        lastTime=event.eventTime
        previous=angle
        return true
    }

    override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) {
        engine = Engine(s,w,h).also { it.start() }
    }
    override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) {
        engine?.extent = w to h
        revision++
    }
    override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean {
        val old = engine
        old?.running = false
        engine=null
        // The EGL owner releases the native window after its last swap.
        return old == null || old.finished
    }

    private inner class Engine(private val window: SurfaceTexture, w: Int, h: Int) : Thread("Founder vinyl") {
        @Volatile var running=true
        @Volatile var finished=false
        @Volatile var extent = w to h

        override fun run() {
            val display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
            var surface=EGL_NO_SURFACE
            var contextGL=EGL_NO_CONTEXT
            try {
                check(eglInitialize(display,null,0,null,0))
                val attrs=intArrayOf(EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,
                    EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,16,EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,0x40,EGL_NONE)
                val configs=arrayOfNulls<EGLConfig>(1)
                check(eglChooseConfig(display,attrs,0,configs,0,1,IntArray(1),0))
                val config=checkNotNull(configs[0])
                contextGL=eglCreateContext(display,config,EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE),0)
                surface=eglCreateWindowSurface(display,config,window,intArrayOf(EGL_NONE),0)
                check(eglMakeCurrent(display,surface,surface,contextGL))
                val renderer=Pressing(this@Turntable.context)
                val start=System.nanoTime()
                var prev=start
                var seen=-1L
                var offset=0f
                var tilt=0f
                var first=true
                var elapsed=0f
                var priorSize:Pair<Int,Int>? = null
                val buf=IntArray(1)
                while (running) {
                    val now=System.nanoTime()
                    val stamp=revision
                    if (!visibleNow || (!first && parked) || (quiet && seen==stamp)) {
                        prev=now
                        sleep(45)
                        continue
                    }
                    seen=stamp
                    val dt=((now-prev)*1e-9f).coerceIn(0f,.36f)
                    prev=now
                    elapsed+=dt
                    if (!holding && !quiet) {
                        val decay=exp(-1.75f*dt)
                        val spin=fling
                        offset+=spin*(1f-decay)/1.75f
                        if (rotating) offset-=dt*.92f
                        if (!holding && revision==stamp) fling=spin*decay
                    }
                    tilt+=(lean-tilt)*(1f-exp(-10f*dt))
                    val p=if (quiet) 1f else (elapsed*1000f/campaign.revealMs).coerceIn(0f,1f)
                    // The cutout arrives face up. The mesh keeps its angular velocity on handoff.
                    val (ww,hh)=extent
                    val scale=min(1f,renderer.frameLimit/max(ww,hh))
                    if (priorSize != extent) {
                        window.setDefaultBufferSize(max(1,(ww*scale).toInt()),max(1,(hh*scale).toInt()))
                        priorSize = ww to hh
                    }
                    eglQuerySurface(display,surface,EGL_WIDTH,buf,0)
                    val actualW=buf[0]
                    eglQuerySurface(display,surface,EGL_HEIGHT,buf,0)
                    val actualH=buf[0]
                    renderer.draw(actualW,actualH,if (quiet) 2.5f else elapsed,drag+offset,tilt,1f,campaign,quiet,if (quiet) 1f else roomOpacity)
                    check(eglSwapBuffers(display,surface))
                    if (first) {
                        first=false
                        Log.i("PodiumPress","First 3D frame " + actualW + "x" + actualH)
                        post { if (running) onFirstFrame() }
                    }
                    val period=if (p<1f || holding || abs(fling)>.1f) 16L else 33L
                    val remaining=period-(System.nanoTime()-now)/1000000L
                    if (remaining>0) sleep(remaining)
                }
            } catch (e: Exception) {
                if (running) {
                    Log.w("PodiumPress","3D surface unavailable",e)
                    post { if (running) onFailure() }
                }
            } finally {
                eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
                if (surface!=EGL_NO_SURFACE) eglDestroySurface(display,surface)
                if (contextGL!=EGL_NO_CONTEXT) eglDestroyContext(display,contextGL)
                eglReleaseThread()
                eglTerminate(display)
                finished=true
                if (!running) window.release()
            }
        }
    }
}

internal class Pressing(private val ctx: Context) {
    // A software driver executes fragment programs on the CPU. Keep the
    // centre label sharp while reducing sample counts in the dim backdrop.
    private val software=listOf("SwiftShader","llvmpipe","softpipe","Software Rasterizer").any {
        glGetString(GL_RENDERER)?.contains(it,ignoreCase=true)==true
    }
    val frameLimit=if (software) 476f else 924f
    private val segments=if (software) 144 else 384
    private val relief=if (software) 36 else 112
    private val shadowSize=if (software) 192 else 512
    private val source=ctx.assets
    private val vertex=source.open("founder/disc.vert").bufferedReader().use { it.readText() }
    private val fragment=source.open("founder/disc.frag").bufferedReader().use { it.readText() }

    // Compile the five passes independently. Besides reducing shader work, this
    // keeps unused depth and lighting paths out of the software rasterizer.
    private inner class Pass(private val name:String) {
        val id=glCreateProgram()
        private fun shader(body:String,type:Int) {
            val s=glCreateShader(type)
            glShaderSource(s,body.replace("#version 300 es","#version 300 es\n#define ${name}_PASS"))
            glCompileShader(s)
            val status=IntArray(1)
            glGetShaderiv(s,GL_COMPILE_STATUS,status,0)
            check(status[0]!=0) { name+" "+glGetShaderInfoLog(s) }
            glAttachShader(id,s)
            glDeleteShader(s)
        }
        init {
            shader(vertex,GL_VERTEX_SHADER)
            shader(fragment,GL_FRAGMENT_SHADER)
            glLinkProgram(id)
            val status=IntArray(1)
            glGetProgramiv(id,GL_LINK_STATUS,status,0)
            check(status[0]!=0) { name+" "+glGetProgramInfoLog(id) }
            glUseProgram(id)
            glUniform1i(location("stamp"),0)
            glUniform1i(location("room"),1)
            glUniform1i(location("shadowTex"),2)
        }
        private fun location(key:String)=glGetUniformLocation(id,key)
        private val motion=location("motion")
        private val screen=location("viewInfo")
        private val fade=location("backdropFade")

        fun draw(count:Int,instances:Int) {
            glUseProgram(id)
            if (fade>=0) glUniform1f(fade,visibility)
            if (motion>=0) glUniform4f(motion,time,angle,tilt,progress)
            if (screen>=0) glUniform4f(screen,aspect,pressing,segments.toFloat(),relief.toFloat())
            glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,count,instances)
        }
    }

    private var visibility=1f
    private var time=0f
    private var angle=0f
    private var tilt=0f
    private var progress=0f
    private var aspect=1f
    private var pressing=1f
    private val roomPass=Pass("ROOM")
    private val depthPass=Pass("DEPTH")
    private val floorPass=Pass("FLOOR")
    private val waxPass=Pass("WAX")
    private val dustPass=Pass("DUST")
    private val depth: Int
    private val shadow: Int
    private val background: Int
    private val backgroundTex: Int
    private var bgWidth=0
    private var bgHeight=0
    private var bgTime=-1f
    private var lastVisibility=-1f
    private var bgPhase=-1f
    private var bgTilt=-1f

    private fun texture(unit: Int, w: Int, h: Int, depth: Boolean=false): Int {
        val a=IntArray(1)
        glGenTextures(1,a,0)
        glActiveTexture(GL_TEXTURE0+unit)
        glBindTexture(GL_TEXTURE_2D,a[0])
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        val filter=if (depth) GL_NEAREST else GL_LINEAR
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,filter)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,filter)
        glTexImage2D(GL_TEXTURE_2D,0,if (depth) GL_DEPTH_COMPONENT16 else GL_RGBA8,w,h,0,
            if (depth) GL_DEPTH_COMPONENT else GL_RGBA,if (depth) GL_UNSIGNED_SHORT else GL_UNSIGNED_BYTE,null)
        return a[0]
    }

    private fun framebuffer(tex: Int, depth: Boolean=false): Int {
        val f=IntArray(1)
        glGenFramebuffers(1,f,0)
        glBindFramebuffer(GL_FRAMEBUFFER,f[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER,if (depth) GL_DEPTH_ATTACHMENT else GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,tex,0)
        if (depth) {
            glDrawBuffers(1,intArrayOf(GL_NONE),0)
            glReadBuffer(GL_NONE)
        }
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE)
        return f[0]
    }
    private fun mip() {
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
    }

    // Typeset the foil centre at runtime from Podium's own vector mark.
    private fun label() {
        val bitmap=Bitmap.createBitmap(1024,1024,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        c.drawColor(android.graphics.Color.BLACK)
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
            color=android.graphics.Color.WHITE
            textAlign=Paint.Align.CENTER
            textSize=74f
            letterSpacing=.16f
        }
        val circle=RectF(138f,138f,886f,886f)
        c.drawTextOnPath("PODIUM AIR",Path().apply { addArc(circle,180f,180f) },0f,0f,p)
        p.textSize=53f
        p.letterSpacing=.15f
        c.drawTextOnPath("FOUNDER’S EDITION",Path().apply { addArc(circle,180f,-180f) },0f,35f,p)
        p.textSize=80f
        p.letterSpacing=.08f
        c.drawText("20",212f,540f,p)
        c.drawText("27",812f,540f,p)
        ctx.getDrawable(R.drawable.founder_note)?.let {
            it.setBounds(385,168,639,422)
            it.draw(c)
        }
        p.strokeWidth=4f
        c.drawLine(424f,706f,600f,706f,p)
        c.drawCircle(512f,706f,12f,p)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0)
        mip()
        bitmap.recycle()
    }

    init {
        val status=IntArray(1)
        glGenVertexArrays(1,status,0)
        glBindVertexArray(status[0])
        texture(0,1024,1024)
        label()
        val studio=texture(1,512,256)
        framebuffer(studio)
        glBindTexture(GL_TEXTURE_2D,0)
        glViewport(0,0,512,256)
        roomPass.draw(4,1)
        glBindFramebuffer(GL_FRAMEBUFFER,0)
        glBindTexture(GL_TEXTURE_2D,studio)
        mip()
        backgroundTex=texture(3,2,2)
        background=framebuffer(backgroundTex)
        depth=texture(2,shadowSize,shadowSize,true)
        shadow=framebuffer(depth,true)
        glEnable(GL_DEPTH_TEST)
        check(glGetError()==GL_NO_ERROR) { "OpenGL initialization" }
    }

    fun draw(w:Int,h:Int,seconds:Float,angle:Float,tilt:Float,phase:Float,edition:Edition,quiet:Boolean,opacity:Float) {
        if (w<=0 || h<=0) return
        visibility=opacity.coerceIn(0f,1f)
        time=seconds
        this.angle=angle
        this.tilt=tilt
        progress=phase
        aspect=w.toFloat()/h
        pressing=edition.pressing.toFloat()
        // The relief, shadow penumbra and participating media vary much
        // more slowly than the grooves. Shade them into a smaller buffer,
        // independently of the full-resolution record and interactive foil.
        val divisor=if (software) 4 else 2
        val bw=max(1,w/divisor)
        val bh=max(1,h/divisor)
        val resized=bw!=bgWidth || bh!=bgHeight
        if (resized) {
            glActiveTexture(GL_TEXTURE3)
            glBindTexture(GL_TEXTURE_2D,backgroundTex)
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,bw,bh,0,GL_RGBA,GL_UNSIGNED_BYTE,null)
            glBindTexture(GL_TEXTURE_2D,0)
            bgWidth=bw
            bgHeight=bh
        }
        if (resized || visibility!=lastVisibility || abs(bgPhase-progress)>.024f || abs(bgTilt-tilt)>.045f ||
            time-bgTime >= (if (software) .52f else .067f)) {
            glBindFramebuffer(GL_FRAMEBUFFER,shadow)
            glActiveTexture(GL_TEXTURE2)
            glBindTexture(GL_TEXTURE_2D,0)
            glViewport(0,0,shadowSize,shadowSize)
            glClear(GL_DEPTH_BUFFER_BIT)
            depthPass.draw((segments+1)*2,14)
            glBindFramebuffer(GL_FRAMEBUFFER,background)
            glBindTexture(GL_TEXTURE_2D,depth)
            glViewport(0,0,bw,bh)
            glClear(GL_COLOR_BUFFER_BIT)
            floorPass.draw((relief+1)*2,relief)
            bgTime=time
            bgTilt=tilt
            bgPhase=progress
            lastVisibility=visibility
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER,background)
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0)
        glBlitFramebuffer(0,0,bw,bh,0,0,w,h,GL_COLOR_BUFFER_BIT,GL_LINEAR)
        glBindFramebuffer(GL_FRAMEBUFFER,0)
        glViewport(0,0,w,h)
        glClear(GL_DEPTH_BUFFER_BIT)
        waxPass.draw((segments+1)*2,14)
        if (!quiet && visibility>.01f && edition.dust>0) {
            glEnable(GL_BLEND)
            glBlendFunc(GL_ONE,GL_ONE)
            glDepthMask(false)
            dustPass.draw(4,edition.dust)
            glDepthMask(true)
            glDisable(GL_BLEND)
        }
        check(glGetError()==GL_NO_ERROR) { "OpenGL frame" }
    }

    // Reuse the same 3D mesh, label, lighting, bevels and turn angle on an EGL export surface.
    fun story(edition:Edition,phase:Float) {
        val theta=phase*(2.0*PI).toFloat()
        time=2.1f+1.32f*sin(theta)
        angle=-2f*theta
        tilt=.16f*cos(theta)
        aspect=1f
        pressing=edition.pressing.toFloat()
        progress=1f
        glEnable(GL_DEPTH_TEST)
        glClear(GL_DEPTH_BUFFER_BIT)
        waxPass.draw((segments+1)*2,14)
        check(glGetError()==GL_NO_ERROR) { "Story mesh" }
    }
}
