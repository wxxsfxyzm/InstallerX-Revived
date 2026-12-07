// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.config.apply

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiTopActionButton
import com.rosan.installer.ui.page.coui.widgets.CouiEditableItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRoundIconButton
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.config.apply.ApplyViewAction
import com.rosan.installer.ui.page.main.settings.config.apply.ApplyViewModel
import com.rosan.installer.ui.page.main.settings.config.apply.ApplyViewState
import com.rosan.installer.ui.page.main.settings.config.apply.ViewContent
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * COUI 版「配置作用域（按包名应用）」页，状态与动作全部复用 [ApplyViewModel]。
 *
 * 折衷说明：
 * - 搜索框沿用 Material3 [OutlinedTextField]（COUI 组件库没有独立文本输入行）；
 * - 应用列表放在同一个 Group 内连续排布，未做 LazyColumn 惰性化，因为 COUI 行组件只在
 *   单个 Group 的 ColumnScope 内共享卡片圆角；
 * - 不加载应用图标（COUI 无图片行组件），只显示名称与包名。
 */
@Composable
fun CouiApplyPage(id: Long, useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: ApplyViewModel = koinViewModel { parametersOf(id) }
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val dispatch = viewModel::dispatch
    val scroll = rememberScrollState()

    val appliedPackageSet by remember(uiState.appEntities.data) {
        derivedStateOf {
            uiState.appEntities.data.map { it.packageName }.toHashSet()
        }
    }
    val isLoading = uiState.apps.progress is ViewContent.Progress.Loading
    val apps = uiState.checkedApps

    CouiPageScaffold(
        title = stringResource(R.string.config_scope),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
        actions = {
            CouiTopActionButton(
                vector = AppIcons.Retry,
                contentDescription = stringResource(R.string.retry),
                onClick = { dispatch(ApplyViewAction.LoadApps) },
            )
        },
    ) {
        CouiEditableItem(
            title = stringResource(R.string.search),
            value = uiState.search,
            onValueChange = { dispatch(ApplyViewAction.Search(it)) },
        )

        Group(title = stringResource(R.string.config_scope)) {
            ApplyViewState.OrderType.entries.forEach { type ->
                CouiRadioTrailingItem(
                    title = stringResource(orderTypeLabelRes(type)),
                    icon = AppIcons.ArrowUp,
                    selected = uiState.orderType == type,
                    onClick = { dispatch(ApplyViewAction.Order(type)) },
                )
                CouiRowDivider()
            }
            CouiSwitchItem(
                title = stringResource(R.string.sort_by_reverse_order),
                icon = AppIcons.ArrowDropDown,
                checked = uiState.orderInReverse,
                onCheckedChange = { dispatch(ApplyViewAction.OrderInReverse(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.sort_by_selected_first),
                icon = AppIcons.Active,
                checked = uiState.selectedFirst,
                onCheckedChange = { dispatch(ApplyViewAction.SelectedFirst(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.sort_by_show_system_app),
                icon = AppIcons.Android,
                checked = uiState.showSystemApp,
                onCheckedChange = { dispatch(ApplyViewAction.ShowSystemApp(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.sort_by_show_package_name),
                icon = AppIcons.SingleLineSettingIcon,
                checked = uiState.showPackageName,
                onCheckedChange = { dispatch(ApplyViewAction.ShowPackageName(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.sort_by_show_unknown_scope),
                icon = AppIcons.Rule,
                checked = uiState.showUnknownScope,
                onCheckedChange = { dispatch(ApplyViewAction.ShowUnknownScope(it)) },
            )
        }

        if (isLoading) {
            CouiTipCard(title = stringResource(R.string.loading))
        }

        // --- 未知作用域（配置对任意包名生效） ---
        if (uiState.showUnknownScope) {
            Group(title = stringResource(R.string.config_scope_unknown_group)) {
                CouiSwitchItem(
                    title = stringResource(R.string.config_scope_unknown),
                    icon = AppIcons.Rule,
                    checked = appliedPackageSet.contains(null),
                    onCheckedChange = { dispatch(ApplyViewAction.ApplyPackageName(null, it)) },
                )
            }
        }

        // --- 应用列表 ---
        if (apps.isNotEmpty()) {
            Group(title = stringResource(R.string.config_scope_apps)) {
                apps.forEachIndexed { index, app ->
                    if (index > 0) CouiRowDivider()
                    CouiSwitchItem(
                        title = app.label ?: app.packageName,
                        summary = if (uiState.showPackageName) app.packageName else null,
                        checked = appliedPackageSet.contains(app.packageName),
                        onCheckedChange = { checked ->
                            dispatch(ApplyViewAction.ApplyPackageName(app.packageName, checked))
                        },
                    )
                }
            }
        }
    }
}

private fun orderTypeLabelRes(type: ApplyViewState.OrderType): Int = when (type) {
    ApplyViewState.OrderType.Label -> R.string.sort_by_label
    ApplyViewState.OrderType.PackageName -> R.string.sort_by_package_name
    ApplyViewState.OrderType.FirstInstallTime -> R.string.sort_by_install_time
}