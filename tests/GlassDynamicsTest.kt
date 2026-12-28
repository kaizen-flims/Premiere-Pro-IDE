package com.music.bitchord.ui.components

import kotlin.math.abs

private fun near(value: Number, reference: Double, tolerance: Double = 0.00001) {
    check(abs(value.toDouble() - reference) < tolerance) { "Expected $reference, got $value" }
}

fun main() {
    // Reference states at 100 ms intervals from an independent matrix
    // exponential of the damped oscillator. The frame landmarks check
    // opening order, overshoot and recovery across refresh rates.
    for (hz in listOf(30, 60, 90, 120)) {
        val menu = MenuDynamics()
        val dt = 1.0 / hz
        val wide = MenuGeometry(340f, 24f, 48f, 48f, 364f, 312f, 30f, 0.5f)
        val tall = MenuGeometry(239f, 420f, 34f, 34f, 256f, 820f, 30f, 0.5f)
        near(tall.bounds(menu.frame).left, 222.0)
        near(tall.bounds(menu.frame).top, 403.0)
        near(wide.bounds(menu.frame).radius, 24.0)
        repeat(hz / 10) { menu.step(true, dt) }
        near(menu.frame.phase, 0.334785504)
        near(menu.frame.reach, 0.517855913)
        near(menu.frame.items, 0.0)
        repeat(hz / 10) { menu.step(true, dt) }
        near(menu.frame.phase, 0.713398622)
        near(menu.frame.reach, 0.960398216)
        near(menu.frame.extent, 0.955012722)
        near(menu.frame.crossReach, 0.893651170)
        near(menu.frame.crossExtent, 0.972202389)
        near(menu.frame.zoom, 0.974626734)
        near(menu.frame.items, 0.740914826)
        check(tall.bounds(menu.frame).left > 0)
        repeat(hz / 10) { menu.step(true, dt) }
        near(menu.frame.extent, 1.050042965)
        near(menu.frame.crossExtent, 1.106796055)
        near(menu.frame.items, 1.0)
        val peak = tall.bounds(menu.frame)
        check(peak.width in 277f..282f && peak.height in 856f..863f)
        check(peak.radius <= minOf(peak.width, peak.height) * 0.5f)
        check(tall.bounds(menu.frame).left < 0)
        repeat(hz * 2) { menu.step(true, dt) }
        near(wide.bounds(menu.frame).width, 364.0)
        near(tall.bounds(menu.frame).height, 820.0)
        near(wide.bounds(menu.frame).radius, 30.0)
        near(menu.frame.zoom, 1.0)
        repeat(hz / 10) { menu.step(false, dt) }
        near(menu.frame.phase, 0.456747948)
        near(menu.frame.items, 0.063449939)
        repeat(hz / 10) { menu.step(false, dt) }
        near(menu.frame.phase, 0.105465270)
        near(menu.frame.items, 0.0)
        // Reopening in flight retains the closing velocity.
        val before = menu.frame.phase
        menu.step(true, dt)
        val reopened = mapOf(30 to 0.115373690, 60 to 0.095052128, 90 to 0.094573771, 120 to 0.095733792)
        near(menu.frame.phase, reopened.getValue(hz))
        check(abs(menu.frame.phase - before) < 0.012)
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
    val expected = mapOf(3 to 1.05495084, 6 to 1.09527101, 9 to 1.10512470, 12 to 1.07494936,
        18 to 0.99725298, 27 to 0.99686359, 36 to 1.00092018, 45 to 0.99987457)
    for (i in 1..45) {
        tap.step(i <= 9, 0.0, 0.0, 53.0, 53.0, 1.0 / 60)
        expected[i]?.let { near(tap.frame.sx, it); near(tap.frame.sy, it) }
    }
    println("Glass motion passed reference samples, anchor geometry, reversal and pull at 30/60/90/120 Hz.")
}
