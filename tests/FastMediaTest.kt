package com.music.bitchord.playback

import kotlinx.coroutines.*
import org.junit.Test

class FastMediaTest {
    @Test fun partialCacheOnlyRestartsAnOnlineOrphanWithNoHead() {
        for (mask in 0..31) {
            val restart = FastMedia.needsFreshStart(
                position = if (mask and 1 == 0) 0L else 500L,
                online = mask and 2 != 0,
                chosen = mask and 4 != 0,
                complete = mask and 8 != 0,
                hasHead = mask and 16 != 0,
            )
            check(restart == (mask == 2))
        }
    }

    @Test fun prefetchWaitsForCurrentAudio() {
        check(!FastMedia.canPrefetch(false, false))
        check(!FastMedia.canPrefetch(true, false))
        check(!FastMedia.canPrefetch(false, true))
        check(FastMedia.canPrefetch(true, true))
    }

    @Test fun missingBackupCannotLeaveLoaderWaitingOnPrimary() = runBlocking {
        val slow = CompletableDeferred<Result<String>>()
        val error = runCatching {
            FastMedia.start(80L) {
                FastMedia.firstPlayable(slow, CompletableDeferred<String?>(null), 5L)
            }
        }.exceptionOrNull()
        check(error is FastMedia.StartTimeout && slow.isCancelled)
    }

    @Test fun timeoutStopsBothWaiters() = runBlocking {
        val a = CompletableDeferred<Result<String>>()
        val b = CompletableDeferred<String?>()
        val error = runCatching {
            FastMedia.start(80L) { FastMedia.firstPlayable(a, b, 5L) }
        }.exceptionOrNull()
        check(error is FastMedia.StartTimeout && a.isCancelled && b.isCancelled)
    }

    @Test fun cancellationIsNotAPlaybackFailure() = runBlocking {
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            FastMedia.start<String> { awaitCancellation() }
        }
        job.cancelAndJoin()
        check(job.isCancelled)
        check(FastMedia.start { "ready" } == "ready")
    }

    @Test fun lateDirectStreamCanBeatSlowFallback() = runBlocking {
        val pending = CompletableDeferred<Result<String>>()
        val direct = CompletableDeferred<String?>("direct")
        check(FastMedia.firstPlayable(pending, direct, 0L) == "direct")
        check(pending.isCancelled)
    }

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
