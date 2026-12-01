// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.core.widgets.card

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** [PingPong] must follow the infinite reversed tweens the fluid background was built with. */
class PingPongTest {
    private fun assertMatchesCompose(durationMillis: Int, easing: Easing) {
        val compose = infiniteRepeatable<Float>(tween(durationMillis, easing = easing), RepeatMode.Reverse)
            .vectorize(Float.VectorConverter)
        val start = AnimationVector1D(0f)
        val end = AnimationVector1D(1f)
        val pingPong = PingPong(durationMillis, easing)
        // Three full back-and-forth cycles, sampled every 37 ms to avoid lining up with the period.
        var millis = 0L
        while (millis <= durationMillis * 6L) {
            val expected = compose.getValueFromNanos(millis * 1_000_000, start, end, start).value
            val actual = pingPong.fraction(millis / 1000f)
            assertTrue(abs(expected - actual) < 1e-3f, "t=${millis}ms expected=$expected actual=$actual")
            millis += 37
        }
    }

    @Test fun fastOutSlowIn() = assertMatchesCompose(4500, FastOutSlowInEasing)

    @Test fun linearOutSlowIn() = assertMatchesCompose(3800, LinearOutSlowInEasing)

    @Test fun customBezier() = assertMatchesCompose(5200, CubicBezierEasing(0.4f, 0f, 0.2f, 1f))

    @Test fun fastOutLinearIn() = assertMatchesCompose(4200, FastOutLinearInEasing)
}
