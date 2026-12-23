package com.music.bitchord.data.backup

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object LiveConfig {
    private const val PATH = "/rest/v1/podium_live_config?id=eq.{channel}&select=id,prefetch_tracks,automatic_quality_search,liquid_glass_allowed,announcement,encore_enabled"
    private val previewReady = CompletableDeferred<Unit>()
    fun startPreviewFetch() { previewReady.complete(Unit) }
    private const val REFRESH_MS = 120_000L
    private val state = MutableStateFlow(LivePolicy.defaults(1))
    val current = state.asStateFlow()
    private val lock = Mutex()
    private var nextCheck = 0L
    private var loaded = false

    fun attach(owner: LifecycleOwner, context: Context) {
        val app = context.applicationContext
        owner.lifecycleScope.launch {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { watch(app) }
        }
    }

    // Activity and playback may overlap. They share one clock and one request.
    suspend fun watch(context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.applicationContext.getSharedPreferences("podium_live_config", Context.MODE_PRIVATE)
        val channel = LivePolicy.channel(context.packageName)
        val path = PATH.replace("{channel}", channel.toString())
        // The dedicated first-run preview waits for the tile before the first GET.
        // Production, normal development and subsequent launches never wait.
        if (context.packageName == LivePolicy.PREVIEW_PACKAGE && !prefs.contains("body")) {
            previewReady.await()
        }
        while (isActive) {
            val wait = lock.withLock {
                val now = SystemClock.elapsedRealtime()
                if (now < nextCheck) return@withLock nextCheck - now
                if (!loaded) {
                    state.value = LivePolicy.cached(prefs.getString("body", null),
                        prefs.getLong("saved", 0L), System.currentTimeMillis(), channel)
                    loaded = true
                }
                try {
                    val raw = CloudApi.request(path)
                    val policy = LivePolicy.decode(raw, channel)
                    ensureActive()
                    state.value = policy
                    val saved = prefs.getLong("saved", 0L)
                    val time = System.currentTimeMillis()
                    if (prefs.getString("body", null) != raw || time - saved !in 0L..3_600_000L) {
                        prefs.edit().putString("body", raw).putLong("saved", time).apply()
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    state.value = LivePolicy.cached(prefs.getString("body", null),
                        prefs.getLong("saved", 0L), System.currentTimeMillis(), channel)
                }
                nextCheck = SystemClock.elapsedRealtime() + REFRESH_MS
                REFRESH_MS
            }
            delay(wait)
        }
    }
}
