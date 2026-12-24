package com.music.bitchord.playback

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/** Timing policy for the player and download queue. No Android dependencies. */
internal object FastMedia {
    const val SEARCH_MS = 5_000L
    const val DOWNLOAD_MS = 10_000L

    fun shouldSearch(enabled: Boolean, playing: Boolean, ready: Boolean) =
        enabled && playing && ready

    fun safeLanding(start: Long, now: Long, bufferedTo: Long) =
        now >= 0 && now >= start - 500L && bufferedTo - now >= 1_000L

    // Rescue is lazy. Only a stalled or failed primary needs another initial source.
    suspend fun <T : Any> firstPlayable(
        primary: Deferred<Result<T>>,
        rescue: Deferred<T?>,
        headStartMs: Long = 1_500L,
    ): T {
        try {
            val early = withTimeoutOrNull(headStartMs) { primary.await() }
            early?.getOrNull()?.let { return it }
            if (early != null) return rescue.await() ?: early.getOrThrow()
            return select {
                primary.onAwait { it.getOrNull() ?: rescue.await() ?: it.getOrThrow() }
                rescue.onAwait { it ?: primary.await().getOrThrow() }
            }
        } finally {
            primary.cancel()
            rescue.cancel()
        }
    }

    // The fallback resolves a URL only. Exactly one route ever opens the output.
    suspend fun <T : Any> download(
        preferred: Deferred<T?>,
        fallback: Deferred<Result<T>>,
        budgetMs: Long = DOWNLOAD_MS,
    ): T {
        try {
            val best = withTimeoutOrNull(budgetMs) { preferred.await() }
            if (best != null) return best
            preferred.cancel()
            return fallback.await().getOrThrow()
        } finally {
            preferred.cancel()
            fallback.cancel()
        }
    }

    // Preserve source ranking for simultaneous responses, without waiting on
    // an earlier provider if another already returned a usable recording.
    suspend fun <K, T> nextReady(
        jobs: MutableList<Pair<K, Deferred<T?>>>,
        remaining: Long?,
    ): Pair<K, T?>? {
        if (jobs.isEmpty()) return null
        val ready = jobs.firstOrNull { it.second.isCompleted }
        val wait = suspend {
            select<Pair<K, Deferred<T?>>> {
                jobs.forEach { pair -> pair.second.onAwait { pair } }
            }
        }
        val winner = ready ?: (if (remaining == null) wait() else withTimeoutOrNull(remaining) { wait() })
            ?: return null
        jobs.remove(winner)
        return winner.first to winner.second.await()
    }
}
