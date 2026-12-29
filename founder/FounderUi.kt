package com.music.bitchord.founder

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.delay

private val black=Color(0xFF080706)
private val ivory=Color(0xFFFFFAF0)
private val line=Color(0x38FFE2A6)

internal object Edition {
    const val revealMs=2150
    const val dust=96
    const val pressing=1
    const val message="You made a little app I built for myself part of your day. Thank you for listening."
}

private object HintPlace:PopupPositionProvider {
    override fun calculatePosition(anchorBounds:IntRect, windowSize:IntSize,
        layoutDirection:LayoutDirection, popupContentSize:IntSize):IntOffset {
        val left=if (layoutDirection==LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right-popupContentSize.width
        return IntOffset(left.coerceIn(0,(windowSize.width-popupContentSize.width).coerceAtLeast(0)),
            anchorBounds.bottom.coerceIn(0,(windowSize.height-popupContentSize.height).coerceAtLeast(0)))
    }
}

@Composable
internal fun PreviewLogo(content: @Composable (Modifier) -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current.applicationContext
    val prefs=remember(context) { context.getSharedPreferences("new_year_241_preview",0) }
    var hint by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("seen",false)) {
            delay(600)
            if (!open) {
                hint=true
                prefs.edit().putBoolean("seen",true).apply()
                delay(6500)
                hint=false
            }
        }
    }
    Box {
        content(Modifier.semantics { contentDescription="Podium Air, open New Year preview" }
            .clickable(interactionSource=remember { MutableInteractionSource() },indication=null,
                role=Role.Button) { hint=false; open=true })
        if (hint && !open) Popup(popupPositionProvider=HintPlace) {
            Text("Tap the Podium Air logo for a New Year surprise.", color=ivory,
                fontSize=14.sp, lineHeight=19.sp, fontWeight=FontWeight.Medium,
                modifier=Modifier.widthIn(max=268.dp).padding(horizontal=14.dp)
                    .shadow(12.dp,RoundedCornerShape(22.dp))
                    .background(Color(0xFF201B14),RoundedCornerShape(22.dp))
                    .border(.75.dp,line,RoundedCornerShape(22.dp)).padding(horizontal=17.dp,vertical=13.dp))
        }
    }
    if (open) FounderDialog { open=false }
}

