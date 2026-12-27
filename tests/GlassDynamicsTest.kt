package com.music.bitchord.ui.components

import kotlin.math.abs

private fun near(value: Number, reference: Double, tolerance: Double = 0.00001) {
    check(abs(value.toDouble() - reference) < tolerance) { "Expected $reference, got $value" }
}

fun main() {
    // Sampled from stepSpring in Liquid Glass UI engine.ts (bb7e6f7).
    for (hz in listOf(60, 90, 120)) {
        val menu = MenuDynamics()
        val dt = 1.0 / hz
        val wide = MenuGeometry(340f, 24f, 48f, 48f, 364f, 312f, 30f, 0.5f)
        val tall = MenuGeometry(239f, 420f, 34f, 34f, 256f, 820f, 30f, 0.5f)
        near(tall.bounds(menu.frame).left, 222.0)
        near(tall.bounds(menu.frame).top, 403.0)
        near(wide.bounds(menu.frame).radius, 24.0)
        repeat(hz / 10) { menu.step(true, dt) }
        near(menu.frame.phase, 0.15459056)
        near(menu.frame.reach, 0.57749043)
        near(menu.frame.items, 0.0)
        repeat(hz / 10) { menu.step(true, dt) }
        near(menu.frame.phase, 0.42742748)
        near(menu.frame.reach, 1.0856391)
        near(menu.frame.extent, 0.89329761)
        near(menu.frame.crossReach, 0.81422040)
        near(menu.frame.crossExtent, 0.72571279)
        near(menu.frame.zoom, 1.22)
        check(tall.bounds(menu.frame).left < 0)
        repeat(hz * 2) { menu.step(true, dt) }
        near(wide.bounds(menu.frame).width, 364.0)
        near(tall.bounds(menu.frame).height, 820.0)
        near(wide.bounds(menu.frame).radius, 30.0)
        near(menu.frame.zoom, 1.0)
        repeat(hz / 10) { menu.step(false, dt) }
        near(menu.frame.phase, 0.67495884)
        near(menu.frame.items, 1.0 / 6)
        repeat(hz / 10) { menu.step(false, dt) }
        near(menu.frame.phase, 0.30140705)
        near(menu.frame.items, 0.0)
        // Reopening in flight retains the closing velocity.
        val before = menu.frame.phase
        menu.step(true, dt)
        check(menu.frame.phase in 0.2..before)
        repeat(hz) { menu.step(true, dt) }
        repeat(hz) { menu.step(false, dt) }
        check(menu.frame == MenuFrame())
        val pull = ButtonDynamics()
        repeat(hz / 2) { pull.step(true, 14.0, 0.0, 53.0, 53.0, dt) }
        check(pull.frame.x in 4f..5f && pull.frame.sx > pull.frame.sy)
        repeat(hz * 2) { pull.step(false, 0.0, 0.0, 53.0, 53.0, dt) }
        check(pull.frame == ButtonFrame())
    }
    val tap = ButtonDynamics()
    val expected = mapOf(3 to 1.01812204, 6 to 1.04920846, 9 to 1.07312749, 12 to 1.06684585,
        18 to 1.01247752, 27 to 0.99387203, 36 to 1.00029310, 45 to 1.00029647)
    for (i in 1..45) {
        tap.step(i <= 9, 0.0, 0.0, 53.0, 53.0, 1.0 / 60)
        expected[i]?.let { near(tap.frame.sx, it); near(tap.frame.sy, it) }
    }
    println("Glass motion passed reference samples, anchor geometry, reversal and pull at 60/90/120 Hz.")
}
