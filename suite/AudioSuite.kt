package com.music.bitchord.ui.screens

import android.content.pm.PackageManager
import android.media.*
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.music.bitchord.playback.SleepTimer
import com.music.bitchord.suite.*
import java.io.File
import kotlinx.coroutines.*

private enum class Tool(val title:String) {
    Speaker("Speaker Cleaner"), Analyzer("Audio Analyzer"), Channel("Audio Channel Test"),
    Timer("Sleep Timer"), Converter("Audio Converter"), Voice("Voice Recorder"),
    Volume("Volume Test"), Ring("Ringtone Maker"), Quality("Audio Quality Checker")
}

@Composable internal fun AudioSuite() {
    var open by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf<Tool?>(null) }
    SettingsRow(title="Audio tools",subtitle="Inspect, record, trim and test audio",onClick={open=true})
    if(!open) return
    fun back(){ if(tool!=null) tool=null else open=false }
    AlertDialog(onDismissRequest={back()},title={ Text(tool?.title ?: "Audio tools") },
        confirmButton={ TextButton(onClick={back()}) { Text(if(tool==null) "Close" else "Back") } },
        text={ key(tool) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                val selected=tool
                if(selected==null) Tool.entries.forEach { item ->
                    OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick={tool=item}) { Text(item.title) }
                } else ToolPanel(selected)
            }
        } })
}

@Composable private fun ToolPanel(tool:Tool) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val owner=LocalLifecycleOwner.current
    var task by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<Uri?>(null) }
    var ready by remember { mutableStateOf<File?>(null) }
    var preview by remember { mutableStateOf<MediaPlayer?>(null) }
    var level by remember { mutableFloatStateOf(.04f) }
    var start by remember { mutableStateOf("0") }
    var end by remember { mutableStateOf("30000") }
    fun stopPreview(){ preview?.release(); preview=null }
    fun runTask(work:(Job)->String) {
        if(busy) return
        stopPreview()
        busy=true
        message=""
        task=scope.launch {
            try { message=withContext(Dispatchers.IO){ work(currentCoroutineContext().job) } }
            catch(e:CancellationException){ message="Stopped" }
            catch(e:Exception){ message=e.message ?: "Operation failed" }
            finally { busy=false }
        }
    }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) {
                stopPreview()
                if(tool in listOf(Tool.Volume,Tool.Channel,Tool.Speaker)) task?.cancel()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); stopPreview(); task?.cancel() }
    }
    val picker=rememberLauncherForActivityResult(OpenDocument()){ uri ->
        if(uri!=null) { stopPreview(); source=uri; ready=null; message="" }
    }
    val save=rememberLauncherForActivityResult(CreateDocument(if(tool==Tool.Voice) "audio/mp4" else "audio/wav")){ uri ->
        val file=ready
        if(uri!=null && file!=null) runTask { job ->
            ctx.contentResolver.openOutputStream(uri,"wt")?.use { dest ->
                file.inputStream().use { input ->
                    val bytes=ByteArray(65536)
                    while(true){
                        job.ensureActive()
                        val n=input.read(bytes)
                        if(n<0) break
                        dest.write(bytes,0,n)
                    }
                }
            } ?: error("Could not write the selected document")
            "Saved to $uri"
        }
    }
    when(tool) {
        Tool.Timer -> {
            val minutes by SleepTimer.minutes.collectAsState()
            val after by SleepTimer.afterTrack.collectAsState()
            Text(if(after) "Stops after this track" else minutes?.let { "Timer set for $it minutes" } ?: "Timer off")
            SleepTimer.PRESETS.forEach { n -> OutlinedButton(onClick={SleepTimer.start(n)}){Text("$n min")} }
            Button(onClick={SleepTimer.startAfterTrack()}){Text("After current track")}
            TextButton(onClick={SleepTimer.cancel()}){Text("Clear timer")}
        }
        Tool.Speaker,Tool.Volume,Tool.Channel -> {
            Text("Start at low media volume. Keep the device away from your ears. Stop if uncomfortable.")
            if(tool==Tool.Speaker) Text("A five-second pulsing tone may help with muffled sound. It cannot guarantee water or dust removal or repair hardware. Built-in speaker only.")
            if(tool==Tool.Channel) Text("Compare left and right at the same volume. Mono playback may combine both channels.")
            if(tool==Tool.Volume) {
                Text("Signal peak ${"%.1f".format(20*kotlin.math.log10(level))} dBFS · digital level only, not calibrated sound pressure")
                Slider(value=level,onValueChange={level=it},enabled=!busy,valueRange=.01f.. .15f)
            }
            val probes=when(tool){
                Tool.Channel -> listOf(Probe.Left,Probe.Right)
                Tool.Speaker -> listOf(Probe.Speaker)
                else -> listOf(Probe.Both)
            }
            probes.forEach { p ->
                Button(enabled=!busy,onClick={runTask { playProbe(ctx,p,level.toDouble(),it); "Finished" }}){Text("Play · ${p.label}")}
            }
        }
        Tool.Voice -> RecorderPanel { ready=it; message="" }
        else -> {
            OutlinedButton(enabled=!busy,onClick={picker.launch(arrayOf("audio/*","video/mp4"))}) {
                Text(if(source==null) "Choose audio or MP4" else "Change file")
            }
            source?.let { uri ->
                Text(uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file")
                if(tool==Tool.Ring) {
                    Text("Trim in milliseconds. Save the WAV to Ringtones, then select it in Android sound settings.")
                    OutlinedTextField(start,{start=it.filter(Char::isDigit).take(9); ready=null; stopPreview()},label={Text("Start (ms)")},enabled=!busy)
                    OutlinedTextField(end,{end=it.filter(Char::isDigit).take(9); ready=null; stopPreview()},label={Text("End (ms)")},enabled=!busy)
                }
                val write=tool==Tool.Ring || tool==Tool.Converter
                Button(enabled=!busy,onClick={
                    ready=null
                    runTask { job ->
                        val a=if(tool==Tool.Ring) start.toLongOrNull() ?: error("Enter start") else 0L
                        val b=if(tool==Tool.Ring) end.toLongOrNull() ?: error("Enter end") else null
                        require(b==null || b>a) { "End must be after start" }
                        val dest=if(write) File.createTempFile("suite-",".wav",ctx.cacheDir) else null
                        try {
                            val report=decodeFile(ctx,uri,dest,a,b,job,tool==Tool.Quality)
                            job.ensureActive()
                            with(androidx.compose.runtime.snapshots.Snapshot) { withMutableSnapshot { ready=dest } }
                            report
                        } catch(e:Exception){dest?.delete(); throw e}
                    }
                }) {Text(if(write) "Prepare WAV" else "Inspect audio")}
            }
        }
    }
    if(busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick={task?.cancel()}){Text("Stop")}
    }
    if(message.isNotEmpty()) Text(message)
    ready?.let { file ->
        OutlinedButton(enabled=!busy,onClick={
            if(preview!=null) stopPreview() else try {
                val player=MediaPlayer()
                preview=player
                player.setDataSource(file.path)
                player.setOnPreparedListener { it.start() }
                player.setOnCompletionListener { stopPreview() }
                player.setOnErrorListener { _,_,_-> stopPreview(); message="Preview unavailable"; true }
                player.prepareAsync()
            } catch(e:Exception){stopPreview(); message="Preview unavailable"}
        }) { Text(if(preview==null) "Preview" else "Stop preview") }
        Button(enabled=!busy,onClick={stopPreview(); save.launch("Podium-${tool.name}.${file.extension}")}){ Text("Save as…") }
    }
}

