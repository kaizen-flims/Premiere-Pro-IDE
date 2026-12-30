package com.music.bitchord.founder

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.model.Song
import java.text.Normalizer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

internal data class Selection(val title:String,val artist:String)
internal data class Celebration(
    val title:String="Happy New Year",
    val signature:String="by Prem",
    val hint:String="Tap me!",
    val homePreview:Boolean=true,
    val fireworks:Boolean=true,
    val music:Boolean=true,
    val stories:Boolean=true,
    val album:String="December to Forever",
    val tracks:List<Selection> = emptyList(),
    val appId:String?=null
) {
    companion object {
        fun decode(data:JsonObject,old:Celebration):Celebration {
            fun flag(key:String,def:Boolean)=data[key]?.jsonPrimitive?.booleanOrNull ?: def
            fun label(o:JsonObject,key:String,limit:Int,fallback:String=""):String {
                val v=o[key]?.jsonPrimitive ?: return fallback
                require(v.isString && v.content.length in 1..limit && v.content.isNotBlank()
                    && v.content.none { it.isISOControl() })
                return v.content.trim()
            }
            val choices=data["tracks"]?.jsonArray?.let { a->
                require(a.size in 1..50)
                a.map {
                    val t=label(it.jsonObject,"title",110)
                    val by=label(it.jsonObject,"artist",96)
                    require(t.isNotBlank() && by.isNotBlank())
                    Selection(t,by)
                }.distinct()
            } ?: old.tracks
            return Celebration(label(data,"greeting",40,old.title),label(data,"signature",30,old.signature),
                label(data,"tap_hint",18,old.hint),flag("preview_home",old.homePreview),
                flag("fireworks",old.fireworks),flag("playlist_enabled",old.music),
                flag("stories_enabled",old.stories),label(data,"playlist_title",55,old.album),choices)
        }
    }
}

// Match only playable library files. Campaign data contains names, never stream URLs.
// No listening history or file identifiers leave the device.
private fun normal(text:String):String = Normalizer.normalize(text,Normalizer.Form.NFD)
    .lowercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }

private suspend fun library(ctx:Context,choice:List<Uri>,tracks:List<Selection>):List<Song?> = withContext(Dispatchers.IO) {
    suspend fun safe(load:suspend ()->List<Song>):List<Song> = try { load() }
    catch (e:CancellationException) { throw e } catch (_:Exception) { emptyList() }
    val chosen=choice.take(100).flatMap { uri -> safe { listOf(LocalMediaRepository.songFromUri(ctx,uri)) } }
    val downloaded=safe { LocalMediaRepository.getDownloadedSongs(ctx) }
    val local=safe { LocalMediaRepository.getLocalMusic(ctx) }
    val valid=(chosen+downloaded+local).filter { s ->
        val uri=s.localUri ?: return@filter false
        uri.startsWith("content://") || uri.startsWith("file://") || uri.startsWith("/")
    }.distinctBy { it.localUri }
    val index=valid.map { Triple(it,normal(it.title.substringBefore(" (feat.")),normal(it.artist)) }
    tracks.map { want ->
        val t=normal(want.title)
        val by=normal(want.artist)
        index.firstOrNull { (_,title,artist) ->
            ((title==t || title==t+"remastered" || title==t+"radioedit") &&
                (artist.startsWith(by) || by=="traditional" || artist=="unknownartist" || artist.isEmpty()))
                || title==by+t || title==t+by
        }?.first
    }
}

internal class PartyQueue {
    var items by mutableStateOf<List<Song?>>(emptyList())
    var selected by mutableStateOf<List<Uri>>(emptyList())
    var message by mutableStateOf("Checking your library…")
    var request by mutableIntStateOf(0)
}

@Composable
internal fun rememberPartyQueue(event:Celebration,connected:Boolean,
        play:(List<Song>,String)->Boolean):PartyQueue {
    val ctx=LocalContext.current.applicationContext
    val queue=remember { PartyQueue() }
    val currentPlay by rememberUpdatedState(play)
    val isConnected by rememberUpdatedState(connected)
    val fromHome=remember { FounderStore.fromLogo }
    LaunchedEffect(queue.request) {
        if (!event.music || event.tracks.isEmpty()) return@LaunchedEffect
        queue.message="Checking your library…"
        val resolved=library(ctx,queue.selected,event.tracks)
        queue.items=resolved
        val first=event.tracks.first()
        val available=resolved.filterNotNull()
        val label=first.title+" · "+first.artist
        if (resolved.firstOrNull()==null) {
            queue.message="Add "+first.title+" to start"
        } else if (fromHome || queue.request>0) {
            withTimeoutOrNull(4000) { snapshotFlow { isConnected }.first { it } }
            queue.message=when {
                !isConnected -> "Player connecting · Tap to retry"
                currentPlay(available,event.album) -> "Queued · "+label
                else -> "Switch to solo playback to start"
            }
        } else queue.message="Play · "+label
    }
    return queue
}


@Composable
internal fun ColumnScope.PlaylistPanel(event:Celebration,queue:PartyQueue,foil:Color,back:()->Unit) {
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files->
        if (files.isNotEmpty()) {
            queue.selected=(files+queue.selected).distinct().take(100)
            queue.request++
        }
    }
    val canPlay=queue.items.firstOrNull()!=null
    Text(queue.message,color=foil,fontSize=14.sp)
    Spacer(Modifier.height(8.dp))
    Text("Only songs available in your library play. The first track always opens the set.",
        color=Color(0xffc6beb2),fontSize=13.sp,lineHeight=17.sp)
    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical=12.dp)) {
        itemsIndexed(event.tracks) { i,t->
            Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically) {
                Text((i+1).toString().padStart(2,'0'),color=foil,fontSize=12.sp,modifier=Modifier.width(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title,color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
                    Text(t.artist,color=Color(0xffb8b3ac),fontSize=14.sp)
                }
                if (queue.items.getOrNull(i)!=null) Text("Ready",color=foil,fontSize=12.sp)
            }
        }
    }
    if (canPlay) GoldButton("Play from the beginning",foil) { queue.request++; back() }
    Box(Modifier.fillMaxWidth().heightIn(min=50.dp).clickable { launcher.launch(arrayOf("audio/*")) },
        contentAlignment=Alignment.Center) { Text("Choose audio files",color=foil,fontWeight=FontWeight.SemiBold) }
}
