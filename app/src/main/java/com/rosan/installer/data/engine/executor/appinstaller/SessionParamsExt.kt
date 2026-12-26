// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import com.rosan.installer.domain.engine.model.install.InstallEntity
import com.rosan.installer.domain.engine.model.install.InstallMetadata
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.config.InstallReason
import com.rosan.installer.domain.settings.model.config.PackageSource
import timber.log.Timber

internal fun PackageInstaller.SessionParams.applySessionContext(
    config: ConfigModel,
    metadata: InstallMetadata,
    entities: List<InstallEntity>,
    installerPackageName: String?,
) {
    applyMetadata(
        metadata = metadata,
        entities = entities,
        installerPackageName = installerPackageName,
    )
    applyInstallReasonAndPackageSource(config)
}

private fun PackageInstaller.SessionParams.applyMetadata(
    metadata: InstallMetadata,
    entities: List<InstallEntity>,
    installerPackageName: String?,
) {
    installerPackageName
        ?.takeIf { it.isNotBlank() }
        ?.let { installer ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setInstallerPackageName(installer)
            }
        }

    metadata.sourceUris.firstNotNullOfOrNull { it.toUriOrNull() }
        ?.let(::setOriginatingUri)

    metadata.referrerUri?.toUriOrNull()
        ?.let(::setReferrerUri)

    entities.totalInstallSize()
        ?.let(::setSize)

    entities.firstNotNullOfOrNull { it.installLocation }
        ?.let(::setInstallLocation)
}

private fun PackageInstaller.SessionParams.applyInstallReasonAndPackageSource(config: ConfigModel) {
    val installReason = when {
        config.enableCustomizeInstallReason -> config.installReason

        else -> if (config.authorizer == Authorizer.Dhizuku) {
            InstallReason.fromInt(PackageManager.INSTALL_REASON_POLICY)
        } else {
            InstallReason.fromInt(PackageManager.INSTALL_REASON_UNKNOWN)
        }
    }
    Timber.d("Setting installReason to ${installReason.name} (${installReason.value})")
    setInstallReason(installReason.value)

    // Only available on Android 13+.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val packageSource = if (config.enableCustomizePackageSource) config.packageSource else PackageSource.UNSPECIFIED
        Timber.d("Setting packageSource to ${packageSource.name} (${packageSource.value})")
        setPackageSource(packageSource.value)
    }
}

private fun String.toUriOrNull(): Uri? = runCatching { toUri() }
    .getOrElse { error ->
        Timber.w(error, "Failed to parse install metadata URI: $this")
        null
    }
    ?.takeIf { !it.scheme.isNullOrBlank() }

private fun List<InstallEntity>.totalInstallSize(): Long? {
    if (isEmpty()) return null
    val sizes = map { it.data.getSize() }
    if (sizes.any { it <= 0L }) return null
    return sizes.sum()
}
