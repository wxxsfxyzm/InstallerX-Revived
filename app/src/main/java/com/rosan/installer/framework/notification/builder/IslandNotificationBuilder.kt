// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification.builder

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import com.rosan.installer.R
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.getInfo
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.framework.notification.NotificationHelper
import com.rosan.installer.util.getErrorMessage

internal abstract class IslandNotificationBuilder(
    protected val context: Context,
    protected val session: InstallerSessionRepository,
    protected val helper: NotificationHelper,
) : InstallerNotificationBuilder {

    protected data class IslandContent(
        val title: String,
        val shortText: String = title,
        val contentText: String = "",
        val isOngoing: Boolean = false,
        val showAppIcon: Boolean = false, // Flag to determine whether to display the app icon or the default logo
        val actionsList: List<IslandAction> = emptyList(),
        val progressValue: Int? = null,
        val contentIntent: PendingIntent? = null,
        val appIconBitmap: Bitmap? = null,
    ) {
        fun displayText(progress: ProgressEntity) = if (progress == ProgressEntity.InstallAnalysedSuccess) {
            contentText to title
        } else {
            title to contentText
        }
    }

    protected data class IslandAction(
        val key: String,
        val title: String,
        val pendingIntent: PendingIntent,
        val isHighlighted: Boolean = false,
    )

    private val cancel by lazy { IslandAction("cancel", context.getString(R.string.cancel), helper.finishIntent) }
    private val finish by lazy { IslandAction("finish", context.getString(R.string.finish), helper.finishIntent) }

    final override suspend fun build(payload: NotificationPayload): Notification? {
        val progress = payload.state.progress
        val content = contentFor(progress) ?: return null
        val intent = helper.contentIntent(payload.settings.showDialog)
        // Keep Xiaomi Island updates on one channel. Switching between the normal
        // installer and progress channels causes MIUI's island renderer to rebuild
        // the live notification between stages, which shows up as a flash or a
        // short black gap.
        val builder = helper.createBaseBuilder(progress, NotificationHelper.Channel.InstallerLiveChannel, intent)
            .setContentTitle(content.title)
        if (content.contentText.isNotEmpty()) builder.setContentText(content.contentText)
        content.progressValue?.let { builder.setProgress(100, it, progress is ProgressEntity.InstallPreparing && progress.progress < 0) }
        val icon = if (content.showAppIcon) {
            val index = if (progress is ProgressEntity.Installing && progress.total > 1) progress.current - 1 else null
            helper.getLargeIconBitmap(payload.settings.preferSystemIcon, index)
        } else {
            null
        }
        applyStyle(builder, payload, content.copy(contentIntent = intent, appIconBitmap = icon))
        return builder.build()
    }

    private fun contentFor(progress: ProgressEntity): IslandContent? = when (progress) {
        ProgressEntity.Finish, ProgressEntity.Error, is ProgressEntity.InstallAnalysedUnsupported -> null
        ProgressEntity.InstallAnalysedSuccess -> analysedContent()
        is ProgressEntity.Installing -> installingContent(progress)
        is ProgressEntity.InstallingModule -> installingContent(progress.output.lastOrNull())
        ProgressEntity.InstallSuccess -> successContent()
        is ProgressEntity.InstallCompleted -> completedContent(progress)
        ProgressEntity.InstallFailed -> failedContent()
        ProgressEntity.InstallWaitingUnknownSource -> unknownSourceContent()
        else -> preparationContent(progress)
    }

    private fun preparationContent(progress: ProgressEntity): IslandContent = when (progress) {
        ProgressEntity.InstallResolving -> IslandContent(
            context.getString(R.string.installer_resolving),
            context.getString(R.string.installer_live_channel_short_text_resolving),
            context.getString(R.string.installer_resolving_desc),
            isOngoing = true,
            actionsList = listOf(cancel),
        )

        ProgressEntity.InstallResolveSuccess -> IslandContent(
            context.getString(R.string.installer_resolve_success),
            context.getString(R.string.installer_live_channel_short_text_resolving),
            actionsList = listOf(cancel),
        )

        is ProgressEntity.InstallPreparing -> IslandContent(
            context.getString(R.string.installer_preparing),
            context.getString(R.string.installer_live_channel_short_text_preparing),
            context.getString(R.string.installer_preparing_desc),
            isOngoing = true,
            progressValue = progress.islandPercent(),
        )

        ProgressEntity.InstallResolvedFailed -> IslandContent(
            context.getString(R.string.installer_resolve_failed),
            context.getString(R.string.installer_live_channel_short_text_resolve_failed),
            session.error.getErrorMessage(context),
            actionsList = listOf(cancel),
        )

        ProgressEntity.InstallAnalysing -> IslandContent(
            context.getString(R.string.installer_analysing),
            context.getString(R.string.installer_live_channel_short_text_analysing),
            isOngoing = true,
            actionsList = listOf(cancel),
        )

        ProgressEntity.InstallAnalysedFailed -> IslandContent(
            context.getString(R.string.installer_analyse_failed),
            context.getString(R.string.installer_live_channel_short_text_analyse_failed),
            session.error.getErrorMessage(context),
            actionsList = listOf(cancel, IslandAction("retry", context.getString(R.string.retry), helper.analyseIntent)),
        )

        else -> IslandContent(context.getString(R.string.installer_ready), showAppIcon = true)
    }

    private fun analysedContent(): IslandContent {
        val prompt = helper.installPrompt()
        val descriptionRes = prompt.selectionDescriptionRes
        if (descriptionRes != null) {
            return IslandContent(
                context.getString(R.string.installer_prepare_install),
                context.getString(R.string.installer_live_channel_short_text_pending),
                context.getString(descriptionRes),
                actionsList = listOf(cancel),
            )
        }
        return IslandContent(
            context.getString(R.string.installer_prepare_type_unknown_confirm),
            context.getString(R.string.installer_live_channel_short_text_pending_install),
            prompt.apps.notificationTitle(),
            showAppIcon = true,
            actionsList = listOf(cancel, IslandAction("install", context.getString(R.string.install), helper.installIntent, true)),
        )
    }

    private fun installingContent(progress: ProgressEntity.Installing): IslandContent {
        val label = progress.appLabel ?: context.getString(R.string.installer_installing)
        val description = if (progress.total > 1) "(${progress.current}/${progress.total}) $label" else label
        return installingContent(description, progress.islandPercent())
    }

    private fun installingContent(description: String?, percent: Int? = null) = IslandContent(
        context.getString(R.string.installer_installing),
        context.getString(R.string.installer_live_channel_short_text_installing),
        description ?: context.getString(R.string.installer_installing),
        isOngoing = true,
        showAppIcon = true,
        progressValue = percent,
    )

    private fun successContent(): IslandContent {
        val apps = helper.selectedApps()
        val open = helper.getLaunchPendingIntent(apps.firstOrNull()?.packageName)
        return IslandContent(
            context.getString(R.string.installer_install_success),
            context.getString(R.string.installer_live_channel_short_text_success),
            apps.notificationTitle(),
            showAppIcon = true,
            actionsList = buildList {
                add(finish)
                if (open != null) add(IslandAction("open", context.getString(R.string.open), open, true))
            },
        )
    }

    private fun completedContent(progress: ProgressEntity.InstallCompleted): IslandContent {
        val text = helper.batchResultText(progress)
        return IslandContent(
            text.title,
            text.shortText,
            text.contentText,
            showAppIcon = true,
            actionsList = listOf(finish),
        )
    }

    private fun failedContent() = IslandContent(
        context.getString(R.string.installer_install_failed),
        context.getString(R.string.installer_live_channel_short_text_install_failed),
        helper.selectedApps().notificationTitle(),
        showAppIcon = true,
        actionsList = listOf(cancel, IslandAction("retry", context.getString(R.string.retry), helper.installIntent)),
    )

    private fun unknownSourceContent() = IslandContent(
        context.getString(R.string.installer_waiting_unknown_source),
        contentText = helper.unknownSourceDescription(),
        actionsList = listOf(
            IslandAction("unknown_source", context.getString(R.string.suggestion_allow_unknown_source), helper.openIntent, true),
            cancel,
        ),
    )

    private fun List<AppEntity>.notificationTitle() = if (isEmpty()) "" else getInfo(context).title

    protected abstract fun applyStyle(builder: NotificationCompat.Builder, payload: NotificationPayload, islandContent: IslandContent)
}

internal fun ProgressEntity.islandPercent(): Int? = when (this) {
    is ProgressEntity.InstallPreparing -> (progress * 100).toInt().takeIf { it >= 0 }

    is ProgressEntity.Installing -> {
        val completed = (current - 1).coerceAtLeast(0).toFloat()
        val fraction = (completed + (writeProgress ?: 0f)) / total.coerceAtLeast(1)
        (100 * fraction).toInt()
    }

    else -> null
}
