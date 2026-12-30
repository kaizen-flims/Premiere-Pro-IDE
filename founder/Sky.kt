package com.music.bitchord.founder

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlin.random.Random

private val champagne=Color(0xffffda91)
private val warm=Color(0xfffff9dc)
private val peach=Color(0xffff965a)
private val pale=Color(0xffbfd6ff)

private class Spark(seed:Int) {
    private val random=Random(seed)
    val az=random.nextFloat()*6.2831853f
    val z=random.nextFloat()*2-1
    val depth=sqrt(1-z*z)
    val vx=cos(az)*depth
    val vy=sin(az)*depth
    val strength=.66f+.34f*random.nextFloat()
    val age=.78f+.5f*random.nextFloat()
    val point=random.nextFloat()
}
private data class Shot(val x:Float,val y:Float,val delay:Float,val reach:Float,val hue:Color,val count:Int)
private val sequence=listOf(
    Shot(.29f,.235f,-.33f,.34f,champagne,114),
    Shot(.80f,.29f,.10f,.248f,pale,82),
    Shot(.08f,.67f,.45f,.22f,peach,98),
    Shot(.74f,.77f,.62f,.33f,champagne,149),
    Shot(.54f,.156f,.94f,.205f,warm,62),
    Shot(.18f,.81f,1.32f,.19f,pale,74),
    Shot(.89f,.56f,1.49f,.20f,peach,75),
    Shot(.47f,.24f,1.76f,.38f,champagne,158),
    Shot(.39f,.7f,2.08f,.17f,warm,86)
)
private val sparks=List(287) { Spark(78713+it*379) }
internal fun unit(x:Float)=x.coerceIn(0f,1f)
internal fun smooth(x:Float):Float { val t=unit(x);return t*t*(3f-2f*t) }

private fun DrawScope.flare(p:Offset,r:Float,light:Color,energy:Float) {
    if(energy<=.001f) return
    drawCircle(Brush.radialGradient(listOf(light.copy(alpha=unit(energy)),light.copy(alpha=.18f*unit(energy)),
        Color.Transparent),p,r),r,p)
}

private fun DrawScope.display(c:Offset,age:Float,r:Float,hue:Color,n:Int,seed:Int,little:Boolean) {
    if(age<-.53f || age>2.2f)return
    val k=if(little) .75.dp.toPx() else 1.28.dp.toPx()
    if(age<0f) {
        fun point(q:Float)=Offset(c.x-sin(q*1.8f)*r*.31f,c.y+r*1.42f*q*q)
        for(i in 0..16) {
            val q=unit(-age/.53f+i*.011f)
            drawLine(hue.copy(alpha=(1f-i/17f)*.84f),point(q),point(unit(q+.013f)),k*1.34f,StrokeCap.Round)
        }
        val head=point(-age/.53f)
        flare(head,k*7,hue,.8f)
        drawCircle(warm,k*1.23f,head)
        return
    }
    val bloom=exp(-age*5.8f)
    flare(c,r*.83f,hue,.36f*bloom)
    flare(c,r*.28f,warm,bloom)
    for(i in 0 until n) {
        val s=sparks[(i+seed*31)%sparks.size]
        val a=age/s.age
        if(a>1.62f) continue
        val depth=1f+.23f*s.z
        val distance=r*s.strength*depth
        fun point(q:Float):Offset {
            val d=distance*(1f-exp(-q*2.72f))
            return Offset(c.x+d*s.vx+q*q*r*.034f,c.y+d*s.vy+q*q*r*.251f)
        }
        val end=point(a)
        val intensity=unit(1.5f-.94f*a)*(.81f+.19f*cos(a*24f+i*1.82f))
        val col=if(i%5==0) warm else hue
        val w=k*(.61f+s.point*.84f)*depth
        val step=(.048f+.068f*s.point)*min(1f,a*7f)
        for (j in 0 until (if(little) 1 else 3)) {
            val u=(a-step*j).coerceAtLeast(0f)
            drawLine(col.copy(alpha=intensity*(.92f-j*.31f)),point(u),point((u-step).coerceAtLeast(0f)),w,StrokeCap.Round)
        }
        if(s.point>.66f)drawCircle(col.copy(alpha=.16f*intensity),w*2.46f,end)
        drawCircle(col.copy(alpha=intensity),w*.78f,end)
    }
}

