// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.rosan.installer.R
import com.rosan.installer.domain.engine.usecase.GetAppIconUseCase
import com.rosan.installer.domain.notification.SessionNotifier
import com.rosan.installer.domain.privileged.provider.AppOpsProvider
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.AppPreferences
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.framework.notification.builder.AnimationContext
import com.rosan.installer.framework.notification.builder.InstallState
import com.rosan.installer.framework.notification.builder.InstallerNotificationBuilder
import com.rosan.installer.framework.notification.builder.LegacyNotificationBuilder
import com.rosan.installer.framework.notification.builder.MiIslandNotificationBuilder
import com.rosan.installer.framework.notification.builder.ModernNotificationBuilder
import com.rosan.installer.framework.notification.builder.NotificationPayload
import com.rosan.installer.framework.notification.builder.UserSettings
import com.rosan.installer.util.toast
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

class SessionNotifierImpl(
    private val context: Context,
    private val session: InstallerSessionRepository,
    private val appSettingsRepo: AppSettingsRepository,
    private val appOps: AppOpsProvider,
    getAppIcon: GetAppIconUseCase,
) : SessionNotifier {

    private companion object {
        const val MINIMUM_VISIBILITY_DURATION_MS = 400L
        const val XMSF_PACKAGE_NAME = "com.xiaomi.xmsf"
    }

    private val notificationManager = NotificationManagerCompat.from(context)
    private val notificationId = session.id.hashCode() and Int.MAX_VALUE
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Internal state flow to decouple data layer pushes from UI rendering ticks
    private val stateFlow = MutableStateFlow<Pair<ProgressEntity, Boolean>?>(null)
    private var isObserving = false
    private var sessionStartTime: Long = 0L

    private val throttle = NotificationThrottle()
    private var currentInstallKey: String? = null
    private var currentInstallStartTime: Long = 0L

    private lateinit var globalAuthorizer: Authorizer
    private val networkMutex = Mutex()
    private var isXiaomiNetworkBlocked = false
    private val xmsfUid: Int? by lazy {
        try {
            context.packageManager.getPackageUid(XMSF_PACKAGE_NAME, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private val helper by lazy { NotificationHelper(context, session, getAppIcon) }

    override fun updateState(progress: ProgressEntity, background: Boolean) {
        stateFlow.value = Pair(progress, background)
        if (!isObserving) {
            isObserving = true
            startInternalObserver()
        }
    }

    override fun showToast(message: String) {
        scope.launch(Dispatchers.Main) { context.toast(message) }
    }

    override fun cancel() {
        notificationManager.cancel(notificationId)
    }

    private fun startInternalObserver() {
        sessionStartTime = System.currentTimeMillis()
        scope.launch {
            val settings = appSettingsRepo.preferencesFlow.first()
            globalAuthorizer = settings.authorizer
            createNotificationChannels()
            observeNotifications(settings, notificationBuilder(settings))
        }
    }

    private fun notificationBuilder(settings: AppPreferences): InstallerNotificationBuilder = when (settings.notificationStyle) {
        NotificationStyle.STANDARD -> LegacyNotificationBuilder(context, session, helper)

        NotificationStyle.MI_ISLAND -> MiIslandNotificationBuilder(context, session, helper)

        NotificationStyle.LIVE_ACTIVITY -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            ModernNotificationBuilder(context, session, helper)
        } else {
            LegacyNotificationBuilder(context, session, helper)
        }
    }

    private fun notificationUpdates(builder: InstallerNotificationBuilder) = stateFlow.filterNotNull().let { states ->
        if (builder !is ModernNotificationBuilder) return@let states
        val ticker = flow {
            while (true) {
                emit(Unit)
                delay(200.milliseconds)
            }
        }
        combine(states, ticker) { state, _ -> state }.distinctUntilChanged { old, new ->
            val installing = new.first as? ProgressEntity.Installing
            old == new && !(new.second && installing != null && installing.writeProgress == null)
        }
    }

    private suspend fun observeNotifications(settings: AppPreferences, builder: InstallerNotificationBuilder) {
        notificationUpdates(builder).collect { (progress, background) ->
            val animation = if (builder is ModernNotificationBuilder) animatedProgress(progress) else 0f
            if (!background) {
                clearNotification()
            } else {
                postNotification(builder, progress, settings, animation)
                delayForVisibility(progress)
            }
        }
    }

    private fun animatedProgress(progress: ProgressEntity): Float {
        if (progress !is ProgressEntity.Installing || progress.writeProgress != null) {
            currentInstallKey = null
            return 0f
        }
        val key = "${progress.current}|${progress.total}|${progress.appLabel}"
        if (currentInstallKey != key) {
            currentInstallKey = key
            currentInstallStartTime = System.currentTimeMillis()
        }
        return (1f - 1f / (1f + (System.currentTimeMillis() - currentInstallStartTime) / 3000f)).coerceAtMost(0.95f)
    }

    private suspend fun delayForVisibility(progress: ProgressEntity) {
        val elapsedTime = System.currentTimeMillis() - sessionStartTime
        if (elapsedTime < MINIMUM_VISIBILITY_DURATION_MS && progress !is ProgressEntity.Finish &&
            progress !is ProgressEntity.InstallSuccess && progress !is ProgressEntity.InstallCompleted
        ) {
            delay((MINIMUM_VISIBILITY_DURATION_MS - elapsedTime).milliseconds)
        }
    }

    private fun createNotificationChannels() {
        val channels = listOf(
            NotificationChannelCompat.Builder(
                NotificationHelper.Channel.InstallerChannel.value,
                NotificationManagerCompat.IMPORTANCE_HIGH,
            )
                .setName(context.getString(R.string.installer_channel_name))
                .setDescription(context.getString(R.string.installer_channel_name_desc))
                .build(),
            NotificationChannelCompat.Builder(
                NotificationHelper.Channel.InstallerProgressChannel.value,
                NotificationManagerCompat.IMPORTANCE_LOW,
            )
                .setName(context.getString(R.string.installer_progress_channel_name))
                .setDescription(context.getString(R.string.installer_progress_channel_name_desc))
                .build(),
            NotificationChannelCompat.Builder(
                NotificationHelper.Channel.InstallerLiveChannel.value,
                NotificationManagerCompat.IMPORTANCE_HIGH,
            )
                .setName(context.getString(R.string.installer_live_channel_name))
                .setDescription(context.getString(R.string.installer_live_channel_name_desc))
                .build(),
        )
        channels.forEach { notificationManager.createNotificationChannel(it) }
    }

    private fun notificationPayload(progress: ProgressEntity, settings: AppPreferences, animation: Float) = NotificationPayload(
        state = InstallState(progress, isSameState = throttle.isSameStage(progress)),
        settings = UserSettings(
            showDialog = settings.showDialogWhenPressingNotification,
            preferSystemIcon = settings.preferSystemIcon,
            preferDynamicColor = settings.useDynColorFollowPkgIconForLiveActivity,
            miIslandOuterGlow = settings.useMiIslandOuterGlow,
        ),
        animation = AnimationContext(animation),
    )

    @SuppressLint("MissingPermission")
    private suspend fun postNotification(
        builder: InstallerNotificationBuilder,
        progress: ProgressEntity,
        settings: AppPreferences,
        animation: Float,
    ) {
        val notification = builder.build(notificationPayload(progress, settings, animation)) ?: return clearNotification()
        val style = if (builder is LegacyNotificationBuilder) NotificationStyle.STANDARD else settings.notificationStyle
        val now = System.currentTimeMillis()
        if (!throttle.shouldNotify(progress, style, now)) return
        if (builder is MiIslandNotificationBuilder) {
            notifyMiIsland(notification, settings)
        } else {
            notificationManager.notify(notificationId, notification)
        }
        throttle.record(progress, now)
    }

    private fun clearNotification() {
        throttle.clear()
        notificationManager.cancel(notificationId)
    }

    @SuppressLint("MissingPermission")
    private fun notifyMiIsland(notification: Notification, settings: AppPreferences) {
        val bypass = settings.useMiIslandBypassRestriction && settings.authorizer == Authorizer.Shizuku
        val targetUid = if (bypass) xmsfUid else null
        if (targetUid == null) {
            notificationManager.notify(notificationId, notification)
            return
        }
        scope.launch {
            networkMutex.withLock {
                postWithXmsfBlocked(targetUid, settings.useMiIslandBlockingIntervalMs, notification)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun postWithXmsfBlocked(uid: Int, intervalMs: Int, notification: Notification) {
        try {
            appOps.setPackageNetworkingEnabled(globalAuthorizer, uid, enabled = false)
            isXiaomiNetworkBlocked = true
            notificationManager.notify(notificationId, notification)
            delay(intervalMs.toLong().milliseconds)
        } catch (e: Exception) {
            Timber.e(e, "Mi Island notification bypass failed")
            notificationManager.notify(notificationId, notification)
        } finally {
            withContext(NonCancellable) { restoreXmsfNetwork(uid) }
        }
    }

    private suspend fun restoreXmsfNetwork(uid: Int) {
        if (!isXiaomiNetworkBlocked) return
        try {
            appOps.setPackageNetworkingEnabled(globalAuthorizer, uid, enabled = true)
        } catch (e: Exception) {
            Timber.e(e, "Failed to restore XMSF networking")
        } finally {
            isXiaomiNetworkBlocked = false
        }
    }

    override suspend fun cleanup() {
        cancel()
        scope.cancel()
        val targetUid = xmsfUid
        if (::globalAuthorizer.isInitialized && globalAuthorizer == Authorizer.Shizuku && targetUid != null) {
            withContext(Dispatchers.IO + NonCancellable) {
                networkMutex.withLock { restoreXmsfNetwork(targetUid) }
            }
        }
    }
}
