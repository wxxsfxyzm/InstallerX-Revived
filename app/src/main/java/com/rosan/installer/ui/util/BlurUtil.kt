// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.util

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import java.util.function.Consumer
import kotlin.math.roundToInt

private const val BLUR_ENTER_MILLIS = 300
private const val BLUR_EXIT_MILLIS = 200

/** The system usually clamps the radius to this value. */
private const val MAX_BLUR_RADIUS = 150

/**
 * Applies a window-level blur-behind effect (Android 12+).
 * Correctly handles Activity and Dialog windows, and respects system settings.
 *
 * Changes of the radius are animated. Set [useBlur] to false or [blurRadius] to 0 to fade the blur
 * out; removing this composable drops it at once.
 */
@Composable
fun WindowBlurEffect(useBlur: Boolean, blurRadius: Int = 30, exitMillis: Int = BLUR_EXIT_MILLIS) {
    // Window-level blur is only supported on Android 12 (API 31) and above.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

    val window = findCurrentWindow() ?: return
    val targetRadius = if (useBlur && isCrossWindowBlurEnabled()) blurRadius.coerceIn(0, MAX_BLUR_RADIUS) else 0
    val animatedRadius = remember(window) { Animatable(0f) }

    LaunchedEffect(window, targetRadius) {
        val duration = if (targetRadius > animatedRadius.value) BLUR_ENTER_MILLIS else exitMillis
        animatedRadius.animateTo(targetRadius.toFloat(), tween(duration)) {
            window.setBlurRadius(value.roundToInt())
        }
    }

    DisposableEffect(window) {
        // Ensure blur is removed when the composable leaves the tree.
        onDispose { window.setBlurRadius(0) }
    }
}

/** Whether window blur will really be drawn: enabled in the app, and supported and enabled by the system. */
@Composable
fun isWindowBlurActive(useBlur: Boolean): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isCrossWindowBlurEnabled() && useBlur

/**
 * Finds the [Window] instance for the current composition.
 */
@Composable
private fun findCurrentWindow(): Window? {
    val view = LocalView.current
    // 1. Check if we are in a Dialog (Compose Dialogs use DialogWindowProvider)
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    if (dialogWindow != null) return dialogWindow

    // 2. Otherwise, find the Activity window
    return LocalActivity.current?.window
}

/**
 * Reactive check for system-wide blur support.
 * Blur might be disabled by the user in Accessibility or automatically in Battery Saver mode.
 */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun isCrossWindowBlurEnabled(): Boolean {
    val context = LocalContext.current
    val wm = remember(context) { context.getSystemService(WindowManager::class.java) }

    // Initialize with the current real-time state instead of 'false'.
    var isEnabled by remember { mutableStateOf(wm.isCrossWindowBlurEnabled) }

    DisposableEffect(wm) {
        val listener = Consumer<Boolean> { enabled ->
            isEnabled = enabled
        }

        wm.addCrossWindowBlurEnabledListener(listener)

        onDispose {
            wm.removeCrossWindowBlurEnabledListener(listener)
        }
    }

    return isEnabled
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Window.setBlurRadius(radius: Int) {
    if (attributes.blurBehindRadius == radius) return

    // FLAG_BLUR_BEHIND is required for window blur to work.
    if (radius > 0) {
        addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    } else {
        clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    }
    attributes = attributes.apply { blurBehindRadius = radius }
}
