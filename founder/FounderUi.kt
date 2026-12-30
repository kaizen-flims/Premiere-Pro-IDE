package com.music.bitchord.founder

import android.animation.ValueAnimator
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.music.bitchord.data.model.Song
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import kotlin.math.roundToInt

private val black=Color(0xFF080706)
private val ivory=Color(0xFFFFFAF0)
private val line=Color(0x38FFE2A6)
private fun Edition.foil()=Color(accent or 0xff000000.toInt())


@Composable
internal fun HomeMark(homeVisible:Boolean) {
    val store=FounderStore
    val eligible=store.active || (store.preview && store.edition.event.homePreview)
    val enabled=eligible || store.unlocked
    val quiet=AppSettings.reduceAnimation.collectAsStateWithLifecycle().value || !ValueAnimator.areAnimatorsEnabled()
    val normal=MaterialTheme.colorScheme.onBackground
    val ink=if(normal.luminance()>.45f) store.edition.foil() else Color(0xff835315)
    val haptics=LocalHapticFeedback.current
    var inView by remember { mutableStateOf(false) }
    Box(Modifier.height(52.dp).width(if (eligible) 178.dp else 52.dp)
        .onGloballyPositioned { coords->inView=coords.boundsInWindow().height>coords.size.height*.8f }
        .then(if (enabled) Modifier.clickable(interactionSource=remember { MutableInteractionSource() },
            indication=null,role=Role.Button,onClickLabel="Open Founder’s Edition") {
              if (!quiet) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              store.show(previewOnly=store.preview,logo=eligible)
          } else Modifier)) {
        Icon(painterResource(R.drawable.founder_note),
            contentDescription=if (enabled) "Podium Air, open Founder’s Edition" else "Podium Air",
            tint=if (eligible || store.accent!=null) ink else normal,modifier=Modifier.size(52.dp))
        if (eligible && homeVisible && !store.open) {
            Teaser(store.edition.event.hint,ink,inView && !quiet,store.edition.event.fireworks)
        }
    }
}

