package com.music.bitchord.founder

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import com.music.bitchord.ui.player.shareVideoIntent
import com.music.bitchord.ui.replay.sendIntent
import java.io.File
import kotlinx.coroutines.*

private const val IG="com.instagram.android"
// Both exports already live under the lyrics FileProvider's shared cache root.
private fun shareStory(ctx:Context,file:File,video:Boolean,appId:String?):Boolean {
    val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".fileprovider",file)
    val send=if(video) checkNotNull(shareVideoIntent(ctx,file)) else sendIntent(uri)
    send.clipData=ClipData.newRawUri("Podium Air",uri)

    fun launch(intent:Intent):Boolean = try {
        ctx.startActivity(intent)
        true
    } catch (_:android.content.ActivityNotFoundException) {
        false
    } catch (_:SecurityException) {
        false
    }

    // Only use Meta's dedicated route when the campaign has a registered app ID.
    if(appId!=null && launch(Intent("com.instagram.share.ADD_TO_STORY").apply {
        setPackage(IG)
        setDataAndType(uri,send.type)
        putExtra("source_application",appId)
        clipData=send.clipData
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    })) return true

    // Let Instagram resolve its supported share destinations. Keep the untargeted
    // original for the system chooser if Instagram is missing or disabled.
    return launch(Intent(send).setPackage(IG)) ||
        launch(Intent.createChooser(send,"Share Story"))
}

@Composable
internal fun ColumnScope.StoryPanel(edition:Edition,number:String,foil:Color) {
    val ctx=LocalContext.current
    val app=ctx.applicationContext
    val scope=rememberCoroutineScope()
    var still by remember { mutableStateOf<File?>(null) }
    var clip by remember { mutableStateOf<File?>(null) }
    var thumbnail by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var percent by remember { mutableIntStateOf(0) }
    var retry by remember { mutableIntStateOf(0) }
    fun report(e:Exception) {
        if(e is CancellationException) throw e
        Log.w("PodiumPress","Story export failed",e)
        message="Couldn’t prepare this Story. Check storage and try again."
    }
    LaunchedEffect(retry,number) {
        busy=true
        message=null
        try {
            val image=renderStory(app,number,edition,false)
            thumbnail=withContext(Dispatchers.IO) {
                checkNotNull(BitmapFactory.decodeFile(image.absolutePath, BitmapFactory.Options().apply { inSampleSize=2 }))
            }
            still=image
        } catch(e:Exception){report(e)}finally{busy=false}
    }
    fun prepare(video:Boolean) {
        if(busy)return
        busy=true
        percent=0
        message=null
        scope.launch {
            try {
                val file=if(!video) checkNotNull(still)
                    else (clip ?: renderStory(app,number,edition,true) { percent=it }.also { clip=it })
                ensureActive()
                if(!shareStory(ctx,file,video,FounderStore.edition.event.appId)) {
                    message="Couldn’t open a sharing app. Check Instagram and try again."
                }
            } catch(e:Exception){ report(e) }finally{busy=false}
        }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
        val photo=thumbnail
        if(photo!=null) Image(photo.asImageBitmap(),"Founder’s Edition Story",
            modifier=Modifier.fillMaxHeight().aspectRatio(9f/16f).clip(RoundedCornerShape(14.dp)))
        else if(busy) Text("Preparing the gold record…",color=foil,fontSize=14.sp)
    }
    Column(Modifier.fillMaxWidth().heightIn(max=234.dp).verticalScroll(rememberScrollState()).padding(vertical=12.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        val info=when {
            busy && still!=null -> "Rendering video · "+percent+"%"
            message!=null -> message.orEmpty()
            else -> "Choose Stories in Instagram to review before posting."
        }
        Text(info,color=Color(0xffd5cec0),textAlign=TextAlign.Center,fontSize=14.sp,lineHeight=18.sp)
        Spacer(Modifier.height(12.dp))
        if(still!=null) {
            GoldButton("Share image to Story",foil,!busy) { prepare(false) }
            Box(Modifier.padding(top=6.dp).fillMaxWidth().heightIn(min=50.dp).clip(CircleShape)
                .background(Color(0xff201d18)).clickable(role=Role.Button,enabled=!busy) {prepare(true)},
                contentAlignment=Alignment.Center) {
                Text("Share 10s video to Story",color=foil,fontSize=16.sp)
            }
        } else if(!busy) GoldButton("Retry",foil) {retry++}
    }
}
