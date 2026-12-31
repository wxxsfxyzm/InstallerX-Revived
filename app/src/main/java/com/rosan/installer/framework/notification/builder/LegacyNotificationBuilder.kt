// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.framework.notification.builder

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.rosan.installer.R
import com.rosan.installer.domain.engine.model.packageinfo.getInfo
import com.rosan.installer.domain.notification.isInstallPromptOrResult
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.framework.notification.NotificationHelper
import com.rosan.installer.util.getErrorMessage

internal val ProgressEntity.standardNotificationChannel: NotificationHelper.Channel
    get() = if (isInstallPromptOrResult) NotificationHelper.Channel.InstallerChannel else NotificationHelper.Channel.InstallerProgressChannel

class LegacyNotificationBuilder(
    private val context: Context,
    private val session: InstallerSessionRepository,
    private val helper: NotificationHelper,
) : InstallerNotificationBuilder {

    override suspend fun build(payload: NotificationPayload): Notification? {
        val progress = payload.state.progress

        if (progress is ProgressEntity.Finish || progress is ProgressEntity.Error ||
            progress is ProgressEntity.InstallAnalysedUnsupported
        ) {
            return null
        }

        val builder = createBaseBuilder(progress, payload.settings.showDialog)
        val preferSystemIcon = payload.settings.preferSystemIcon

        return when (progress) {
            is ProgressEntity.Ready -> onReady(builder)
            is ProgressEntity.InstallResolving -> onResolving(builder)
            is ProgressEntity.InstallResolvedFailed -> onResolvedFailed(builder)
            is ProgressEntity.InstallResolveSuccess -> onResolveSuccess(builder)
            is ProgressEntity.InstallPreparing -> onPreparing(builder, progress)
            is ProgressEntity.InstallAnalysing -> onAnalysing(builder)
            is ProgressEntity.InstallAnalysedFailed -> onAnalysedFailed(builder)
            is ProgressEntity.InstallAnalysedSuccess -> onAnalysedSuccess(builder, preferSystemIcon)
            is ProgressEntity.Installing -> onInstalling(builder, progress, preferSystemIcon)
            is ProgressEntity.InstallingModule -> onInstallingModule(builder, progress, preferSystemIcon)
            is ProgressEntity.InstallWaitingUnknownSource -> onWaitingUnknownSource(builder, preferSystemIcon).build()
            is ProgressEntity.InstallFailed -> onInstallFailed(builder, preferSystemIcon).build()
            is ProgressEntity.InstallSuccess -> onInstallSuccess(builder, preferSystemIcon).build()
            is ProgressEntity.InstallCompleted -> onInstallCompleted(builder, progress).build()
            else -> null
        }
    }

    private fun createBaseBuilder(progress: ProgressEntity, showDialog: Boolean): NotificationCompat.Builder {
        val builder = helper.createBaseBuilder(progress, progress.standardNotificationChannel, helper.contentIntent(showDialog))

        val legacyProgressValue = when (progress) {
            is ProgressEntity.InstallResolving -> 0

            is ProgressEntity.InstallAnalysing -> 40

            is ProgressEntity.Installing -> {
                val installProgress = progress.overallProgress()
                    ?: if (progress.total > 0) {
                        (progress.current - 1).coerceAtLeast(0).toFloat() / progress.total.toFloat()
                    } else {
                        0.5f
                    }
                50 + (40 * installProgress).toInt()
            }

            is ProgressEntity.InstallingModule -> 70

            else -> null
        }
        legacyProgressValue?.let { builder.setProgress(100, it, false) }
        return builder
    }

    private fun onReady(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_ready))
        .addAction(0, context.getString(R.string.cancel), helper.finishIntent).build()

    private fun onResolving(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_resolving))
        .setContentText(context.getString(R.string.installer_resolving_desc))
        .build()

    private fun onPreparing(builder: NotificationCompat.Builder, progress: ProgressEntity.InstallPreparing) = builder.setContentTitle(context.getString(R.string.installer_preparing))
        .setContentText(context.getString(R.string.installer_preparing_desc))
        .setProgress(100, (progress.progress * 100).toInt(), progress.progress < 0)
        .addAction(0, context.getString(R.string.cancel), helper.cancelIntent).build()

    private fun onResolvedFailed(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_resolve_failed))
        .addAction(0, context.getString(R.string.cancel), helper.finishIntent).build()

    private fun onResolveSuccess(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_resolve_success))
        .addAction(0, context.getString(R.string.cancel), helper.finishIntent).build()

    private fun onAnalysing(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_analysing)).build()

    private fun onAnalysedFailed(builder: NotificationCompat.Builder) = builder.setContentTitle(context.getString(R.string.installer_analyse_failed))
        .addAction(0, context.getString(R.string.retry), helper.analyseIntent)
        .addAction(0, context.getString(R.string.cancel), helper.finishIntent).build()

    private suspend fun onAnalysedSuccess(builder: NotificationCompat.Builder, preferSystemIcon: Boolean): Notification {
        val prompt = helper.installPrompt()
        val descriptionRes = prompt.selectionDescriptionRes
        if (descriptionRes != null) {
            builder.setContentTitle(context.getString(R.string.installer_prepare_install))
                .setContentText(context.getString(descriptionRes))
            if (prompt.isMixedModule) builder.setLargeIcon(helper.getLargeIconBitmap(preferSystemIcon))
        } else {
            builder.setContentTitle(prompt.apps.getInfo(context).title)
                .setContentText(context.getString(R.string.installer_prepare_type_unknown_confirm))
                .setLargeIcon(helper.getLargeIconBitmap(preferSystemIcon))
                .addAction(0, context.getString(R.string.install), helper.installIntent)
        }
        return builder.addAction(0, context.getString(R.string.cancel), helper.finishIntent).build()
    }

    private suspend fun onInstalling(
        builder: NotificationCompat.Builder,
        progress: ProgressEntity.Installing,
        preferSystemIcon: Boolean,
    ): Notification {
        val appLabel = progress.appLabel ?: context.getString(R.string.installer_installing)
        val title =
            if (progress.total >
                1
            ) {
                "${context.getString(R.string.installer_installing)} (${progress.current}/${progress.total})"
            } else {
                appLabel
            }
        val content = if (progress.total > 1) appLabel else context.getString(R.string.installer_installing)
        return builder.setContentTitle(title).setContentText(content)
            .setLargeIcon(
                helper.getLargeIconBitmap(
                    preferSystemIcon,
                    if (progress.total >
                        1
                    ) {
                        progress.current - 1
                    } else {
                        null
                    },
                ),
            ).build()
    }

    private suspend fun onInstallingModule(
        builder: NotificationCompat.Builder,
        progress: ProgressEntity.InstallingModule,
        preferSystemIcon: Boolean,
    ): Notification = builder.setContentTitle(context.getString(R.string.installer_installing))
        .setContentText(
            progress.output.lastOrNull() ?: context.getString(R.string.installer_installing),
        ).setProgress(100, 50, true)
        .setLargeIcon(helper.getLargeIconBitmap(preferSystemIcon)).build()

    private suspend fun onWaitingUnknownSource(
        builder: NotificationCompat.Builder,
        preferSystemIcon: Boolean,
    ): NotificationCompat.Builder {
        val description = helper.unknownSourceDescription()
        return builder.setContentTitle(context.getString(R.string.installer_waiting_unknown_source))
            .setContentText(description)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(description),
            )
            .setLargeIcon(helper.getLargeIconBitmap(preferSystemIcon))
            .setOnlyAlertOnce(false)
            .addAction(0, context.getString(R.string.suggestion_allow_unknown_source), helper.openIntent)
            .addAction(0, context.getString(R.string.cancel), helper.finishIntent)
    }

    private suspend fun onInstallFailed(
        builder: NotificationCompat.Builder,
        preferSystemIcon: Boolean,
    ): NotificationCompat.Builder {
        val info = helper.selectedApps().getInfo(context)
        val contentText = context.getString(R.string.installer_install_failed)
        return builder.setContentTitle(info.title).setContentText(contentText).setStyle(
            NotificationCompat.BigTextStyle().setBigContentTitle(
                info.title,
            ).bigText("$contentText\n${session.error.getErrorMessage(context)}"),
        ).setLargeIcon(
            helper.getLargeIconBitmap(preferSystemIcon),
        ).addAction(0, context.getString(R.string.retry), helper.installIntent)
            .addAction(0, context.getString(R.string.cancel), helper.finishIntent)
    }

    private suspend fun onInstallSuccess(
        builder: NotificationCompat.Builder,
        preferSystemIcon: Boolean,
    ): NotificationCompat.Builder {
        val entities = helper.selectedApps()
        var newBuilder =
            builder.setContentTitle(
                entities.getInfo(context).title,
            ).setContentText(context.getString(R.string.installer_install_success))
                .setLargeIcon(helper.getLargeIconBitmap(preferSystemIcon))
        val openPendingIntent = helper.getLaunchPendingIntent(entities.firstOrNull()?.packageName)
        if (openPendingIntent != null) newBuilder = newBuilder.addAction(0, context.getString(R.string.open), openPendingIntent)
        return newBuilder.addAction(0, context.getString(R.string.finish), helper.finishIntent)
    }

    private fun onInstallCompleted(
        builder: NotificationCompat.Builder,
        progress: ProgressEntity.InstallCompleted,
    ): NotificationCompat.Builder {
        val text = helper.batchResultText(progress)
        return builder.setContentTitle(text.title)
            .setContentText(text.contentText)
            .addAction(0, context.getString(R.string.finish), helper.finishIntent)
    }
}