@Composable
internal fun FounderBadge() {
    val badge=FounderStore.showBadge ?: return
    val accent=FounderStore.edition.foil()
    Text(badge,modifier=Modifier.padding(top=5.dp).background(Color(0xFF241C12),CircleShape)
        .border(.5.dp,line,CircleShape).padding(horizontal=9.dp,vertical=3.dp),
        color=accent,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
}

@Composable
internal fun IconChoice() {
    val c=LocalContext.current
    var selected by remember { mutableStateOf(SleeveIcon.gold(c)) }
    if (!FounderStore.unlocked && !selected) return
    Row(Modifier.fillMaxWidth().clickable(role=Role.Button) {
        if (SleeveIcon.choose(c,!selected)) selected=!selected
        else Toast.makeText(c,"Couldn’t switch the app icon.",Toast.LENGTH_SHORT).show()
    }.padding(horizontal=16.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(black),contentAlignment=Alignment.Center) {
            Icon(painterResource(R.drawable.founder_note),null,tint=FounderStore.edition.foil(),modifier=Modifier.size(27.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Black & Gold app icon",color=MaterialTheme.colorScheme.onSurface,fontSize=16.sp)
            Text(if (selected) "Restore original · May return to Home" else "Switch icon · May return to Home",fontSize=13.sp,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Text("On",color=MaterialTheme.colorScheme.onSurface)
    }
}


@Composable
internal fun GoldButton(label:String,foil:Color,enabled:Boolean=true,action:()->Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(CircleShape)
        .background(Brush.linearGradient(listOf(Color(0xffffedc8),foil,Color(0xffd9ad6a))))
        .clickable(role=Role.Button,enabled=enabled,onClick=action)
        .padding(horizontal=15.dp,vertical=12.dp),contentAlignment=Alignment.Center) {
        Text(label,fontWeight=FontWeight.SemiBold,color=Color(0xff211507),fontSize=16.sp,textAlign=TextAlign.Center)
    }
}

@Composable
internal fun FounderDialog(edition:Edition,preview:Boolean,connected:Boolean,play:(List<Song>,String)->Boolean) {
    val store=FounderStore
    val quiet=AppSettings.reduceAnimation.collectAsStateWithLifecycle().value || !ValueAnimator.areAnimatorsEnabled()
    val event=edition.event
    val foil=edition.foil()
    var ready by remember { mutableStateOf(false) }
    var fallback by remember { mutableStateOf(false) }
    val clock=remember { Animatable(if(quiet) 1.5f else .38f) }
    val queue=rememberPartyQueue(event,connected,play)
    var panel by remember { mutableIntStateOf(0) }
    val dismiss:()->Unit={ if(panel!=0) panel=0 else store.open=false }
    val timing=(edition.revealMs/2150f).coerceIn(.65f,1.65f)
    LaunchedEffect(quiet) {
        if (quiet) { clock.snapTo(1.5f); delay(1550) }
        else clock.animateTo(3.17f,tween(3020,easing=LinearEasing))
        snapshotFlow { ready }.first { it }
        if (quiet) clock.snapTo(6.55f)
        else clock.animateTo(6.55f,tween((3380*timing).roundToInt(),easing=LinearEasing))
    }
    LaunchedEffect(Unit) {
        delay(10000)
        if(!ready) { fallback=true;ready=true }
    }
    val face by remember { derivedStateOf { clock.value>=4.9f } }
    val finished by remember { derivedStateOf { clock.value>=6.5f } }
    val number=store.number
    Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,
        decorFitsSystemWindows=false,dismissOnClickOutside=false)) {
      BoxWithConstraints(Modifier.fillMaxSize().background(black)) {
        val wide=maxWidth>maxHeight
        val w=maxWidth
        val h=maxHeight
        val discSize=if(wide) minOf(w*.51f,h*.86f) else minOf(w,h*.46f)
        // Reserve the complete wordmark strip even for large status bar cutouts.
        // The wax occupies 82% of the GL square. Center that visible profile
        // between the header and the letter after the full-size entrance.
        val safeTop=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+54.dp
        val safeBottom=if (wide) h-WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else h*.503f
        val clearance=(safeBottom-safeTop).coerceAtLeast(1.dp)
        val landingScale=(clearance.value/(discSize.value*.83f)).coerceIn(.1f,1f)
        val restingY=(safeTop+clearance*.5f)-h*.5f
        if (!finished) FireworkShow(event,clock.asState(),foil,quiet)
        Box(Modifier.align(Alignment.Center).size(discSize).graphicsLayer {
            val t=clock.value
            val glide=unit((t-3.17f)/1.2f)
            val left=(1f-glide)*(1f-glide)*(1f-1.18f*glide)
            val place=smooth((t-4.42f)/1.25f)
            translationX=if(t<=3.17f) 0f else -w.toPx()*(left*1.07f + if (wide) place*.248f else 0f)
            translationY=place*restingY.toPx()
            val zoom=1f-place*(1f-landingScale)
            scaleX=zoom
            scaleY=zoom
            alpha=if(t<=3.17f) .0001f else 1f
        }) {
            if(!fallback) key(quiet) {
                AndroidView(factory={ctx->Turntable(ctx,edition,quiet,{ready=true},{fallback=true;ready=true})},
                    update={ v->
                        v.roomOpacity=smooth((clock.value-4.57f)/1.24f)
                        v.rotating=clock.value>=4.08f && !quiet && panel==0
                        v.parked=panel!=0 || clock.value<=3.17f
                        v.isEnabled=finished && panel==0
                    },modifier=Modifier.fillMaxSize())
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    for(i in 0..44) drawCircle(foil.copy(alpha=.38f+.29f*(i%3)),this.size.minDimension*(.405f-i*.0055f),
                        style=androidx.compose.ui.graphics.drawscope.Stroke(.9.dp.toPx()))
                }
                Icon(painterResource(R.drawable.founder_note),null,modifier=Modifier.size(52.dp).align(Alignment.Center),tint=foil)
            }
            // A fixed vignette hides the edge of the small GL viewport only after the handoff.
            Box(Modifier.matchParentSize().graphicsLayer { alpha=smooth((clock.value-4.6f)/1.23f) }
                .background(Brush.verticalGradient(0f to black,.092f to Color.Transparent,.905f to Color.Transparent,1f to black))
                .background(Brush.horizontalGradient(0f to black,.076f to Color.Transparent,.925f to Color.Transparent,1f to black)))
        }
        if(face) {
            val letter=if(wide) Modifier.align(Alignment.CenterEnd).fillMaxWidth(.5f).fillMaxHeight().statusBarsPadding()
                .padding(top=46.dp) else Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.503f)
            Box(letter.navigationBarsPadding().graphicsLayer {
                alpha=smooth((clock.value-4.9f)/1.12f)
                translationY=(1f-alpha)*22.dp.toPx()
            },contentAlignment=Alignment.Center) {
                Column(Modifier.widthIn(max=484.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal=21.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(if(preview) "2027    /    PREVIEW" else "2027    /    NO. "+number,color=foil,
                        fontSize=11.sp,letterSpacing=1.55.sp,fontWeight=FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text("Founder’s Edition",fontFamily=FontFamily.Serif,letterSpacing=(-1.1).sp,
                        fontSize=if(w<360.dp || wide) 32.sp else 36.sp,lineHeight=39.sp,color=ivory,textAlign=TextAlign.Center)
                    Spacer(Modifier.height(7.dp))
                    Text(edition.message,color=Color(0xffd3cbc0),fontSize=14.sp,lineHeight=18.sp,
                        textAlign=TextAlign.Center,modifier=Modifier.widthIn(max=334.dp))
                    Text("— Prem",color=ivory,fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,
                        fontSize=16.sp,modifier=Modifier.padding(vertical=5.dp))
                    if(event.music && event.tracks.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clip(RoundedCornerShape(15.dp))
                            .clickable(enabled=finished) {panel=1}.padding(horizontal=6.dp,vertical=4.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.founder_note),null,tint=foil,modifier=Modifier.size(23.dp))
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                                Text(event.album,fontSize=15.sp,color=ivory,fontWeight=FontWeight.SemiBold)
                                Text(queue.message,fontSize=12.sp,color=Color(0xffc6bfb4),lineHeight=15.sp)
                            }
                            Text("›",fontSize=26.sp,color=foil)
                        }
                    }
                    if(event.stories) {
                        Spacer(Modifier.height(6.dp))
                        GoldButton("Instagram Story",foil,finished) { panel=2 }
                    }
                    if(!preview) {
                        Text(if(store.gold) "Restore my colours" else "Use Champagne Gold",color=foil,
                            fontWeight=FontWeight.Medium,fontSize=15.sp,modifier=Modifier.clip(CircleShape)
                            .clickable(role=Role.Button,enabled=finished) { store.finish(!store.gold) }
                            .padding(horizontal=18.dp,vertical=14.dp))
                    } else {
                        Text("Preview only · No rewards unlocked",color=Color(0xffbeb5a9),fontSize=12.sp,
                            modifier=Modifier.padding(vertical=10.dp))
                    }
                }
            }
        }
        if(panel!=0) {
            Column(Modifier.fillMaxSize().background(black).systemBarsPadding()
                .padding(horizontal=22.dp).padding(top=62.dp,bottom=12.dp)) {
                Text(if(panel==1) event.album else "Instagram Story",fontSize=32.sp,fontFamily=FontFamily.Serif,
                    color=ivory,letterSpacing=(-.9).sp,lineHeight=36.sp)
                Spacer(Modifier.height(14.dp))
                if (panel==1) PlaylistPanel(event,queue,foil) { panel=0 }
                else StoryPanel(edition,number,foil)
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=16.dp,vertical=4.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if(finished) {
                Icon(painterResource(R.drawable.founder_note),null,tint=ivory,modifier=Modifier.size(25.dp))
                Spacer(Modifier.width(7.dp))
                Text("Podium Air",color=ivory,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(CircleShape).semantics {
                contentDescription=if(panel==0) "Close Founder’s Edition" else "Back to record"
            }.clickable(role=Role.Button,onClick=dismiss),contentAlignment=Alignment.Center) {
                Canvas(Modifier.size(35.dp).background(Color(0x991e1913),CircleShape).border(.65.dp,line,CircleShape)) {
                    val d=this.size.minDimension*.153f
                    for (dir in listOf(1f,-1f)) drawLine(ivory,center+Offset(-d,-d*dir),center+Offset(d,d*dir),
                        1.55.dp.toPx(),StrokeCap.Round)
                }
            }
        }
      }
    }
}
