// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.framework.notification

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import com.rosan.installer.R
import com.rosan.installer.data.session.handler.BroadcastHandler
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.sortedBest
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.usecase.GetAppIconUseCase
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.config.Authorizer

class NotificationHelper(
    private val context: Context,
    private val session: InstallerSessionRepository,
    private val getAppIcon: GetAppIconUseCase,
) {
    enum class Channel(val value: String) {
        InstallerChannel("installer_channel"),
        InstallerProgressChannel("installer_progress_channel"),
        InstallerLiveChannel("installer_live_channel"),
    }

    enum class Icon(@param:DrawableRes val resId: Int) {
        LOGO(R.drawable.ic_notification_logo),
        Working(R.drawable.round_hourglass_empty_24),
        Pausing(R.drawable.round_hourglass_disabled_24),
    }

    val openIntent: PendingIntent = BroadcastHandler.openIntent(context, session)
    val analyseIntent: PendingIntent = BroadcastHandler.namedIntent(context, session, BroadcastHandler.Name.Analyse)
    val installIntent: PendingIntent = BroadcastHandler.namedIntent(context, session, BroadcastHandler.Name.Install)
    val cancelIntent: PendingIntent = BroadcastHandler.namedIntent(context, session, BroadcastHandler.Name.Cancel)
    val finishIntent: PendingIntent = BroadcastHandler.namedIntent(context, session, BroadcastHandler.Name.Finish)

    internal fun contentIntent(showDialog: Boolean): PendingIntent? = if (showDialog || !session.config.installMode.isNotification) openIntent else null

    internal fun createBaseBuilder(progress: ProgressEntity, channel: Channel, contentIntent: PendingIntent?): NotificationCompat.Builder {
        val ongoing = progress !is ProgressEntity.InstallSuccess && progress !is ProgressEntity.InstallFailed && progress !is ProgressEntity.InstallCompleted
        return NotificationCompat.Builder(context, channel.value)
            .setSmallIcon(progressIcon(progress).resId)
            .setContentIntent(contentIntent)
            .setDeleteIntent(finishIntent)
            .setOnlyAlertOnce(ongoing)
            .setOngoing(ongoing)
    }

    private fun progressIcon(progress: ProgressEntity): Icon = when (progress) {
        ProgressEntity.Ready,
        ProgressEntity.InstallResolving,
        ProgressEntity.InstallResolveSuccess,
        ProgressEntity.InstallAnalysing,
        ProgressEntity.InstallAnalysedSuccess,
        is ProgressEntity.Installing,
        is ProgressEntity.InstallingModule,
        ProgressEntity.InstallSuccess,
        is ProgressEntity.InstallCompleted,
        -> Icon.Working

        else -> Icon.Pausing
    }

    internal fun selectedApps() = session.analysisResults.flatMap { it.appEntities }.filter { it.selected }.map { it.app }

    internal fun installPrompt() = InstallPrompt(session.analysisResults.flatMap { result -> result.appEntities.map { it.app } })

    internal class InstallPrompt(val apps: List<AppEntity>) {
        val isMixedModule = apps.any { it.sourceType == DataType.MIXED_MODULE_APK || it.sourceType == DataType.MIXED_MODULE_ZIP }
        val selectionDescriptionRes = when {
            isMixedModule -> R.string.installer_mixed_module_apk_description_notification
            apps.any { it.packageName != apps.first().packageName } -> R.string.installer_multi_apk_description_notification
            else -> null
        }
    }

    internal fun batchResultText(progress: ProgressEntity.InstallCompleted): BatchResultText {
        val succeeded = progress.results.count { it.success }
        val total = progress.results.size
        val title = context.getString(R.string.installer_install_success)
        val success = context.getString(R.string.installer_live_channel_short_text_success)
        return if (succeeded == total) {
            BatchResultText(title, success, success)
        } else {
            BatchResultText("$title: $succeeded/$total", "$succeeded/$total $success", success)
        }
    }

    internal class BatchResultText(val title: String, val shortText: String, val contentText: String)

    fun unknownSourceDescription(): String = context.getString(R.string.installer_waiting_unknown_source_desc, context.getString(R.string.app_name))

    // Resolve specific launch intent considering privileged access
    fun getLaunchPendingIntent(packageName: String?): PendingIntent? {
        val launchIntent = packageName?.let {
            context.packageManager.getLaunchIntentForPackage(it)
        } ?: return null

        val supportsPrivileged = session.config.authorizer in listOf(
            Authorizer.Root,
            Authorizer.Shizuku,
            Authorizer.Customize,
        )

        return if (supportsPrivileged) {
            BroadcastHandler.privilegedLaunchAndFinishIntent(context, session)
        } else {
            BroadcastHandler.launchIntent(context, session, launchIntent)
        }
    }

    /**
     * Retrieves the large icon for notifications.
     * Supports both installation and uninstallation tasks.
     */
    suspend fun getLargeIconBitmap(preferSystemIcon: Boolean, currentBatchIndex: Int? = null): Bitmap? {
        // Priority 1: Check if this is an uninstallation task
        val uninstallPkg = session.uninstallInfo.value?.packageName

        // Priority 2: Check if this is a multi-install batch
        val entityFromQueue = if (currentBatchIndex != null && session.multiInstallQueue.isNotEmpty()) {
            session.multiInstallQueue.getOrNull(currentBatchIndex)?.app
        } else {
            null
        }

        // Priority 3: Resolve current selected entity for single install
        val entityToInstall = entityFromQueue
            ?: if (uninstallPkg == null) {
                val entities = selectedApps()
                entities.filterIsInstance<AppEntity.BaseEntity>().firstOrNull()
                    ?: entities.sortedBest().firstOrNull()
            } else {
                null
            }

        val iconSizePx = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)

        // Delegate to UseCase using the resolved package name
        return getAppIcon(
            sessionId = session.id,
            packageName = uninstallPkg ?: entityToInstall?.packageName ?: return null,
            entityToInstall = entityToInstall,
            iconSizePx = iconSizePx,
            preferSystemIcon = preferSystemIcon,
        )
    }
}
