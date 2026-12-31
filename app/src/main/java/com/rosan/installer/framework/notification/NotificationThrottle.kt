// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification

import com.rosan.installer.domain.notification.isInstallPromptOrResult
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle

internal class NotificationThrottle {
    private companion object {
        const val UPDATE_INTERVAL_MS = 500L
        const val PROGRESS_THRESHOLD = 0.03f
    }

    private var lastUpdateTime = 0L
    private var lastStage: ProgressEntity? = null
    private var lastLogLine: String? = null
    private var lastProgress = -1f

    fun isSameStage(progress: ProgressEntity) = lastStage?.let { it::class == progress::class } == true

    fun shouldNotify(progress: ProgressEntity, style: NotificationStyle, now: Long): Boolean {
        val elapsed = now - lastUpdateTime
        if (progress is ProgressEntity.InstallingModule) {
            return elapsed > UPDATE_INTERVAL_MS && progress.output.lastOrNull() != lastLogLine
        }
        if (progress.isInstallPromptOrResult) return progress != lastStage
        if (progress is ProgressEntity.Installing) return shouldUpdateInstall(progress, style, elapsed)
        // A stage transition must be visible immediately. The interval throttle is only for
        // repeated updates within the same stage; otherwise fast resolve -> analyse transitions
        // can leave the notification showing the stale resolving state indefinitely.
        if (!isSameStage(progress)) return true
        if (elapsed < UPDATE_INTERVAL_MS) return false
        if (progress !is ProgressEntity.InstallPreparing) return true
        return progress.progress < 0 || (progress.progress > lastProgress && hasAdvanced(progress.progress))
    }

    private fun shouldUpdateInstall(progress: ProgressEntity.Installing, style: NotificationStyle, elapsed: Long): Boolean {
        if (!progress.matchesNotificationStage(lastStage)) return true
        if (elapsed < UPDATE_INTERVAL_MS) return false
        val fraction = progress.overallProgress() ?: return style == NotificationStyle.LIVE_ACTIVITY
        return fraction < lastProgress || hasAdvanced(fraction)
    }

    private fun hasAdvanced(fraction: Float) = fraction - lastProgress >= PROGRESS_THRESHOLD || fraction >= 0.99f

    fun record(progress: ProgressEntity, now: Long) {
        lastUpdateTime = now
        // Module output shares the timer but does not replace the last installation stage.
        if (progress is ProgressEntity.InstallingModule) {
            lastLogLine = progress.output.lastOrNull()
            return
        }
        lastStage = progress
        when (progress) {
            is ProgressEntity.InstallPreparing -> if (progress.progress >= 0) lastProgress = progress.progress
            is ProgressEntity.Installing -> progress.overallProgress()?.let { lastProgress = it }
            else -> Unit
        }
    }

    fun clear() {
        lastUpdateTime = 0L
        lastStage = null
        lastLogLine = null
        lastProgress = -1f
    }
}

// Progress can advance while the app icon loads or the system registers an island scene.
internal fun ProgressEntity.matchesNotificationStage(other: ProgressEntity?): Boolean = when (this) {
    is ProgressEntity.Installing ->
        other is ProgressEntity.Installing && current == other.current && total == other.total && appLabel == other.appLabel

    is ProgressEntity.InstallPreparing -> other is ProgressEntity.InstallPreparing

    is ProgressEntity.InstallingModule -> other is ProgressEntity.InstallingModule

    else -> this == other
}
