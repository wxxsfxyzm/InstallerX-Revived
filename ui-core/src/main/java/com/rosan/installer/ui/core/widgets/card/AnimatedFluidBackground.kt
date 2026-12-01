// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.core.widgets.card

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * An animated gradient background for highlighted cards.
 *
 * The animation only advances while the hosting lifecycle is resumed, so it stops rendering when
 * its screen is covered by another one or the app goes to the background, and continues from the
 * same frame when it comes back.
 */
@Composable
fun AnimatedFluidBackground(baseColor: Color, enabled: Boolean, modifier: Modifier = Modifier) {
    if (!enabled) return

    Box(modifier = modifier) {
        AnimatedFluidBackgroundLayers(
            baseColor = baseColor,
        )
    }
}

/** Eases a fraction from 0 to 1 and back, matching an infinite tween that repeats in reverse. */
internal class PingPong(private val durationMillis: Int, private val easing: Easing) {
    fun fraction(elapsedSeconds: Float): Float {
        val phase = (elapsedSeconds * 1000f / durationMillis) % 2f
        return easing.transform(if (phase <= 1f) phase else 2f - phase)
    }
}

private class ColorFlow(val from: Color, val to: Color, val timing: PingPong) {
    fun at(elapsedSeconds: Float): Color = lerp(from, to, timing.fraction(elapsedSeconds))
}

private class FloatFlow(val from: Float, val to: Float, val timing: PingPong) {
    fun at(elapsedSeconds: Float): Float = lerpFloat(from, to, timing.fraction(elapsedSeconds))
}

private class FluidFlows(baseColor: Color) {
    val primary = ColorFlow(
        from = baseColor.copy(alpha = 0.9f),
        to = baseColor.copy(alpha = 0.6f).compositeOver(Color.Magenta.copy(alpha = 0.2f)),
        timing = PingPong(4500, FastOutSlowInEasing),
    )
    val secondary = ColorFlow(
        from = baseColor.copy(alpha = 0.7f).compositeOver(Color.Cyan.copy(alpha = 0.25f)),
        to = baseColor.copy(alpha = 0.85f).compositeOver(Color.Blue.copy(alpha = 0.15f)),
        timing = PingPong(3800, LinearOutSlowInEasing),
    )
    val accent = ColorFlow(
        from = baseColor.copy(alpha = 0.6f).compositeOver(Color.Yellow.copy(alpha = 0.1f)),
        to = baseColor.copy(alpha = 0.8f).compositeOver(Color.Green.copy(alpha = 0.18f)),
        timing = PingPong(5200, CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
    )
    val complement = ColorFlow(
        from = baseColor.copy(alpha = 0.5f).compositeOver(Color.Red.copy(alpha = 0.12f)),
        to = baseColor.copy(alpha = 0.75f).compositeOver(Color(0xFFFF6B35).copy(alpha = 0.2f)),
        timing = PingPong(4200, FastOutLinearInEasing),
    )
    val layerAlpha1 = FloatFlow(0.6f, 1f, PingPong(8000, FastOutSlowInEasing))
    val layerAlpha2 = FloatFlow(1f, 0.7f, PingPong(12000, LinearOutSlowInEasing))
    val layerAlpha3 = FloatFlow(0.8f, 1f, PingPong(10000, FastOutLinearInEasing))
}

/** Seconds the animation has run, advancing only while [running]. */
@Composable
private fun rememberRunningSeconds(running: Boolean): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    if (running) {
        LaunchedEffect(Unit) {
            var lastFrame = -1L
            while (true) {
                withFrameNanos { frame ->
                    if (lastFrame >= 0) seconds.floatValue += (frame - lastFrame) / 1_000_000_000f
                    lastFrame = frame
                }
            }
        }
    }
    return seconds
}

