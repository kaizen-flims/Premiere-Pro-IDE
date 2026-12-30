package com.music.bitchord.founder

import androidx.compose.runtime.*
import android.os.SystemClock
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

// Prepare only the first page of playlist metadata. The existing player owns audio,
// authentication and subsequent pages. No files, external intents or second player.
internal data class FounderSet(val browseId:String, val songs:List<Song>, val continuation:String?)

internal suspend fun openSet(id:String):FounderSet? {
    if (!id.matches(Regex("[A-Za-z0-9_-]{8,128}"))) return null
    val key=if (id.startsWith("VL")) id else "VL"+id
    val page=YtMusicRepository.browseSongs(key).getOrNull() ?: return null
    val songs=page.songs.filter { it.videoId.isNotBlank() }
    return if (songs.isEmpty()) null else FounderSet(key,songs,page.continuation)
}

// A first tap can take the in-flight request from Home. A second tap always
// gets a fresh playlist, including new tracks, without persisting track names.
private class Staged(private val id:String) {
    private var job:Deferred<FounderSet?>?=null
    private var created=0L
    fun prepare(scope:CoroutineScope) {
        if (job?.isActive==true) return
        created=SystemClock.elapsedRealtime()
        job=scope.async(Dispatchers.IO) {
            try { withTimeoutOrNull(9000) { openSet(id) } }
            catch (e:CancellationException) { throw e }
            catch (_:Exception) { null }
        }
    }
    suspend fun take():FounderSet? = coroutineScope {
        val cached=job
        job=null
        val warm=if (cached!=null && !cached.isCancelled && SystemClock.elapsedRealtime()-created<30000L) {
            try { cached.await() } catch (_:CancellationException) {
                currentCoroutineContext().ensureActive()
                null
            }
        } else null
        if (warm!=null) return@coroutineScope warm
        prepare(this)
        val request=job
        job=null
        request?.await()
    }
}

@Composable
internal fun FounderPlayback(home:Boolean,connected:Boolean,account:String?,play:(FounderSet)->Unit) {
    val state=FounderStore
    val event=state.edition.event
    val id=event.playlistId
    val eligible=state.active || (state.preview && event.homePreview)
    val stage=remember(account,id,eligible,event.music) { Staged(id) }
    val currentPlay by rememberUpdatedState(play)
    val ready by rememberUpdatedState(connected)
    val open=state.open
    val start=state.fromLogo
    LaunchedEffect(stage,home) {
        if (home && eligible && !open && event.music && id.isNotEmpty()) stage.prepare(this)
    }
    LaunchedEffect(open) {
        if (!open || !start || !event.music || !eligible || id.isEmpty()) return@LaunchedEffect
        if (!state.takePlayback()) return@LaunchedEffect
        val set=stage.take() ?: return@LaunchedEffect
        if (!ready) withTimeoutOrNull(4500L) { snapshotFlow { ready }.first { it } }
        currentCoroutineContext().ensureActive()
        if (ready && state.open && state.edition.event.music && id==state.edition.event.playlistId)
            currentPlay(set)
    }
}