// Coordinates in dp. The two note heads of the original 1024-unit SVG are
// the feet. Its beam holds the face and the two stems anchor the arms.
private fun DrawScope.mascot(t:Float,note:Painter,ink:Color,tint:ColorFilter,still:Boolean) {
    val p=unit((t-.41f)/.86f)
    val leap=4f*p*(1f-p)
    val land=unit((t-1.36f)/.32f)
    val hop=leap*14.7f+4f*land*(1f-land)*2.45f
    val crouch=sin(unit((t-.20f)/.25f)*PI.toFloat())*.115f+
        sin(unit((t-1.23f)/.17f)*PI.toFloat())*.126f
    val cheer=if (still) .32f else smooth((t-.34f)/.28f)*(1f-smooth((t-1.21f)/.46f))
    val look=if (still) .33f else smooth((t-.04f)/.24f)*(1f-smooth((t-1.52f)/.65f))
    val bob=if(still) 0f else sin(t*4f*PI.toFloat()/3f)
    val up=cheer*1.08f
    val lift=hop+.52f*bob
    val shade=if(ink.luminance()>.4f) Color(0xff211506) else Color(0xfffff6df)
    val soft=if(ink.luminance()>.4f) Color(0xfff0895c) else Color(0xfff3c599)
    drawOval(ink.copy(alpha=.13f-.083f*leap),Offset(9f+5f*leap,46f),
        Size(30f-10f*leap,2.4f-leap))
    translate(1.5f*leap,-lift) {
        rotate(3f*look-11f*leap+bob*1.7f,Offset(25f,31f)) {
            scale(1f+crouch*.55f-.034f*leap,1f-crouch+.04f*leap,Offset(24f,44.9f)) {
                // The arms lead the jump, with the right hand reaching for the light.
                for (side in intArrayOf(-1,1)) {
                    val left=side<0
                    val x=if(left) 19.5f else 37f
                    val y=if(left) 26.3f else 22.6f
                    val wave=sin((t-.5f)*16f)*cheer*1.65f
                    val hand=Offset(x+side*(11.9f-up*2.1f),
                        y+5.2f+side*bob*.86f-up*14.2f+side*wave-(if(left)0f else look*3f))
                    val elbow=Offset(x+side*7.9f,y+1.5f-up*1.5f+1.6f*bob)
                    val arm=Path().apply {
                        moveTo(x,y)
                        cubicTo(elbow.x,elbow.y+1.6f,hand.x-side*1.8f,hand.y+up*4.7f,hand.x,hand.y)
                    }
                    drawPath(arm,ink,style=Stroke(1.66f,cap=StrokeCap.Round))
                    drawCircle(ink,1.97f,hand)
                    val tip=hand+Offset(.37f*side,-up*2.34f)
                    drawLine(ink,hand,tip,1.6f,StrokeCap.Round)
                    drawLine(ink,hand,hand+Offset(2.5f*side,-up*1.18f),1.5f,StrokeCap.Round)
                }
                scale(1f/density,pivot=Offset.Zero) {
                    val side=52.dp.toPx()
                    with(note) { draw(Size(side,side),colorFilter=tint) }
                }
                // The beam slopes up 19 degrees. Draw the expression in its own frame.
                rotate(-19.1f,Offset(28.5f,14.55f)) {
                    val blink=if (still) 0f else 1f-smooth(abs(t-2.42f)/.093f)
                    for (x in floatArrayOf(24f,33f)) {
                        val eye=Offset(x+look*.61f,13.82f-.4f*look)
                        if (cheer>.52f) {
                            val crescent=Path().apply {
                                moveTo(eye.x-1.6f,eye.y+.67f)
                                cubicTo(eye.x-.9f,eye.y-1.25f,eye.x+.88f,eye.y-1.25f,eye.x+1.62f,eye.y+.67f)
                            }
                            drawPath(crescent,shade,style=Stroke(1.32f,cap=StrokeCap.Round))
                        } else {
                            val half=1.85f-blink*1.49f
                            drawOval(shade,eye-Offset(1.37f,half),Size(2.74f,2f*half))
                            if (blink<.45f) drawCircle(ink,.45f,eye+Offset(.44f,-.71f))
                        }
                        drawOval(soft.copy(alpha=.62f+.35f*cheer),Offset(x-1.52f,16f),Size(3.05f,1.15f))
                    }
                    val smile=Path().apply {
                        moveTo(26.7f,15.26f)
                        cubicTo(27.4f,16.9f+cheer,29.7f,16.9f+cheer,30.44f,15.26f)
                    }
                    drawPath(smile,shade,style=Stroke(1.16f,cap=StrokeCap.Round))
                    if (cheer>.52f) drawPath(smile,shade)
                }
            }
        }
    }
}

