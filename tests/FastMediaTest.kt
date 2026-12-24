package com.music.bitchord.playback

import kotlinx.coroutines.*
import org.junit.Test

class FastMediaTest {
    @Test fun noSearchWhileBufferingOrDisabled() {
        for (mask in 0..7) check(FastMedia.shouldSearch(mask and 1 != 0, mask and 2 != 0, mask and 4 != 0) == (mask == 7))
        check(FastMedia.SEARCH_MS == 5_000L)
        check(FastMedia.DOWNLOAD_MS == 10_000L)
    }

    @Test fun avoidSwitchingOutsideProvedBuffer() {
        check(FastMedia.safeLanding(12000, 14600, 25000))
        check(!FastMedia.safeLanding(12000, 4000, 25000))
        check(!FastMedia.safeLanding(12000, 24700, 25000))
        check(!FastMedia.safeLanding(12000, 35000, 25000))
    }

    @Test fun immediateStartSkipsRescue() = runBlocking {
        var called = false
        val backup = async(start = CoroutineStart.LAZY) { called = true; "backup" }
        check(FastMedia.firstPlayable(CompletableDeferred(Result.success("base")), backup) == "base")
        check(!called)
    }

    @Test fun stalledAndFailedPrimariesGetRescue() = runBlocking {
        val stalled = CompletableDeferred<Result<String>>()
        check(FastMedia.firstPlayable(stalled, CompletableDeferred("backup"), 10L) == "backup")
        check(stalled.isCancelled)
        val failed = CompletableDeferred(Result.failure<String>(IllegalStateException()))
        check(FastMedia.firstPlayable(failed, CompletableDeferred("backup")) == "backup")
    }

    @Test fun losslessDoesNotWaitForFallback() = runBlocking {
        val fallback = CompletableDeferred<Result<String>>()
        check(FastMedia.download(CompletableDeferred("flac"), fallback) == "flac")
        check(fallback.isCancelled)
    }

    @Test fun deadlineChoosesFallbackAndCancelsSlowRequest() = runBlocking {
        val quality = CompletableDeferred<String?>()
        val fallback = CompletableDeferred(Result.success("aac"))
        check(FastMedia.download(quality, fallback, 25L) == "aac")
        check(quality.isCancelled)
    }

    @Test fun completedCandidateBeatsSlowFirstProvider() = runBlocking {
        val slow = CompletableDeferred<String?>()
        val jobs = mutableListOf<Pair<String, Deferred<String?>>>(
            "slow" to slow, "fast" to CompletableDeferred("flac"), "second" to CompletableDeferred("flac")
        )
        check(FastMedia.nextReady(jobs, 500L)?.first == "fast")
        check(FastMedia.nextReady(jobs, 0L)?.first == "second")
        check(FastMedia.nextReady(jobs, 5L) == null)
        slow.cancel()
    }

    @Test fun cancellingDownloadStopsBothResolvers() = runBlocking {
        val a = CompletableDeferred<String?>()
        val b = CompletableDeferred<Result<String>>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) { FastMedia.download(a,b) }
        job.cancelAndJoin()
        check(a.isCancelled && b.isCancelled)
    }
}
