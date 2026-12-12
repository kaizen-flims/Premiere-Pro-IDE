package com.music.bitchord.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

// One replaceable foreground notice. Retain Android's notification path
// when backgrounded, inside a separate dialog window, or with glass off.
class PodiumNotice private constructor(private val context: Context, private val note: Note) {
    private class Note(val message: String, val length: Int)
    fun show() {
        if (active) current.value = note
        else Toast.makeText(context,note.message,note.length).show()
    }
    companion object {
        @Volatile private var active = false
        private val current = MutableStateFlow<Note?>(null)
        fun makeText(context: Context, text: CharSequence?, duration: Int) =
            PodiumNotice(context,Note(text?.toString().orEmpty(),duration))
        fun makeText(context: Context, res: Int, duration: Int) = makeText(context,context.getText(res),duration)

        @Composable
        fun Host(modifier: Modifier = Modifier) {
            val material = LocalPodiumMaterial.current
            val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
            val foreground = material.enabled && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
            DisposableEffect(foreground) {
                active = foreground
                onDispose { active = false; current.value = null }
            }
            val note by current.collectAsStateWithLifecycle()
            val accessibility = LocalAccessibilityManager.current
            LaunchedEffect(note) {
                val shown = note ?: return@LaunchedEffect
                val time = if (shown.length == Toast.LENGTH_LONG) 3900L else 2450L
                delay(accessibility?.calculateRecommendedTimeoutMillis(time, containsText=true) ?: time)
                current.compareAndSet(shown,null)
            }
            AnimatedContent(targetState=note,modifier=modifier,contentAlignment=Alignment.BottomCenter,
                transitionSpec = {
                    if (material.motion) (fadeIn(tween(145)) + slideInVertically(spring(.74f,405f)) { it } +
                        scaleIn(spring(.72f,370f),.86f)) togetherWith (fadeOut(tween(145)) + slideOutVertically { it/3 })
                    else EnterTransition.None togetherWith ExitTransition.None
                },label="Cloud notice") { shown ->
                if (shown != null) {
                    val shape = RoundedCornerShape(25.dp)
                    val body = if (material.blur && isGlassSupported()) Modifier.liquidGlass(shape,Color(0xD61A191E))
                        else Modifier.background(Color(0xFF222126),shape)
                    Text(shown.message, color=Color.White, style=MaterialTheme.typography.bodyMedium,
                        modifier=Modifier.widthIn(max=360.dp).then(body).podiumFacet(shape,false)
                            .semantics { liveRegion = LiveRegionMode.Polite }.padding(21.dp,14.dp))
                }
            }
        }
    }
}

@Composable
fun podiumNoticeInset(): Modifier = Modifier.navigationBarsPadding().imePadding()
    .padding(horizontal=20.dp,vertical=104.dp)
