// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.theme

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.radiobutton.RadioButton
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.preferences.PredictiveBackAnimation
import com.rosan.installer.domain.settings.model.preferences.PredictiveBackExitDirection
import com.rosan.installer.domain.settings.model.preferences.theme.ThemeMode
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiContentDialog
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiMenuRow
import com.itos.coui.menu.CouiMenuItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.theme.ThemeSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.theme.ThemeSettingsViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * COUI（ColorOS 17 凝光）主题设置页。
 *
 * 数据与动作完全复用 M3 版 [ThemeSettingsViewModel] / [ThemeSettingsAction]，
 * 只把渲染层换成 COUI 的 Group + Item 体系。预测性返回组按需求仅展示当前值。
 */
@Composable
fun CouiThemeSettingsPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: ThemeSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()


    CouiPageScaffold(
        title = stringResource(R.string.theme_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        // --- Group 1: UI 风格（demo 形态：锚定下拉菜单，不是三个单选项） ---
        Group(title = stringResource(R.string.theme_settings_ui_style)) {
            val currentStyle = when {
                uiState.showCouiUI -> UiStyleTarget.Coui
                uiState.showMiuixUI -> UiStyleTarget.Miuix
                else -> UiStyleTarget.Google
            }
            CouiMenuRow(
                title = stringResource(R.string.theme_settings_ui_style),
                icon = AppIcons.Theme,
                currentText = couiUiStyleLabel(currentStyle),
                items = UiStyleTarget.entries
                    .filter {
                        it != UiStyleTarget.Coui ||
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                    }
                    .map { style ->
                    CouiMenuItem(
                        value = style,
                        text = couiUiStyleLabel(style),
                        icon = when (style) {
                            UiStyleTarget.Google -> AppIcons.Android
                            UiStyleTarget.Miuix -> AppIcons.SettingsSuggest
                            UiStyleTarget.Coui -> AppIcons.Palette
                        },
                        selected = style == currentStyle,
                    )
                },
                onItemClick = { style ->
                    when (style) {
                        UiStyleTarget.Google -> {
                            if (uiState.showMiuixUI) {
                                viewModel.dispatch(ThemeSettingsAction.ChangeUseMiuix(false))
                            }
                            if (uiState.showCouiUI) {
                                viewModel.dispatch(ThemeSettingsAction.ChangeUseCoui(false))
                            }
                        }

                        UiStyleTarget.Miuix -> {
                            if (uiState.showCouiUI) {
                                viewModel.dispatch(ThemeSettingsAction.ChangeUseCoui(false))
                            }
                            if (!uiState.showMiuixUI) {
                                viewModel.dispatch(ThemeSettingsAction.ChangeUseMiuix(true))
                            }
                        }

                        UiStyleTarget.Coui -> {
                            if (uiState.showMiuixUI) {
                                viewModel.dispatch(ThemeSettingsAction.ChangeUseMiuix(false))
                            }
                            viewModel.dispatch(ThemeSettingsAction.ChangeUseCoui(true))
                        }
                    }
                },
            )
        }

        // --- Group 2: 外观（原 M3 页把这个组命名为 Google Material 3，COUI 下改为中性标题） ---
        Group(title = stringResource(R.string.theme_settings_appearance)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                CouiSwitchItem(
                    title = stringResource(R.string.theme_settings_use_blur),
                    summary = stringResource(R.string.theme_settings_use_blur_desc),
                    icon = AppIcons.Blur,
                    checked = uiState.useBlur,
                    onCheckedChange = {
                        viewModel.dispatch(ThemeSettingsAction.SetUseBlur(it))
                    },
                )
                CouiRowDivider()
            }
            CouiMenuRow(
                title = stringResource(R.string.theme_settings_theme_mode),
                summary = stringResource(R.string.theme_settings_theme_mode_desc),
                icon = AppIcons.Theme,
                currentText = couiThemeModeLabel(uiState.themeMode),
                items = ThemeMode.entries.map { mode ->
                    CouiMenuItem(
                        value = mode,
                        text = couiThemeModeLabel(mode),
                        icon = when (mode) {
                            ThemeMode.LIGHT -> AppIcons.Blur
                            ThemeMode.DARK -> AppIcons.Theme
                            ThemeMode.SYSTEM -> AppIcons.AutoFixHigh
                        },
                        selected = uiState.themeMode == mode,
                    )
                },
                onItemClick = { mode -> viewModel.dispatch(ThemeSettingsAction.SetThemeMode(mode)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.theme_settings_use_amoled),
                summary = stringResource(R.string.theme_settings_use_amoled_desc),
                icon = AppIcons.Theme,
                checked = uiState.useAmoled,
                onCheckedChange = {
                    viewModel.dispatch(ThemeSettingsAction.SetUseAmoled(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.theme_settings_dynamic_color),
                summary = stringResource(R.string.theme_settings_dynamic_color_desc),
                icon = AppIcons.Palette,
                checked = uiState.useDynamicColor,
                onCheckedChange = {
                    viewModel.dispatch(ThemeSettingsAction.SetUseDynamicColor(it))
                },
            )
        }

        // --- Group 3: 预测性返回 ---
        Group(title = stringResource(R.string.theme_settings_predictive_back)) {
            CouiMenuRow(
                title = stringResource(R.string.theme_settings_predictive_back_animation),
                icon = AppIcons.PredictiveBack,
                currentText = couiPredictiveBackAnimationLabel(uiState.predictiveBackAnimation),
                items = PredictiveBackAnimation.entries.map { animation ->
                    CouiMenuItem(
                        value = animation,
                        text = couiPredictiveBackAnimationLabel(animation),
                        selected = uiState.predictiveBackAnimation == animation,
                    )
                },
                onItemClick = { animation ->
                    viewModel.dispatch(ThemeSettingsAction.SetPredictiveBackAnimation(animation))
                },
            )
            if (uiState.predictiveBackAnimation == PredictiveBackAnimation.Scale) {
                CouiRowDivider()
                CouiMenuRow(
                    title = stringResource(R.string.theme_settings_predictive_back_exit_direction),
                    icon = AppIcons.PredictiveBackDirection,
                    currentText = couiPredictiveBackDirectionLabel(uiState.predictiveBackExitDirection),
                    items = PredictiveBackExitDirection.entries.map { direction ->
                        CouiMenuItem(
                            value = direction,
                            text = couiPredictiveBackDirectionLabel(direction),
                            selected = uiState.predictiveBackExitDirection == direction,
                        )
                    },
                    onItemClick = { direction ->
                        viewModel.dispatch(ThemeSettingsAction.SetPredictiveBackExitDirection(direction))
                    },
                )
            }
        }
    }
}

@Composable
private fun couiThemeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> stringResource(R.string.theme_settings_theme_mode_light)
    ThemeMode.DARK -> stringResource(R.string.theme_settings_theme_mode_dark)
    ThemeMode.SYSTEM -> stringResource(R.string.theme_settings_theme_mode_system)
}

@Composable
private fun couiPredictiveBackAnimationLabel(animation: PredictiveBackAnimation): String = when (animation) {
    PredictiveBackAnimation.None -> stringResource(R.string.theme_settings_predictive_back_animation_none)
    PredictiveBackAnimation.AOSP -> stringResource(R.string.theme_settings_predictive_back_animation_aosp)
    PredictiveBackAnimation.MIUIX -> stringResource(R.string.theme_settings_predictive_back_animation_miuix)
    PredictiveBackAnimation.Scale -> stringResource(R.string.theme_settings_predictive_back_animation_scale)
    PredictiveBackAnimation.Classic -> stringResource(R.string.theme_settings_predictive_back_animation_ksu_classic)
}

@Composable
private fun couiPredictiveBackDirectionLabel(direction: PredictiveBackExitDirection): String = when (direction) {
    PredictiveBackExitDirection.ALWAYS_RIGHT -> stringResource(R.string.theme_settings_predictive_back_exit_direction_always_right)
    PredictiveBackExitDirection.FOLLOW_GESTURE -> stringResource(R.string.theme_settings_predictive_back_exit_direction_follow_gesture)
    PredictiveBackExitDirection.ALWAYS_LEFT -> stringResource(R.string.theme_settings_predictive_back_exit_direction_always_left)
}

/** COUI 主题页里「UI 风格」下拉菜单的三个目标。 */
enum class UiStyleTarget { Google, Miuix, Coui }

@Composable
private fun couiUiStyleLabel(style: UiStyleTarget): String = when (style) {
    UiStyleTarget.Google -> stringResource(R.string.theme_settings_google_ui)
    UiStyleTarget.Miuix -> stringResource(R.string.theme_settings_miuix_ui)
    UiStyleTarget.Coui -> stringResource(R.string.theme_settings_coui_ui)
}