@Suppress("DEPRECATION")
@Composable private fun RecorderPanel(result:(File?)->Unit) {
    val ctx=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val scope=rememberCoroutineScope()
    val draft=remember { File(ctx.filesDir,"Podium-take.m4a") }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0) }
    var quiet by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }
    var recovered by remember { mutableStateOf(draft.length()>0L) }
    fun finish() {
        val r=recorder ?: return
        recorder=null
        try {
            r.stop()
            recovered=true
            result(draft)
            info="Draft stored in app storage. Save a copy before deleting."
        } catch(e:Exception) {
            recovered=draft.length()>0L
            info="Recording interrupted. The draft may be incomplete."
        } finally { r.release() }
    }
    fun begin(){
        if(preparing || recorder!=null || recovered) return
        preparing=true
        info=""
        result(null)
        scope.launch {
            var pending:MediaRecorder?=null
            try {
                withContext(Dispatchers.IO) {
                    val r=MediaRecorder()
                    pending=r
                    r.setAudioSource(MediaRecorder.AudioSource.MIC)
                    r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    r.setAudioSamplingRate(44100)
                    r.setAudioEncodingBitRate(128000)
                    r.setOutputFile(draft.path)
                    r.prepare()
                }
                check(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                val r=checkNotNull(pending)
                r.setOnErrorListener { _,_,_-> if(recorder===r) finish() }
                r.start()
                recorder=r
                pending=null
                elapsed=0
                paused=false
                quiet=false
            } catch(e:Exception){ info="Cannot record. Check microphone access and available storage." }
            finally { pending?.release(); preparing=false }
        }
    }
    val permission=rememberLauncherForActivityResult(RequestPermission()){ allowed ->
        if(allowed) begin() else info="Microphone permission denied. Allow microphone access in App info to record."
    }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _,e-> if(e==Lifecycle.Event.ON_STOP) finish() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); finish() }
    }
    LaunchedEffect(recorder,paused){
        val r=recorder ?: return@LaunchedEffect
        if(paused) return@LaunchedEffect
        var last=SystemClock.elapsedRealtime()
        var low=0
        while(isActive) {
            delay(100)
            val now=SystemClock.elapsedRealtime()
            elapsed+=now-last
            last=now
            low=if(runCatching { r.maxAmplitude }.getOrDefault(0)<330) low+1 else 0
            quiet=low>=15
        }
    }
    Text("AAC · M4A · private draft. Leaving the recorder stops the take.")
    if(info.isNotBlank()) Text(info)
    if(recovered) {
        LaunchedEffect(draft){result(draft)}
        var confirm by remember { mutableStateOf(false) }
        TextButton(onClick={
            if(!confirm) confirm=true else if(draft.delete()) { result(null); recovered=false; info="" }
        }) {Text(if(confirm) "Confirm deletion of draft" else "Delete draft")}
    } else if(recorder==null) {
        Button(enabled=!preparing,onClick={
            if(ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) begin()
            else permission.launch(android.Manifest.permission.RECORD_AUDIO)
        }) { Text(if(preparing) "Preparing…" else "Start recording") }
    } else {
        Text("%02d:%02d".format(elapsed/60000,elapsed/1000%60))
        Text(when { paused -> "Paused"; quiet -> "Possible silence · low input for 1.5 s"; else -> "Recording" })
        OutlinedButton(onClick={
            try { if(paused) recorder?.resume() else recorder?.pause(); paused=!paused }
            catch(e:Exception){finish()}
        }) { Text(if(paused) "Resume" else "Pause") }
        Button(onClick={finish()}){ Text("Finish take") }
    }
}
