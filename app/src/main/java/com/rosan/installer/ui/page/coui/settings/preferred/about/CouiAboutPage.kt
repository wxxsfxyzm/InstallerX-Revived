// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.core.device.model.Level
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.R as AppR
import com.rosan.installer.ui.page.main.settings.preferred.about.AboutAction
import com.rosan.installer.ui.page.main.settings.preferred.about.AboutViewModel
import org.koin.androidx.compose.koinViewModel

/** COUI 版关于页，复用 [AboutViewModel]。 */
@Composable
fun CouiAboutPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val viewModel: AboutViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    val revLevel = when (AppConfig.LEVEL) {
        Level.STABLE -> stringResource(R.string.stable)
        Level.PREVIEW -> stringResource(R.string.preview)
        Level.UNSTABLE -> stringResource(R.string.unstable)
    }

    val dark = CouiTheme.isDark
    CouiPageScaffold(
        title = stringResource(R.string.about),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        CouiAboutHero(dark = dark, versionLine = "$revLevel ${AppConfig.VERSION_NAME}", hasUpdate = uiState.hasUpdate, remoteVersion = uiState.remoteVersion)

        Group(title = stringResource(R.string.about)) {
            CouiBaseItem(
                title = stringResource(R.string.get_source_code),
                summary = stringResource(R.string.get_source_code_detail),
                onClick = {
                    uriHandler.openUri("https://github.com/wxxsfxyzm/InstallerX-Revived")
                },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.open_source_license),
                summary = stringResource(R.string.open_source_license_settings_description),
                onClick = { navigator.push(Route.OpenSourceLicense) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.get_update),
                summary = stringResource(R.string.get_update_detail),
                onClick = {
                    uriHandler.openUri("https://github.com/wxxsfxyzm/InstallerX-Revived/releases")
                },
            )
            if (uiState.hasUpdate) {
                CouiRowDivider()
                CouiBaseItem(
                    title = stringResource(R.string.get_update_directly),
                    summary = stringResource(R.string.get_update_directly_desc),
                    onClick = { viewModel.dispatch(AboutAction.PerformUpdate) },
                )
            }
        }

        if (AppConfig.isLogEnabled) {
            Group(title = stringResource(R.string.debug)) {
                CouiSwitchItem(
                    title = stringResource(R.string.save_logs),
                    summary = stringResource(R.string.save_logs_desc),
                    checked = uiState.enableFileLogging,
                    onCheckedChange = {
                        viewModel.dispatch(AboutAction.SetEnableFileLogging(it))
                    },
                )
            }
        }
    }
}

/** 关于页凝光大图卡：渐变底 + 应用图标 + 名称与版本。 */
@Composable
private fun CouiAboutHero(dark: Boolean, versionLine: String, hasUpdate: Boolean, remoteVersion: String) {
    val remoteLine = stringResource(R.string.update_available, remoteVersion)
    val colors = CouiTheme.colorScheme
    val top = if (dark) androidx.compose.ui.graphics.Color(0xFF10344F) else com.itos.coui.theme.CouiColor.Day.BLUE
    val bottom = if (dark) androidx.compose.ui.graphics.Color(0xFF1B2B45) else com.itos.coui.theme.CouiColor.Day.CYAN_BLUE
    Column(
        Modifier
            .padding(horizontal = com.itos.coui.layout.CouiPageDefaults.horizontalMargin)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(18.dp)),
        ) {
            // adaptive icon 不能直接给 painterResource（只支持纯 Vector/位图），
            // 这里手动分层画 background + foreground 两个 vector。
            Image(
                painter = painterResource(AppR.drawable.ic_launcher_background),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
            )
            Image(
                painter = painterResource(AppR.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(Modifier.height(14.dp))
        androidx.compose.material3.Text(
            text = "InstallerX Revived",
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
            color = androidx.compose.ui.graphics.Color.White,
        )
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.Text(
            text = if (hasUpdate) {
                "↑ $remoteLine"
            } else versionLine,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
        )
    }
}