@Composable
private fun FounderDialog(dismiss: () -> Unit) {
    val edition=Edition
    val quiet=AppSettings.reduceAnimation.collectAsStateWithLifecycle().value || !ValueAnimator.areAnimatorsEnabled()
    val foil=Color(0xFFEECB89)
    var ready by remember { mutableStateOf(false) }
    var fallback by remember { mutableStateOf(false) }
    val fade=remember { Animatable(if (quiet) 1f else 0f) }
    LaunchedEffect(ready) {
        if (ready && !quiet) fade.animateTo(1f,tween(650,delayMillis=edition.revealMs/4,easing=FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(12000)
        if (!ready) { fallback=true; ready=true }
    }
    Dialog(onDismissRequest={ dismiss() },
        properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(black)) {
            val landscape=maxWidth>maxHeight
            val narrow=maxWidth<365.dp || landscape
            // Reserve a real strip for the wordmark, including tall cutouts.
            // Leave the whole vinyl surface touchable below the close button.
            val recordSize=if (landscape) Modifier.fillMaxHeight().fillMaxWidth(.49f)
                .statusBarsPadding().navigationBarsPadding().padding(top=44.dp)
                else Modifier.fillMaxWidth().fillMaxHeight(.552f).statusBarsPadding().padding(top=44.dp)
            Box(recordSize.align(if (landscape) Alignment.CenterStart else Alignment.TopCenter)) {
                if (!fallback) key(quiet) {
                    AndroidView(factory={ ctx ->
                        Turntable(ctx,edition,quiet,{ready=true},{fallback=true;ready=true})
                    }, modifier=Modifier.fillMaxSize())
                } else {
                    Icon(painterResource(R.drawable.founder_note),null,modifier=Modifier.align(Alignment.Center)
                        .fillMaxSize(.48f),tint=foil)
                }
                if (!ready && !fallback) {
                    Box(Modifier.matchParentSize().background(black),contentAlignment=Alignment.Center) {
                        Canvas(Modifier.fillMaxSize(.75f)) {
                            val r=size.minDimension*.48f
                            for (ring in 0..16) drawCircle(foil.copy(alpha=.08f+.09f*(ring%3)),
                                r*(1f-ring*.026f),style=androidx.compose.ui.graphics.drawscope.Stroke(.65.dp.toPx()))
                            drawCircle(foil.copy(alpha=.46f),r*.42f,
                                style=androidx.compose.ui.graphics.drawscope.Stroke(.75.dp.toPx()))
                        }
                        Icon(painterResource(R.drawable.founder_note),null,tint=foil,modifier=Modifier.size(44.dp))
                    }
                }
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to black,.102f to Color.Transparent,.886f to Color.Transparent,1f to black)))
                if (landscape) Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    0f to Color.Transparent,.895f to Color.Transparent,1f to black)))
            }
            val letter=if (landscape) Modifier.align(Alignment.CenterEnd).fillMaxWidth(.51f).fillMaxHeight().statusBarsPadding()
                .padding(top=42.dp) else Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.48f)
            Box(letter.navigationBarsPadding(),contentAlignment=Alignment.Center) {
                Column(Modifier.widthIn(max=480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal=22.dp,vertical=10.dp).graphicsLayer {
                        alpha=fade.value
                        translationY=(1f-fade.value)*18.dp.toPx()
                    },horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("HAPPY NEW YEAR   /   2027",color=foil,
                        fontSize=11.sp,letterSpacing=2.2.sp,fontWeight=FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Text("Founder’s Edition",fontFamily=FontFamily.Serif,letterSpacing=(-1.1).sp,
                        fontSize=if (narrow) 33.sp else 37.sp,
                        lineHeight=41.sp,textAlign=TextAlign.Center,color=ivory)
                    Spacer(Modifier.height(12.dp))
                    Text(edition.message,fontSize=15.sp,lineHeight=21.sp,color=Color(0xFFCEC6B9),
                        textAlign=TextAlign.Center,modifier=Modifier.widthIn(max=330.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("— Prem",fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,
                        fontSize=17.sp,color=ivory)
                    Spacer(Modifier.height(23.dp))
                    val action="Close preview"
                    Box(Modifier.fillMaxWidth().heightIn(min=53.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFFFE5AC),foil,Color(0xFFD9AD6A))))
                        .clickable(role=Role.Button,enabled=ready) { dismiss() }
                        .padding(vertical=13.dp,horizontal=16.dp),contentAlignment=Alignment.Center) {
                        Text(action,fontWeight=FontWeight.SemiBold,color=Color(0xFF211507),fontSize=16.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(if (fallback) "Founder’s Edition  ·  Preview" else "Drag the record to spin it",
                         color=Color(0xFFC4B7A0),fontSize=12.sp,textAlign=TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=16.dp,vertical=6.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.founder_note),null,tint=ivory,modifier=Modifier.size(27.dp))
                Text("Podium Air",color=ivory,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription="Close Founder’s Edition" }
                    .clickable(role=Role.Button,onClickLabel="Close") {
                    dismiss()
                },contentAlignment=Alignment.Center) {
                    Canvas(Modifier.size(36.dp).background(Color(0x851C1813),CircleShape).border(.65.dp,line,CircleShape)) {
                        val d=size.minDimension*.162f
                        for (dir in listOf(1f,-1f)) {
                            drawLine(ivory,center+Offset(-d,-d*dir),center+Offset(d,d*dir),1.65.dp.toPx(),StrokeCap.Round)
                        }
                    }
                }
            }
        }
    }
}
