package com.music.bitchord.founder

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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

@Composable
internal fun Teaser(hint:String,ink:Color,animate:Boolean,showBurst:Boolean) {
    val cycle=remember { Animatable(0f) }
    LaunchedEffect(animate,showBurst) {
        cycle.snapTo(0f)
        if (animate && showBurst) while (true) {
            cycle.animateTo(3f,tween(3000,easing=LinearEasing))
            cycle.snapTo(0f)
        }
    }
    Box(Modifier.width(174.dp).height(52.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val arc=Path().apply {
                moveTo(101.dp.toPx(),32.dp.toPx())
                cubicTo(89.dp.toPx(),12.dp.toPx(),66.dp.toPx(),12.dp.toPx(),54.dp.toPx(),26.dp.toPx())
                moveTo(55.dp.toPx(),17.dp.toPx())
                lineTo(53.dp.toPx(),27.dp.toPx())
                lineTo(63.dp.toPx(),26.dp.toPx())
            }
            drawPath(arc,ink,style=Stroke(width=1.45.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
            if (showBurst) display(Offset(39.dp.toPx(),3.dp.toPx()),
                if (animate) cycle.value-.53f else .34f,21.dp.toPx(),ink,27,3,true)
        }
        Text(hint,color=ink,fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,
            fontSize=17.sp,maxLines=1,modifier=Modifier.offset(106.dp,22.dp))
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
