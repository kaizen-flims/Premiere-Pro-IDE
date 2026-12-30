package com.music.bitchord.founder

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import java.io.File
import kotlinx.coroutines.*

private const val IG="com.instagram.android"
private fun mime(video:Boolean)=if(video)"video/mp4" else "image/png"
private fun instagram(ctx:Context,file:File,video:Boolean,appId:String):Intent {
    val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".fileprovider",file)
    return Intent("com.instagram.share.ADD_TO_STORY").apply {
        setPackage(IG)
        setDataAndType(uri,mime(video))
        putExtra("source_application",appId)
        clipData=ClipData.newUri(ctx.contentResolver,"Podium Air",uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

@androidx.annotation.RequiresApi(29)
private suspend fun saveStory(ctx:Context,file:File,video:Boolean)=withContext(Dispatchers.IO) {
    val resolver=ctx.contentResolver
    val collection=if(video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val values=ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME,file.name)
        put(MediaStore.MediaColumns.MIME_TYPE,mime(video))
        put(MediaStore.MediaColumns.RELATIVE_PATH,(if(video)"Movies" else "Pictures")+"/Podium Air")
        put(MediaStore.MediaColumns.IS_PENDING,1)
    }
    val uri=checkNotNull(resolver.insert(collection,values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { dest->file.inputStream().use { it.copyTo(dest) } }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING,0)
        ensureActive()
        check(resolver.update(uri,values,null,null)==1)
    } catch(e:Throwable) {
        resolver.delete(uri,null,null)
        throw e
    }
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
    var legacyFile by remember { mutableStateOf<File?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var manual by remember { mutableStateOf(false) }
    val id=FounderStore.edition.event.appId
    val installed=remember { runCatching { ctx.packageManager.getApplicationInfo(IG,0) }.isSuccess }
    val direct=id!=null && installed && !manual
    val done="Saved. Choose it from your gallery in Instagram Stories."
    fun report(e:Exception) {
        if(e is CancellationException) throw e
        Log.w("PodiumPress","Story export failed",e)
        message="Couldn’t prepare this Story. Check storage and try again."
    }
    val create=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { outcome->
        val file=legacyFile
        val uri=outcome.data?.data
        if(uri!=null && file!=null) scope.launch {
            busy=true
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(app.contentResolver.openOutputStream(uri)).use { dst->file.inputStream().use { it.copyTo(dst) } }
                }
                message=done
            } catch(e:Exception){report(e)}finally{busy=false}
        }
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
                if(direct && id!=null) {
                    try { ctx.startActivity(instagram(ctx,file,video,id)) }
                    catch (e:Exception) { manual=true; message="Instagram didn’t open. Save the Story and choose it in Instagram." }
                } else if(Build.VERSION.SDK_INT>=29) {
                    saveStory(app,file,video)
                    message=done
                } else {
                    legacyFile=file
                    create.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type=mime(video)
                        putExtra(Intent.EXTRA_TITLE,file.name)
                    })
                }
            } catch(e:Exception){ report(e) }finally{busy=false}
        }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
        val photo=thumbnail
        if(photo!=null) Image(photo.asImageBitmap(),"Founder’s Edition Story preview",
            modifier=Modifier.fillMaxHeight().aspectRatio(9f/16f).clip(RoundedCornerShape(14.dp)))
        else if(busy) Text("Preparing the gold record…",color=foil,fontSize=14.sp)
    }
    Column(Modifier.fillMaxWidth().heightIn(max=234.dp).verticalScroll(rememberScrollState()).padding(vertical=12.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        val info=when {
            busy && still!=null -> "Rendering video · "+percent+"%"
            message!=null -> message.orEmpty()
            direct -> "Open in Instagram Stories to review before posting."
            else -> "Save to your gallery, then add it to your Instagram Story."
        }
        Text(info,color=Color(0xffd5cec0),textAlign=TextAlign.Center,fontSize=14.sp,lineHeight=18.sp)
        Spacer(Modifier.height(12.dp))
        if(still!=null) {
            GoldButton(if(direct)"Share image to Story" else "Save image",foil,!busy) { prepare(false) }
            Box(Modifier.padding(top=6.dp).fillMaxWidth().heightIn(min=50.dp).clip(CircleShape)
                .background(Color(0xff201d18)).clickable(role=Role.Button,enabled=!busy) {prepare(true)},
                contentAlignment=Alignment.Center) {
                Text(if(direct)"Share 10s video to Story" else "Save 10s video",color=foil,fontSize=16.sp)
            }
        } else if(!busy) GoldButton("Retry",foil) {retry++}
    }
}
