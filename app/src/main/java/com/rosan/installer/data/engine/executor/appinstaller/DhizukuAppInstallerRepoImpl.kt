// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageInstaller
import android.os.IBinder
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.privileged.provider.PostInstallTaskProvider
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.framework.privileged.core.execution.authorization.requireDhizukuPermissionGranted
import timber.log.Timber

class DhizukuAppInstallerRepoImpl(
    context: Context,
    reflect: ReflectionProvider,
    capabilityProvider: DeviceCapabilityProvider,
    postInstallTaskProvider: PostInstallTaskProvider,
    appSettingsRepo: AppSettingsRepository,
) : IBinderAppInstallerRepoImpl(context, reflect, capabilityProvider, postInstallTaskProvider, appSettingsRepo) {
    override suspend fun iBinderWrapper(iBinder: IBinder): IBinder = requireDhizukuPermissionGranted {
        Dhizuku.binderWrapper(iBinder)
    }

    override suspend fun prepareSessionCreation(
        config: ConfigModel,
        params: PackageInstaller.SessionParams,
        respectPlatformInstallPolicy: Boolean,
    ) = logOwnerType()

    /** A profile owner may lack the silent install privilege of a device owner. */
    private fun logOwnerType() {
        runCatching {
            val owner = Dhizuku.getOwnerPackageName()
            val manager = context.getSystemService(DevicePolicyManager::class.java)
            Timber.d(
                "Dhizuku owner: package=%s, deviceOwner=%s, profileOwner=%s, serverVersion=%d",
                owner,
                manager.isDeviceOwnerApp(owner),
                manager.isProfileOwnerApp(owner),
                Dhizuku.getVersionCodeOr(-1),
            )
        }.onFailure { Timber.w(it, "Failed to read the Dhizuku owner type") }
    }
}
