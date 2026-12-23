package com.music.bitchord.data.backup

// Plain JVM contract tests. Compile alongside LivePolicy.kt and kotlinx.serialization-json.
fun verifyLivePolicy() {
    val raw = """[{"id":1,"prefetch_tracks":2,"automatic_quality_search":true,"liquid_glass_allowed":true,"announcement":"","encore_enabled":true}]"""
    check(LivePolicy.decode(raw, 1) == LivePolicy())
    val custom = raw.replace(":2", ":0").replace("true", "false").replace("\"\"", "\"Maintenance at 10\"")
    check(LivePolicy.decode(custom, 1) == LivePolicy(0, false, false, "Maintenance at 10", false))
    check(LivePolicy.decode(raw.replace(":2", ":1"), 1).prefetchTracks == 1)
    val malformed = listOf(
        "[]", "{}", "not json", raw + raw, raw.replace(":2", ":3"),
        raw.replace(":2", ":-1"), raw.replace(":2", ":\"1\""), raw.replace(":1", ":9"),
        raw.replace("true", "null"), raw.replace("true", "\"false\""),
        raw.replace("\"\"", "\"a\\nb\""), raw.replace("\"\"", "\"" + "x".repeat(321) + "\""),
        raw.replace("announcement", "missing"), raw.replace("\"\"", "null"),
    )
    for (bad in malformed) check(runCatching { LivePolicy.decode(bad, 1) }.isFailure)
    check(LivePolicy.cached(custom, 100, 150, 1) == LivePolicy(0, false, false, "", false))
    check(LivePolicy.cached(custom, 100, 100 + LivePolicy.CACHE_MS, 1) == LivePolicy(encoreEnabled = false))
    check(LivePolicy.cached(custom, 100, 99, 1) == LivePolicy(encoreEnabled = false))
    check(LivePolicy.cached("bad", 100, 125, 1) == LivePolicy(encoreEnabled = false))
    check(LivePolicy.cached(null, 100, 125, 1) == LivePolicy(encoreEnabled = false))
    val preview = raw.replace("\"id\":1", "\"id\":2")
    val hidden = preview.replace("\"encore_enabled\":true", "\"encore_enabled\":false")
    check(LivePolicy.channel("com.podium.air") == 1)
    check(LivePolicy.channel("com.dev.podium.air.encore") == 2)
    check(LivePolicy.channel("com.dev.podium.air") == 2)
    check(LivePolicy.decode(preview, 2).encoreEnabled)
    check(LivePolicy.decode(hidden, 2) == LivePolicy(encoreEnabled = false))
    check(LivePolicy.cached(hidden, 100, 110, 1) == LivePolicy(encoreEnabled = false))
    check(!LivePolicy.cached(hidden, 100, 110, 2).encoreEnabled)
    check(runCatching { LivePolicy.decode(hidden, 1) }.isFailure)
    check(runCatching { LivePolicy.decode(raw, 2) }.isFailure)
    check(runCatching { LivePolicy.decode(raw.replace("encore_enabled", "absent"), 1) }.isFailure)
    check(runCatching { LivePolicy.decode(hidden.replace("false", "\"false\""), 2) }.isFailure)
    check(LivePolicy.decode(raw.replace("\"encore_enabled\":true", "\"encore_enabled\":false"), 1) ==
        LivePolicy(encoreEnabled = false))
    check(!LivePolicy.defaults(1).encoreEnabled)
    check(LivePolicy.defaults(2).encoreEnabled)
    check(LivePolicy.cached(null, 0, 1, 2).encoreEnabled)
    check(!LivePolicy.cached(raw, 1, 1 + LivePolicy.CACHE_MS, 1).encoreEnabled)
    println("Live policy passed 38 checks")
}

class LivePolicyTest {
    @org.junit.Test fun contract() = verifyLivePolicy()
}
