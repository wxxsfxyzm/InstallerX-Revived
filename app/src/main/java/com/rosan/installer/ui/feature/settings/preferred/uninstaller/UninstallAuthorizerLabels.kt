// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.uninstaller

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import org.koin.compose.koinInject

@Composable
internal fun uninstallAuthorizerLabels(): List<String> {
    val isSystemApp = koinInject<DeviceCapabilityProvider>().isSystemApp
    return Authorizer.entries.map { authorizer ->
        when {
            authorizer == Authorizer.Global -> stringResource(R.string.uninstall_authorizer_default)
            authorizer == Authorizer.None && isSystemApp -> stringResource(R.string.working_status_system_installer)
            else -> stringResource(authorizer.displayNameRes)
        }
    }
}
