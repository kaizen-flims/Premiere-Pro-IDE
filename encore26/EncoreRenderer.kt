package com.music.bitchord.ui.replay.year

import android.content.Context
import android.graphics.*
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.music.bitchord.R
import kotlin.math.max
import kotlin.math.sin

/** A frame is a function of scene time and an immutable listening snapshot.
 * Preview, image output and MP4 encoding use the same 1080-unit stage. */
internal class EncoreRenderer(context: Context, private val h: Highlights) {
    private val bold = context.resources.getFont(R.font.sf_pro_display_semibold)
    private val regular = context.resources.getFont(R.font.sf_pro_display_regular)
    private val logo = requireNotNull(context.getDrawable(R.drawable.ic_logo)).mutate()
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val art = HashMap<String, Bitmap>()
    private val white = Color.WHITE
    private val faint = 0xbfffffff.toInt()
    private val black = 0xff0b0707.toInt()
    private val year = h.year.year.toString()
    private val families = h.portraits.ifEmpty { h.covers }
    private val records = h.albums.ifEmpty { h.covers }

    fun put(url: String, bitmap: Bitmap) { art[url] = bitmap }
    fun copyArt(): Map<String, Bitmap> = art.toMap()

    private fun progress(p: Float, start: Float, end: Float): Float {
        val t = ((p-start)/(end-start)).coerceIn(0f,1f)
        return t*t*(3-2*t)
    }

    private fun Canvas.gradient(a: Float, b: Float, c1: Int, c2: Int) {
        brush.shader = LinearGradient(0f,a,0f,b,c1,c2,Shader.TileMode.CLAMP)
        drawRect(0f,a,1080f,b,brush)
        brush.shader = null
    }

    private fun Canvas.picture(url: String?, x: Float, y: Float, w: Float, height: Float,
                               pan: Float = .5f, radius: Float = 0f) {
        val dest = RectF(x,y,x+w,y+height)
        save()
        if (radius > 0) clipPath(Path().apply { addRoundRect(dest,radius,radius,Path.Direction.CW) })
        else clipRect(dest)
        val bitmap = art[url]
        if (bitmap == null) {
            brush.color = 0xff332d31.toInt()
            drawRect(dest,brush)
            line("♪",x+w*.5f,y+height*.65f,minOf(height,w)*.48f,faint,true)
        } else {
            val scale = max(w/bitmap.width, height/bitmap.height)
            val sw = bitmap.width*scale
            val sh = bitmap.height*scale
            val left = x+(w-sw)*.5f
            val top = y+(height-sh)*pan.coerceIn(0f,1f)
            drawBitmap(bitmap,null,RectF(left,top,left+sw,top+sh),brush)
        }
        restore()
    }

    private fun Canvas.line(text: String, x: Float, y: Float, size: Float, color: Int = white,
                            center: Boolean = false, width: Float = 0f) {
        paint.typeface = bold
        paint.color = color
        paint.textSize = size
        paint.letterSpacing = -.024f
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        val label = if (width > 0) TextUtils.ellipsize(text,paint,width,TextUtils.TruncateAt.END).toString() else text
        drawText(label,x,y,paint)
    }