// A small cylindrical skyshot with a metal lip. The flare, trail, smoke and
// willow sparks all use the same launch clock as the pose of the note.
private fun DrawScope.skyshot(t:Float,ink:Color,still:Boolean) {
    val day=ink.luminance()<.4f
    val gold=if(day) Color(0xffc16216) else Color(0xffffba51)
    val pearl=if(day) Color(0xff91462b) else Color(0xfffff4c6)
    val hot=if(day) Color(0xffc23235) else Color(0xffff7968)
    val shell=Brush.horizontalGradient(listOf(Color(0xff571218),Color(0xffff7450),
        Color(0xffcb2c24),Color(0xff821d24),Color(0xff431821)),59f,71f)
    val brass=Brush.horizontalGradient(listOf(Color(0xffaa6317),Color(0xffffed99),
        Color(0xfff4ae49),Color(0xff9d5722),Color(0xffffda8f)),58f,72f)
    drawOval(ink.copy(alpha=.16f),Offset(54f,45f),Size(22f,2.9f))
    drawRoundRect(brass,Offset(56.3f,42f),Size(17.4f,4.1f),CornerRadius(1.2f))
    drawRoundRect(shell,Offset(59f,24.6f),Size(12f,19.5f),CornerRadius(1.45f))
    for(y in floatArrayOf(27.2f,40.4f)) drawOval(brass,Offset(59f,y),Size(12f,2.76f))
    drawRoundRect(brass,Offset(58f,23.1f),Size(14f,4.6f),CornerRadius(1.3f))
    drawOval(brass,Offset(58f,21.76f),Size(14f,3.8f))
    drawOval(Color(0xff29181b),Offset(59.3f,22.3f),Size(11.4f,2.48f))
    val star=Path().apply {
        moveTo(65f,30.2f)
        lineTo(66.2f,33.6f)
        lineTo(69f,34.66f)
        lineTo(66.2f,35.6f)
        lineTo(65f,39.1f)
        lineTo(63.8f,35.6f)
        lineTo(61f,34.66f)
        lineTo(63.8f,33.6f)
        close()
    }
    drawPath(star,Color(0xffffe79c))
    val age=t-.35f
    fun rising(f:Float):Offset {
        val v=unit(f)
        return Offset(65f+11.6f*v*v,23.5f-34f*(1.65f*v-.65f*v*v))
    }
    if (!still && t<.42f) {
        val fire=unit(t/.32f)
        for (i in 0..8) {
            val h=(i*.302f+5f*t)%1f
            val a=i*1.75f
            val pt=Offset(65f+sin(a)*h*5.3f,23.4f-h*(5f+7f*fire))
            drawCircle(if(i%2==0) gold else hot,(1f-h)*1.26f*fire,pt)
        }
    }
    if (age in 0f..1.52f) {
        if(!still) {
            for(i in 0..7) {
                val s=sparks[i]
                val z=unit(age/(.74f+.75f*s.point))
                val point=Offset(65f+z*18f*s.vx,22.5f-z*(15f+s.point*13f))
                drawCircle(ink.copy(alpha=.13f*(1f-z)),1.6f+z*5.8f,point)
            }
            flare(Offset(65f,23f),14f,gold,unit(1f-age*5f))
        }
        val q=age/.52f
        for(i in 0..33) {
            val f=q-i*.015f
            if(f !in 0f..1f) continue
            val a=1f-i/34f
            val pt=rising(f)
            drawLine(gold.copy(alpha=a*.94f),pt,rising(f-.022f),1.3f*a+.08f,StrokeCap.Round)
            if (i%2==0) drawCircle(pearl.copy(alpha=a),.8f*a,pt+Offset(sin(i*3.78f)*i*.073f,i*.07f))
        }
        if (q<1f) {
            val head=rising(q)
            flare(head,9.6f,gold,.82f)
            drawCircle(gold,2.1f,head)
            drawCircle(warm,1.18f,head)
        }
    }
    val burst=age-.52f
    if(burst<0f || burst>1.85f) return
    val center=rising(1f)
    flare(center,25f,gold,.48f*exp(-burst*6.8f))
    flare(center,12f,pearl,exp(-burst*6f))
    for (i in 0 until 80) {
        val r=sparks[i]
        val a=burst/(.8f+r.point*.55f)
        if (a>1.5f) continue
        val angle=i*2.399963f
        val radius=(if(i%4==0) 14f else 26f)*r.strength
        val vx=cos(angle)*radius
        val vy=sin(angle)*radius
        fun pos(f:Float):Offset {
            val d=1f-exp(-f*3.85f)
            return center+Offset(d*vx+1.2f*f,d*vy+11f*f*f)
        }
        val col=when {i%4==0 -> hot; i%3==0 -> pearl; else -> gold}
        val light=unit(1.55f-1.08f*a)*(.85f+.15f*sin(i+22f*a))
        val head=pos(a)
        val width=.54f+r.point*.7f
        for (j in 0..2) {
            val k=(a-j*.075f).coerceAtLeast(0f)
            drawLine(col.copy(alpha=light*(1f-j*.32f)),pos(k),pos((k-.076f).coerceAtLeast(0f)),
                width*(1f-j*.27f),StrokeCap.Round)
        }
        if(i%5==0) flare(head,3.3f,col,.4f*light)
        drawCircle(col.copy(alpha=light),width*.77f,head)
    }
}

