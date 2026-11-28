// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.coui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.preferences.ThemeState
import com.rosan.installer.ui.coui.theme.CouiInstallerTheme
import com.rosan.installer.ui.coui.theme.couiPresetColors
import com.rosan.installer.ui.family.UiFamilyHost
import com.rosan.installer.ui.family.UiFamilyPageTheme
import com.rosan.installer.ui.family.coui.installer.CouiInstallerPage
import com.rosan.installer.ui.family.coui.settings.config.apply.CouiApplyPage
import com.rosan.installer.ui.family.coui.settings.config.edit.CouiEditPage
import com.rosan.installer.ui.family.coui.settings.home.installer.CouiDefaultInstallerPage
import com.rosan.installer.ui.family.coui.settings.home.priv.CouiPrivPage
import com.rosan.installer.ui.family.coui.settings.preferred.about.CouiAboutPage
import com.rosan.installer.ui.family.coui.settings.preferred.about.CouiOpenSourceLicensePage
import com.rosan.installer.ui.family.coui.settings.preferred.installer.CouiInstallerGlobalSettingsPage
import com.rosan.installer.ui.family.coui.settings.preferred.installer.authorizer.CouiAuthorizerCustPage
import com.rosan.installer.ui.family.coui.settings.preferred.installer.dialog.CouiDialogSettingsPage
import com.rosan.installer.ui.family.coui.settings.preferred.installer.notification.CouiNotificationSettingsPage
import com.rosan.installer.ui.family.coui.settings.preferred.lab.CouiLabPage
import com.rosan.installer.ui.family.coui.settings.preferred.network.CouiNetworkPage
import com.rosan.installer.ui.family.coui.settings.preferred.theme.CouiThemeSettingsPage
import com.rosan.installer.ui.family.coui.settings.preferred.uninstaller.CouiUninstallerGlobalSettingsPage
import com.rosan.installer.ui.feature.settings.SettingsSharedViewModel
import com.rosan.installer.ui.md3.theme.Material3InstallerTheme
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.theme.InstallerTheme

internal object CouiFamilyHost : UiFamilyHost {
    @Composable
    override fun rememberPageTheme(useAmoled: Boolean): UiFamilyPageTheme {
        val isDark = InstallerTheme.isDark
        val options = InstallerTheme.couiOptions
        val useAmoledSurface = useAmoled && isDark
        val backdropColor = if (options.useMonet) {
            InstallerTheme.colorScheme.background
        } else {
            couiPresetColors(isDark, useAmoledSurface).background
        }
        return remember(isDark, options, useAmoledSurface, backdropColor) {
            UiFamilyPageTheme(backdropColor) { content ->
                // COUI components read Material colors and typography when Monet is on.
                Material3InstallerTheme(colorScheme = InstallerTheme.colorScheme) {
                    CouiInstallerTheme(
                        isDark = isDark,
                        useMonet = options.useMonet,
                        useAmoledSurface = useAmoledSurface,
                        useContourGlow = options.useContourGlow,
                        content = content,
                    )
                }
            }
        }
    }

    @Composable
    override fun InstallerPage(session: InstallerSessionRepository) {
        CouiInstallerPage(session)
    }

    @Composable
    override fun RouteContent(route: Route, uiState: ThemeState, sharedViewModel: SettingsSharedViewModel) {
        val useBlur = uiState.useBlur
        when (route) {
            Route.Main -> CouiMainPageWrapper(uiState, sharedViewModel)
            is Route.EditConfig -> CouiEditPage(id = route.id.takeIf { it != -1L }, useBlur = useBlur)
            is Route.ApplyConfig -> CouiApplyPage(route.id, useBlur)
            Route.About -> CouiAboutPage(useBlur)
            Route.OpenSourceLicense -> CouiOpenSourceLicensePage(useBlur)
            Route.Theme -> CouiThemeSettingsPage()
            Route.Network -> CouiNetworkPage(useBlur)
            Route.InstallerGlobal -> CouiInstallerGlobalSettingsPage(useBlur)
            Route.AuthorizerCust -> CouiAuthorizerCustPage(useBlur)
            Route.DialogSettings -> CouiDialogSettingsPage(useBlur)
            Route.NotificationSettings -> CouiNotificationSettingsPage(useBlur)
            Route.UninstallerGlobal -> CouiUninstallerGlobalSettingsPage(useBlur)
            Route.Lab -> CouiLabPage(useBlur)
            Route.DefaultInstaller -> CouiDefaultInstallerPage(useBlur)
            Route.Priv -> CouiPrivPage(useBlur)
        }
    }

    @Composable
    override fun RouteContainer(content: @Composable () -> Unit) {
        ProvideCouiMenuBackdrop(isolateContent = false) { windowSource ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(windowSource)
                    .background(CouiTheme.colorScheme.background),
            ) {
                content()
            }
        }
    }
}