    private fun Canvas.paragraph(text: String, y: Float, size: Float, maxLines: Int, color: Int = white) {
        paint.typeface = bold
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = size
        paint.letterSpacing = -.025f
        paint.color = color
        val layout = StaticLayout.Builder.obtain(text,0,text.length,paint,932)
            .setIncludePad(false).setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f,1.05f).build()
        save()
        translate(68f,y)
        layout.draw(this)
        restore()
    }

    private fun Canvas.ribbon(urls: List<String>, y: Float, height: Float, t: Float, offset: Int = 0) {
        val urlsToUse = urls.ifEmpty { h.covers }
        repeat(3) { i ->
            val shift = 1f-rowReveal(t*2f,i,3)
            val pos = (offset+i) % urlsToUse.size.coerceAtLeast(1)
            val direction = if ((offset+i)%2 == 0) -1f else 1f
            val origin = y+i*height
            save()
            clipRect(0f,origin,1080f,origin+height+1f)
            val zoom = 1.035f+.067f*shift
            scale(zoom,zoom,540f,origin+height*.5f)
            picture(urlsToUse.getOrNull(pos),direction*34f*shift,origin,1080f,height+1f,
                .45f+.22f*sin(t*4f+i.toFloat()))
            restore()
        }
    }

    private fun Canvas.welcome(height: Float) {
        drawColor(black)
        val band = height/6f
        ribbon(h.covers,0f,band,0f)
        gradient(height*.4f,height*.51f,0,black)
        line("Welcome",540f,height*.65f,153f,faint,true)
        line("to your",540f,height*.73f,153f,faint,true)
        line("Encore ${h.year.year.shortYear()}",540f,height*.81f,145f,white,true,1010f)
    }

    private fun Canvas.montage(scene: Moment, height: Float, t: Float) {
        val tone = scene.tone
        when (scene) {
            Moment.YEAR -> {
                gradient(0f,height,0xffdfdfdf.toInt(),0xff777777.toInt())
                val y = height*(1.3f-progress(t,0f,.62f)*1.35f)
                line(year.take(2),540f,y,836f,white,true)
                line(year.takeLast(2),540f,y+height*.34f,836f,white,true)
                val enter = progress(t,.17f,.55f)
                val exit = progress(t,.63f,1f)
                val top = height*(1-enter-exit)
                if (enter > 0) {
                    brush.color = black
                    drawRect(0f,top,1080f,top+height,brush)
                    ribbon(families,top + height*.08f,height*.27f*(1-.74f*progress(t,.36f,.57f)+.74f*exit),t)
                    ribbon(h.covers,top+height*(.97f-.44f*exit),height*.21f,t)
                }
            }
            Moment.MONTHS -> {
                drawColor(tone)
                val names = h.months
                repeat(5) { i ->
                    val item = names[i%names.size]
                    val y = height*(.85f+i*.52f-t*2.6f)
                    line(item.first,60f,y,390f)
                    picture(item.second.artworkUrl,0f,y+65f,1080f,height*.27f,t)
                }
            }
            Moment.SONG -> {
                drawColor(tone)
                val titles = h.queue.take(10)
                val rise = progress(t,0f,1f)
                repeat(titles.size) { i ->
                    line(titles[i].title,60f,height*(.84f-rise*.94f)+i*139f,132f,white,false,960f)
                }
                ribbon(h.covers,-height*.61f*rise,height*.204f,t,1)
                ribbon(List(3) { h.covers.firstOrNull().orEmpty() },height*(1.05f-.65f*rise),height*.198f,t)
            }
            else -> {
                drawColor(if (scene == Moment.RECAP) 0xffffb300.toInt() else tone)
                val chosen = when (scene) {
                    Moment.ARTIST -> families
                    Moment.ALBUM -> records
                    else -> h.covers + families
                }
                val top = height*(1f-progress(t,0f,.48f)*.92f-progress(t,.72f,1f)*.88f)
                gradient(top-250f,top,0,black)
                ribbon(chosen,top,height*.28f,t,1)
                gradient(top+height*.84f,top+height*.94f,black,0)
            }
        }
    }

    private fun Canvas.summary(scene: Moment, height: Float, t: Float, settle: Float) {
        val tone = scene.tone
        drawColor(tone)
        val stats = h.stats
        when (scene) {
            Moment.YEAR -> {
                gradient(0f,height,0xff626368.toInt(),0xff29292e.toInt())
                val start = height*.225f
                line("Your ${h.label}",68f,start,50f)
                paragraph(h.listeningLine,start+62f,83f,4)
                var y = start+height*.26f
                h.artist?.let {
                    picture(it.artworkUrl,68f,y,94f,94f,radius=48f)
                    line(it.title,183f,y+74f,77f,white,false,790f)
                    line("led the way.",68f,y+172f,80f)
                    y += 226f
                }
                if (stats.genres.isNotEmpty()) {
                    line("Your soundtrack",68f,y+59f,66f,faint)
                    stats.genres.take(3).forEachIndexed { i, g ->
                        val top = y+92f+i*92+66f*(1f-rowReveal(settle,i,3))
                        picture(g.artworkUrl,68f,top,74f,74f,radius=10f)
                        line(g.title,166f,top+59f,67f,white,false,800f)
                    }
                }
            }
            Moment.MONTHS -> {
                val rows = h.months
                val top = height * if (rows.size > 8) .29f else .39f
                picture(rows.first().second.artworkUrl,0f,0f,1080f,top+120f,.27f+.19f*t)
                gradient(top-180f,top+120f,0,tone)
                line(scene.title,68f,top,56f)
                val step = minOf(112f,(height*.89f-top-60f)/rows.size)
                rows.forEachIndexed { i, (name, artist) ->
                    val y = top+65f+i*step+step*.75f*(1f-rowReveal(settle,i,rows.size))
                    val badge = step*.8f
                    line(name,68f,y+badge*.7f,46f,faint)
                    picture(artist.artworkUrl,203f,y,badge,badge,radius=badge*.5f)
                    line(artist.title,320f,y+badge*.7f,51f,white,false,685f)
                }
            }
            Moment.ARTIST, Moment.SONG, Moment.ALBUM -> {
                val artist = scene == Moment.ARTIST
                val album = scene == Moment.ALBUM
                val url = when {
                    artist -> h.artist?.artworkUrl
                    album -> h.album?.artworkUrl
                    else -> h.song?.song?.thumbnailUrl
                }
                val text = when {
                    artist && stats.distinctArtists <= 1 -> "You listened to ${h.artist?.title} for ${h.artist?.ms?.minutesText()}."
                    album && stats.distinctAlbums <= 1 -> "You spent ${h.album?.ms?.minutesText()} listening to ${h.album?.title}."
                    !artist && !album -> "“${h.song?.song?.title}” was your top song with ${h.song?.plays?.playsText()}."
                    artist -> "${h.artist?.title} rose to #1 out of ${stats.distinctArtists} artists, with ${h.artist?.ms?.minutesText()} of listening."
                    else -> "${h.album?.title} claimed the top spot out of ${stats.distinctAlbums} albums with ${h.album?.ms?.minutesText()}."
                }
                val above = !artist && !album
                val y = (if (above) height*.51f else height*.17f)+72f*(1f-rowReveal(settle,0,1))
                val edge = if (above) 0f else height*.49f
                save()
                val zoom = 1f+.13f*(1f-progress(t,.4f,.94f))
                scale(zoom,zoom,540f,edge+height*.26f)
                picture(url,0f,edge,1080f,height*.52f,.35f+t*.22f)
                restore()
                if (above) gradient(height*.28f,height*.53f,0,tone)
                else gradient(edge,edge+height*.22f,tone,0)
                line(scene.title,68f,y,49f)
                picture(url,68f,y+55f,85f,85f,radius=if (artist) 43f else 10f)
                paragraph("      $text",y+45f,80f,6)
            }
            Moment.RECAP -> {
                picture(h.song?.song?.thumbnailUrl,0f,0f,1080f,height*.32f,.44f+t*.1f)
                repeat(4) { i -> line(year,70f,36f+i*160f-100f*t,186f) }
                picture(h.album?.artworkUrl ?: h.artist?.artworkUrl,0f,height*.27f,1080f,height*.28f,.42f)
                gradient(height*.33f,height*.55f,0,tone)
                line("Your ${h.label}",68f,height*.5f,48f)
                val items = listOfNotNull(
                    h.artist?.let { Triple("Top Artist",it.title,it.artworkUrl) },
                    h.album?.let { Triple("Top Album",it.title,it.artworkUrl) },
                    h.song?.let { Triple("Top Song",it.song.title,it.song.thumbnailUrl) })
                items.forEachIndexed { i, (name, value, url) ->
                    val y = height*(.54f+i*.12f)+100f*(1f-rowReveal(settle,i,items.size))
                    picture(url,68f,y,168f,168f,radius=if (name == "Top Artist") 84f else 12f)
                    line(name,271f,y+54f,46f,faint)
                    line(value,271f,y+136f,68f,white,false,725f)
                }
            }
            Moment.OUTRO -> Unit
        }
    }

    fun draw(canvas: Canvas, width: Float, height: Float, scene: Moment?, time: Float, branded: Boolean = false) {
        if (width <= 0 || height <= 0) return
        val wide = minOf(width,height*.68f)
        val stageHeight = max(1920f,1080f*height/wide)
        canvas.save()
        canvas.clipRect(0f,0f,width,height)
        canvas.drawColor(black)
        canvas.translate((width-wide)/2f,0f)
        canvas.scale(wide/1080f,height/stageHeight)
        canvas.clipRect(0f,0f,1080f,stageHeight)
        if (scene == null) canvas.welcome(stageHeight)
        else if (scene == Moment.OUTRO) {
            canvas.amber(1080f,stageHeight,time*5f,false)
            val arrival = progress(time,0f,.78f)
            canvas.ribbon(h.covers+families,stageHeight*(1f-.87f*arrival),stageHeight*.234f,time)
            canvas.gradient(stageHeight*.55f,stageHeight*.89f,0,0xdd261508.toInt())
            canvas.gradient(stageHeight*.89f,stageHeight,0xdd261508.toInt(),0xff261508.toInt())
            canvas.line("Encore " + h.year.year.shortYear(),540f,stageHeight*(.85f+.07f*(1-arrival)),103f,white,true)
        } else {
            val reveal = when (scene) {
                Moment.YEAR, Moment.SONG -> .57f
                Moment.RECAP -> .39f
                else -> .51f
            }
            val transition = progress(time,reveal-.14f,reveal+.02f)
            if (transition < 1f) {
                canvas.save()
                // The outgoing picture drifts under the incoming one.
                canvas.translate(0f,-stageHeight*.115f*transition)
                canvas.montage(scene,stageHeight,(time/reveal).coerceAtMost(1f))
                canvas.restore()
            }
            if (transition > 0f) {
                canvas.save()
                canvas.translate(0f,stageHeight*(1-transition))
                canvas.clipRect(0f,0f,1080f,stageHeight)
                val settle = progress(time,reveal-.105f,reveal+.22f)
                canvas.summary(scene,stageHeight,time,settle)
                canvas.restore()
            }
        }
        if (branded) {
            logo.setBounds(64,68,128,132)
            logo.draw(canvas)
            canvas.line("Encore ${h.year.year.shortYear()}",151f,118f,52f)
            canvas.line("PodiumAir",816f,115f,43f)
        }
        canvas.restore()
    }
}
