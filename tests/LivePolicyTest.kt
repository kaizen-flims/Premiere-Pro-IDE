package com.music.bitchord.data.backup

// Plain JVM contract tests. Compile alongside LivePolicy.kt and kotlinx.serialization-json.
fun verifyLivePolicy() {
    val raw = """[{"id":1,"prefetch_tracks":2,"automatic_quality_search":true,"liquid_glass_allowed":true,"announcement":""}]"""
    check(LivePolicy.decode(raw) == LivePolicy())
    val custom = raw.replace(":2", ":0").replace("true", "false").replace("\"\"", "\"Maintenance at 10\"")
    check(LivePolicy.decode(custom) == LivePolicy(0, false, false, "Maintenance at 10"))
    check(LivePolicy.decode(raw.replace(":2", ":1")).prefetchTracks == 1)
    val malformed = listOf(
        "[]", "{}", "not json", raw + raw, raw.replace(":2", ":3"),
        raw.replace(":2", ":-1"), raw.replace(":2", ":\"1\""), raw.replace(":1", ":9"),
        raw.replace("true", "null"), raw.replace("true", "\"false\""),
        raw.replace("\"\"", "\"a\\nb\""), raw.replace("\"\"", "\"" + "x".repeat(321) + "\""),
        raw.replace("announcement", "missing"), raw.replace("\"\"", "null"),
    )
    for (bad in malformed) check(runCatching { LivePolicy.decode(bad) }.isFailure)
    check(LivePolicy.cached(custom, 100, 150) == LivePolicy(0, false, false, ""))
    check(LivePolicy.cached(custom, 100, 100 + LivePolicy.CACHE_MS) == LivePolicy())
    check(LivePolicy.cached(custom, 100, 99) == LivePolicy())
    check(LivePolicy.cached("bad", 100, 125) == LivePolicy())
    check(LivePolicy.cached(null, 100, 125) == LivePolicy())
    println("Live policy passed 22 checks")
}

class LivePolicyTest {
    @org.junit.Test fun contract() = verifyLivePolicy()
}
