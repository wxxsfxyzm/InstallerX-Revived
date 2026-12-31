// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.framework.privileged.provider

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import com.rosan.installer.BuildConfig
import com.rosan.installer.core.device.vivoIslandScene
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.privileged.provider.AppOpsProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.supportsVivoIslandScene
import com.rosan.installer.framework.privileged.core.execution.authorization.getSpecialAuth
import com.rosan.installer.framework.privileged.core.execution.authorization.requireGrantedWithoutPrompt
import com.rosan.installer.framework.privileged.core.execution.dispatcher.useDirectPrivileged
import com.rosan.installer.framework.privileged.core.execution.dispatcher.useUserService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

class AppOpsProviderImpl(
    private val context: Context,
    private val reflect: ReflectionProvider,
    private val capabilityProvider: DeviceCapabilityProvider,
) : AppOpsProvider {
    override suspend fun setDefaultInstaller(
        authorizer: Authorizer,
        customizeAuthorizer: String,
        component: ComponentName,
        lock: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            useDirectPrivileged(
                isSystemApp = capabilityProvider.isSystemApp,
                authorizer = authorizer,
                customizeAuthorizer = customizeAuthorizer,
                special = getSpecialAuth(authorizer),
            ) { privileged ->
                privileged.setDefaultInstaller(component, lock)
            }
        }
    }

    override suspend fun setAdbVerifyEnabled(authorizer: Authorizer, customizeAuthorizer: String, enabled: Boolean) {
        withContext(Dispatchers.IO) {
            useDirectPrivileged(
                isSystemApp = capabilityProvider.isSystemApp,
                authorizer = authorizer,
                customizeAuthorizer = customizeAuthorizer,
            ) { privileged ->
                try {
                    privileged.setAdbVerify(enabled)
                    Timber.i("Successfully requested to set ADB verify to $enabled.")
                } catch (e: Exception) {
                    Timber.e(e, "Failed to set ADB verify")
                    throw e
                }
            }
        }
    }

    override suspend fun ensureVivoIslandScene(registrationAuthorizer: Authorizer?): Boolean = withContext(Dispatchers.IO) {
        val system = capabilityProvider.isSystemApp
        val type = NotificationManager::class.java
        val notifications = context.getSystemService(type) ?: return@withContext false
        val status = reflect.getMethod("getSceneStatus", type, String::class.java, String::class.java) ?: return@withContext false

        // OriginOS lets the calling app check its own scene without starting a user service.
        fun isEnabled() = status.invoke(notifications, BuildConfig.APPLICATION_ID, vivoIslandScene) == true

        if (isEnabled()) return@withContext true
        if (registrationAuthorizer == null) return@withContext false
        val authorizer = if (system) Authorizer.None else registrationAuthorizer
        if (!system && !authorizer.supportsVivoIslandScene) return@withContext false

        requireGrantedWithoutPrompt(context, authorizer)
        var submitted = false
        useUserService(isSystemApp = system, authorizer = authorizer) { service ->
            submitted = service.privileged.registerVivoIslandScene()
        }
        submitted && isEnabled()
    }

    override suspend fun setPackageNetworkingEnabled(authorizer: Authorizer, uid: Int, enabled: Boolean) {
        if (authorizer != Authorizer.Shizuku) throw IllegalStateException("Unsupported authorizer: $authorizer")
        withContext(Dispatchers.IO) {
            useDirectPrivileged(
                isSystemApp = capabilityProvider.isSystemApp,
                authorizer = authorizer,
            ) { privileged ->
                try {
                    privileged.setPackageNetworkingEnabled(uid, enabled)
                    Timber.i("Network ${if (enabled) "RESTORED" else "BLOCKED"} for UID: $uid")
                } catch (e: Exception) {
                    Timber.e(e, "Failed to set package networking via dedicated IPC method")
                    throw e
                }
            }
        }
    }
}