@Composable
internal fun Teaser(hint:String,ink:Color,animate:Boolean,showBurst:Boolean) {
    val cycle=remember { Animatable(0f) }
    val still=!animate || !showBurst
    LaunchedEffect(still) {
        cycle.snapTo(0f)
        if (!still) while (true) {
            cycle.animateTo(3f,tween(3000,easing=LinearEasing))
            cycle.snapTo(0f)
        }
    }
    val note=painterResource(com.music.bitchord.R.drawable.founder_note)
    val tint=remember(ink) { ColorFilter.tint(ink) }
    // Rasterise this small animated illustration into one reusable transparent
    // surface. Keep native-density edges while avoiding hundreds of sub-pixel
    // gradient/path draws in the hardware renderer and the glass backdrop.
    val pixel=androidx.compose.ui.platform.LocalDensity.current
    val margin=with(pixel) { 52.dp.roundToPx() }
    val tile=remember(pixel) {
        ImageBitmap(with(pixel){144.dp.roundToPx()},margin*2,ImageBitmapConfig.Argb8888)
    }
    val pen=remember(tile) { androidx.compose.ui.graphics.Canvas(tile) }
    val layer=remember { CanvasDrawScope() }
    Box(Modifier.width(216.dp).height(52.dp)) {
        Canvas(Modifier.matchParentSize().semantics {
            contentDescription="Podium Air, open Founder’s Edition"
        }) {
            val time=if (still) 1.19f else cycle.value
            layer.draw(pixel,layoutDirection,pen,Size(tile.width.toFloat(),tile.height.toFloat())) {
                drawRect(Color.Transparent,blendMode=BlendMode.Clear)
                translate(0f,margin.toFloat()) {
                    scale(density,pivot=Offset.Zero) {
                        val attention=if (still) 0f else smooth((time-.34f)/.36f)*(1f-smooth((time-1.35f)/.68f))
                        val arrow=Path().apply {
                            moveTo(131f,32f)
                            cubicTo(117f,6.3f,75f,-1f,47f,13f)
                            moveTo(53f,4.8f)
                            lineTo(46.4f,13.3f)
                            lineTo(57f,15.1f)
                        }
                        drawPath(arrow,ink.copy(alpha=1f-.75f*attention),style=Stroke(1.54f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                        if (showBurst) skyshot(time,ink,still)
                        mascot(time,note,ink,tint,still)
                    }
                }
            }
            drawImage(tile,Offset(0f,-margin.toFloat()))
        }
        Text(hint,color=ink,fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,
            fontSize=17.sp,maxLines=1,modifier=Modifier.offset(136.dp,19.dp).widthIn(max=80.dp))
    }
}

@Composable
internal fun FireworkShow(event:Celebration,clock:State<Float>,foil:Color,quiet:Boolean) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha=1f-smooth((clock.value-3.35f)/1.6f) },contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val time=if(quiet) 1.32f else clock.value
            val side=size.minDimension
            drawRect(Brush.radialGradient(listOf(Color(0xff25180e),Color(0xff0f0b0a),Color(0xff060607)),center,side*.96f))
            if(event.fireworks) {
                for(i in 0..119) {
                    val s=sparks[i]
                    val p=Offset(size.width*s.point,size.height*(.5f+.5f*s.z))
                    drawCircle(warm.copy(alpha=.22f+.13f*sin(time*1.63f+i)),.54.dp.toPx()*s.strength,p)
                }
                sequence.forEachIndexed { i,s ->
                    display(Offset(size.width*s.x,size.height*s.y),time-s.delay-.53f,side*s.reach,s.hue,s.count,i,false)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal=19.dp).graphicsLayer {
            val t=clock.value
            alpha=smooth((t-.16f)/.58f)*(1f-smooth((t-2.7f)/.59f))
            translationY=(1f-smooth((t-.27f)/.81f))*16.dp.toPx()
        },horizontalAlignment=Alignment.CenterHorizontally) {
            Text("2 0 2 7",color=foil,fontSize=13.sp,letterSpacing=3.sp,fontWeight=FontWeight.Medium)
            Spacer(Modifier.height(9.dp))
            Text(if(event.title=="Happy New Year") "Happy\nNew Year" else event.title,
                color=Color(0xfffffaeb),fontSize=52.sp,lineHeight=52.sp,letterSpacing=(-2).sp,
                fontFamily=FontFamily.Serif,textAlign=TextAlign.Center)
            Spacer(Modifier.height(13.dp))
            Text(event.signature,color=foil,fontSize=23.sp,fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic)
        }
    }
}