@Composable
private fun AnimatedFluidBackgroundLayers(baseColor: Color) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val seconds = rememberRunningSeconds(running = lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
    val flows = remember(baseColor) { FluidFlows(baseColor) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = flows.layerAlpha1.at(seconds.floatValue) },
    ) {
        val time = FluidTime(seconds.floatValue)
        val primaryFlow = flows.primary.at(time.seconds)
        val secondaryFlow = flows.secondary.at(time.seconds)
        val accentFlow = flows.accent.at(time.seconds)
        val time1 = time.time1
        val time2 = time.time2
        val microTime = time.microTime
        val width = size.width
        val height = size.height
        val centerX = width / 2
        val centerY = height / 2
        val maxRadius = maxOf(width, height)

        val flowCenters = listOf(
            Offset(
                x = centerX +
                    width * 0.45f * sin(time1 * 0.8f + 0.5f) +
                    width * 0.15f * cos(time2 * 0.7f),
                y = centerY +
                    height * 0.4f * cos(time1 * 0.9f) +
                    height * 0.12f * sin(time2 * 1.1f + 1.2f),
            ),
            Offset(
                x = centerX +
                    width * 0.5f * cos(time1 * 0.6f + 2.1f) +
                    width * 0.18f * sin(time2 * 0.9f + 0.8f),
                y = centerY +
                    height * 0.42f * sin(time1 * 0.7f + 1.5f) +
                    height * 0.15f * cos(time2 * 0.8f + 2f),
            ),
            Offset(
                x = centerX +
                    width * 0.38f * sin(time1 * 0.75f + 3.8f) +
                    width * 0.2f * cos(microTime * 1.2f),
                y = centerY +
                    height * 0.35f * cos(time1 * 0.85f + 2.7f) +
                    height * 0.17f * sin(microTime * 1f + 1.1f),
            ),
        )

        val radii = listOf(
            maxRadius * 0.8f + maxRadius * 0.12f * sin(microTime * 0.8f),
            maxRadius * 0.75f + maxRadius * 0.15f * cos(microTime * 0.9f + 1f),
            maxRadius * 0.85f + maxRadius * 0.1f * sin(microTime * 1.1f + 2.3f),
        )

        val colors = listOf(primaryFlow, secondaryFlow, accentFlow)

        for (i in flowCenters.indices) {
            val fluidColor = colors[i] // Extract color variable
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        fluidColor,
                        fluidColor.copy(alpha = fluidColor.alpha * 0.6f),
                        fluidColor.copy(alpha = 0f),
                    ),
                    center = flowCenters[i],
                    radius = radii[i],
                ),
                center = flowCenters[i],
                radius = radii[i],
            )
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = flows.layerAlpha2.at(seconds.floatValue) },
    ) {
        val time = FluidTime(seconds.floatValue)
        val primaryFlow = flows.primary.at(time.seconds)
        val secondaryFlow = flows.secondary.at(time.seconds)
        val accentFlow = flows.accent.at(time.seconds)
        val complementFlow = flows.complement.at(time.seconds)
        val time2 = time.time2
        val time3 = time.time3
        val microTime = time.microTime
        val width = size.width
        val height = size.height
        val centerX = width / 2
        val centerY = height / 2
        val maxRadius = maxOf(width, height)

        val fluidCenters = (0..4).map { i ->
            val phase = i * PI.toFloat() / 2.5f
            Offset(
                x = centerX +
                    width * 0.35f * sin(time2 * 0.6f + phase) +
                    width * 0.2f * cos(time3 * 0.5f + phase * 1.5f) +
                    width * 0.08f * sin(microTime * 1.5f + phase * 0.8f),
                y = centerY +
                    height * 0.32f * cos(time2 * 0.7f + phase * 1.2f) +
                    height * 0.25f * sin(time3 * 0.6f + phase * 0.7f) +
                    height * 0.1f * cos(microTime * 1.3f + phase * 1.3f),
            )
        }

        val fluidRadii = (0..4).map { i ->
            val baseRadius = maxRadius * (0.55f + 0.15f * sin(i.toFloat()))
            baseRadius + maxRadius * 0.12f * cos(microTime * (0.8f + i * 0.2f))
        }

        val fluidColors = listOf(
            secondaryFlow.copy(alpha = secondaryFlow.alpha * 0.8f),
            accentFlow.copy(alpha = accentFlow.alpha * 0.7f),
            complementFlow.copy(alpha = complementFlow.alpha * 0.9f),
            primaryFlow.copy(alpha = primaryFlow.alpha * 0.6f),
            secondaryFlow.copy(alpha = secondaryFlow.alpha * 0.75f),
        )

        for (i in fluidCenters.indices) {
            val fluidColor = fluidColors[i] // Extract color variable
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        fluidColor,
                        fluidColor.copy(alpha = fluidColor.alpha * 0.4f),
                        fluidColor.copy(alpha = fluidColor.alpha * 0.1f),
                        fluidColor.copy(alpha = 0f),
                    ),
                    center = fluidCenters[i],
                    radius = fluidRadii[i],
                ),
                center = fluidCenters[i],
                radius = fluidRadii[i],
            )
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = flows.layerAlpha3.at(seconds.floatValue) },
    ) {
        val time = FluidTime(seconds.floatValue)
        val primaryFlow = flows.primary.at(time.seconds)
        val secondaryFlow = flows.secondary.at(time.seconds)
        val accentFlow = flows.accent.at(time.seconds)
        val complementFlow = flows.complement.at(time.seconds)
        val time1 = time.time1
        val microTime = time.microTime
        val width = size.width
        val height = size.height
        val centerX = width / 2
        val centerY = height / 2
        val maxRadius = maxOf(width, height)

        val fastTime = microTime * 2.5f
        val mediumTime = time1 * 1.5f

        val texturePoints = (0..7).map { i ->
            val angle = i * 2 * PI.toFloat() / 8
            val dynamicRadius =
                width * 0.3f + width * 0.2f * sin(fastTime + angle * 1.5f)
            val turbulentOffset =
                width * 0.06f * cos(fastTime * 0.8f + angle * 2f)

            Offset(
                x = centerX +
                    dynamicRadius * cos(angle + mediumTime * 0.3f) +
                    turbulentOffset,
                y = centerY +
                    dynamicRadius * sin(angle + mediumTime * 0.3f) +
                    height * 0.05f * sin(fastTime * 1.2f + angle),
            )
        }

        for (i in texturePoints.indices) {
            val dynamicRadius =
                maxRadius * (0.2f + 0.1f * sin(fastTime + i * 0.5f))
            val opacity =
                0.25f + 0.15f * cos(fastTime * 0.7f + i * 0.3f)

            // Calculate base texture color beforehand
            val textureColor = when (i % 4) {
                0 -> primaryFlow
                1 -> secondaryFlow
                2 -> accentFlow
                else -> complementFlow
            }.copy(alpha = opacity)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        textureColor,
                        textureColor.copy(alpha = 0f),
                    ),
                    center = texturePoints[i],
                    radius = dynamicRadius,
                ),
                center = texturePoints[i],
                radius = dynamicRadius,
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val time1 = FluidTime(seconds.floatValue).time1
        val width = size.width
        val height = size.height
        val maxRadius = maxOf(width, height)

        val glowTime = time1 * 0.5f
        val glowCenter = Offset(width / 2, height / 2)
        val glowRadius =
            maxRadius * (0.75f + 0.15f * sin(glowTime * 0.6f))
        val glowIntensity =
            0.08f + 0.04f * cos(glowTime * 0.8f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    baseColor.copy(alpha = glowIntensity),
                    baseColor.copy(alpha = glowIntensity * 0.5f),
                    Color.Transparent,
                ),
                center = glowCenter,
                radius = glowRadius,
            ),
            center = glowCenter,
            radius = glowRadius,
        )
    }
}

/** The phase clocks every layer derives its motion from. */
private class FluidTime(val seconds: Float) {
    val time1 = seconds * 0.1f
    val time2 = seconds * 0.133f
    val time3 = seconds * 0.167f
    val microTime = seconds * 0.2f
}
