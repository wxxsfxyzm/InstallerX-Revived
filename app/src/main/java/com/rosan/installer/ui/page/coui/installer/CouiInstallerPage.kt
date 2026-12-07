@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.installer

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.rosan.installer.ui.page.coui.widgets.CouiAccentButton
import com.rosan.installer.ui.page.coui.widgets.couiPressGlow
import com.itos.coui.effect.couiButtonFeedback
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.CouiDialogPlacement
import com.itos.coui.dialog.Dialog
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.ui.util.formatSize
import com.rosan.installer.ui.page.main.installer.InstallerViewSettings
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.config.isPrivileged
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.privileged.usecase.OpenAppUseCase
import kotlinx.coroutines.launch
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.ui.page.main.installer.InstallerStage
import com.rosan.installer.ui.page.main.installer.InstallerViewAction
import com.rosan.installer.ui.page.main.installer.InstallerViewModel
import com.rosan.installer.ui.page.main.widget.util.InstallerEventCollector
import com.rosan.installer.ui.page.miuix.installer.components.AppInfoState
import com.rosan.installer.ui.page.miuix.installer.components.rememberAppInfoState
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * COUI (ColorOS 17 "凝光") 安装/卸载界面。
 *
 * 安装界面在 ColorOS 风格下以底部弹窗（CouiDialogPlacement.Bottom）呈现，
 * 与 COUI Demo 的弹窗规范一致：圆角面板 + 列表分组 + 主/次操作按钮。
 */
@SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
fun CouiInstallerPage(
    session: InstallerSessionRepository,
    viewModel: InstallerViewModel = koinViewModel { parametersOf(session) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(session.id) {
        viewModel.dispatch(InstallerViewAction.CollectSession(session))
    }

    InstallerEventCollector(viewModel)

    val stage = uiState.stage
    // Ready 表示还没有任何安装内容：不渲染面板（visible 由 LaunchedEffect 驱动为 false）。

    val dark = CouiTheme.isDark
    val colors = CouiTheme.colorScheme
    val accent = colors.accent

    val appInfo: AppInfoState = rememberAppInfoState(
        analysisResults = uiState.analysisResults,
        currentPackageName = uiState.currentPackageName,
        displayIcons = uiState.displayIcons,
    )

    val spec = buildCouiDialogSpec(
        stage = stage,
        viewModel = viewModel,
        appInfo = appInfo,
        isDismissible = uiState.isDismissible,
    )

    // 临时设置折叠状态：初值由「默认展开临时设置」决定
    val blurAvailable = com.rosan.installer.ui.page.coui.widgets.couiWindowBlurAvailable()

    var showTemporarySettings by remember(uiState.viewSettings.expandTemporarySettingsByDefault) {
        mutableStateOf(uiState.viewSettings.expandTemporarySettingsByDefault)
    }

    val onDismiss: () -> Unit = {
        if (uiState.isDismissible) {
            val currentStage = viewModel.uiState.value.stage
            if (currentStage is InstallerStage.InstallConfirm) {
                viewModel.dispatch(InstallerViewAction.ApproveSession(currentStage.sessionId, false))
            } else if (uiState.viewSettings.disableNotificationOnDismiss) {
                viewModel.dispatch(InstallerViewAction.Close)
            } else {
                viewModel.dispatch(InstallerViewAction.Background)
            }
        }
    }
    // COUI 的按压光效只在材质路径出现（pressFeedback = !material），
    // 所以有窗口背景源且 API33+ 时启用材质，不要再强制 material = null。
    // vivo 的 isCrossWindowBlurEnabled 为 false，系统跨窗口模糊拿不到底（实测背后纯黑），
    // 安装页根层又是完全透明的 → 官方材质的采样源为空，只能画成纯色块。
    // 这里在页面根层自建一份真实背景（应用图标放大模糊 + 凝光渐变），
    // 用 Modifier.couiBackdrop 录成采样源，弹窗/面板材质就能透出真实模糊内容。
    val pageBackdrop = com.itos.coui.backdrop.rememberCouiBackdrop(
        parent = null,
        diagnosticName = "installer-page-bg",
    )
    val useMaterial = com.itos.coui.dialog.CouiDialogDefaults.isMaterialSupported() &&
        android.os.Build.VERSION.SDK_INT >= 33
    val dialogMaterial = if (useMaterial) {
        // 官方主题色 mix/blend 偏暗（深色 0x8C777777 + 0xB2292929），
        // 会把面板压得比背景还黑，看不出"透"。这里用同引擎但更亮的玻璃配比：
        // 白色低 alpha 提亮 + 黑色低 alpha 压边，Kawase 等级降到 120 保留结构感。
        com.itos.coui.dialog.CouiDialogMaterial(
            mix = if (dark) Color(0x38FFFFFF) else Color(0x59FFFFFF),
            blend = if (dark) Color(0x29000000) else Color(0x1F000000),
            blurRadius = 120,
            blendMode = if (dark) com.itos.coui.effect.CouiMaterialBlendMode.Overlay
            else com.itos.coui.effect.CouiMaterialBlendMode.ColorDodge,
        )
    } else {
        null
    }
    val surfaceColors = com.itos.coui.dialog.CouiDialogDefaults.themeColors(dark).copy(
        surface = colors.surface.copy(alpha = 0.58f), // 面板透明度 0.58：更接近凝光玻璃
        // 材质路径同样必须低遮罩：主题默认深色 0.6 会把窗口背景整片压死，毛玻璃透不出东西
        dimAmount = if (blurAvailable) 0.06f else 0.5f,
    )

    // 顶部左侧按钮 + 正文底部主题色主按钮的映射
    val leadingPair = when {
        spec.actionRows.isNotEmpty() -> spec.actionRows.last().firstOrNull()
        spec.secondary.isNotEmpty() -> spec.secondary.first()
        else -> null
    }
    val primaryPair = when {
        spec.actionRows.isNotEmpty() -> spec.actionRows.first().firstOrNull()
        else -> spec.primary
    }
    // 多出来的次操作（后台运行 / 允许未知来源）以 COUI 列表行呈现
    val extraPairs = if (spec.actionRows.isNotEmpty()) emptyList() else spec.secondary.drop(1)

    @Composable
    fun InstallBody(withTempSettings: Boolean) {
        spec.message?.takeIf { it.isNotBlank() }?.let { message ->
            Text(
                text = message,
                kind = CouiTextKind.ItemSummary,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        if (spec.showAppInfo && appInfo.label.isNotBlank()) {
            CouiAppInfoGroup(
                appInfo = appInfo,
                currentPackage = uiState.analysisResults.find { it.packageName == uiState.currentPackageName }
                    ?: uiState.analysisResults.firstOrNull(),
                settings = uiState.viewSettings,
                config = uiState.config,
                dark = dark,
            )
        }
        // 混合容器（apk+module 等）会进入 InstallChoice：这里给出实体勾选列表，
        // 否则用户没有任何可选入口，点「下一步」只会原地打转。
        if (stage is InstallerStage.InstallChoice) {
            Spacer(Modifier.height(4.dp))
            Group(title = stringResource(R.string.installer_select_install)) {
                val flat = uiState.analysisResults.flatMap { result ->
                    result.appEntities.map { result.packageName to it }
                }
                flat.forEachIndexed { index, (pkg, entity) ->
                    CouiSwitchItem(
                        title = entity.app.name.ifBlank { entity.app.packageName },
                        summary = entity.app.packageName,
                        checked = entity.selected,
                        onCheckedChange = {
                            viewModel.toggleSelection(pkg, entity, isMultiSelect = true)
                        },
                    )
                    if (index != flat.lastIndex) CouiRowDivider()
                }
            }
        }
        if (withTempSettings && stage is InstallerStage.InstallPrepare) {
            Spacer(Modifier.height(4.dp))
            CouiTemporarySettings(
                expanded = showTemporarySettings,
                onToggle = { showTemporarySettings = !showTemporarySettings },
                config = uiState.config,
                onConfigChange = { block -> viewModel.updateConfig(block) },
            )
        }
        if (spec.progress != null) {
            CouiProgressBar(progress = spec.progress, dark = dark)
        }
        if (spec.output.isNotEmpty()) {
            CouiOutputGroup(lines = spec.output, dark = dark)
        }
        if (extraPairs.isNotEmpty()) {
            Group {
                extraPairs.forEachIndexed { index, (label, action) ->
                    CouiBaseItem(title = label, onClick = action)
                    if (index != extraPairs.lastIndex) CouiRowDivider()
                }
            }
        }
    }
    // 对话框形态：主操作走 Primary + accent 配色（主题色按钮）
    val primaryAction = spec.primary?.let { (text, action) ->
        CouiDialogAction(
            text = text,
            onClick = action,
            style = CouiDialogActionStyle.Primary,
            colors = CouiDialogDefaults.primaryActionColors(accent),
        )
    }
    // actionRows（安装成功页等）也要映射成 Dialog 按钮：首行=主按钮，末行（多于一行时）=次按钮，
    // 否则「打开」在非半屏面板形态下根本不渲染。
    val actionPrimary = spec.actionRows.firstOrNull()?.firstOrNull()?.let { (text, action) ->
        CouiDialogAction(
            text = text,
            onClick = action,
            style = CouiDialogActionStyle.Primary,
            colors = CouiDialogDefaults.primaryActionColors(accent),
        )
    }
    val actionSecondary = if (spec.actionRows.size > 1) {
        spec.actionRows.last().firstOrNull()?.let { (text, action) ->
            CouiDialogAction(text = text, onClick = action)
        }
    } else {
        null
    }
    // actionRows → sheet/Dialog 通用映射：首行=主操作，末行（多行时）=次操作
    val actionPrimaryPair = spec.actionRows.firstOrNull()?.firstOrNull()
    val actionSecondaryPair = if (spec.actionRows.size > 1) spec.actionRows.last().firstOrNull() else null
    val sheetSecondaryRows = when {
        spec.primary != null -> spec.secondary.drop(1)
        spec.actionRows.size > 1 -> listOfNotNull(actionSecondaryPair)
        else -> null
    }
    val dialogConfirm = primaryAction ?: actionPrimary ?: (leadingPair ?: (stringResource(R.string.close) to {
        viewModel.dispatch(InstallerViewAction.Close)
    })).let { (label, action) -> CouiDialogAction(text = label, onClick = action) }
    val sheetFinished = stage is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallSuccess ||
        stage is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallCompleted ||
        stage is com.rosan.installer.ui.page.main.installer.InstallerStage.UninstallSuccess
    val finishLabel = stringResource(R.string.finish)
    val dismissAction = when {
        actionSecondary != null -> actionSecondary
        primaryAction != null -> spec.secondary.getOrNull(0)?.let { (text, action) -> CouiDialogAction(text = text, onClick = action) }
        // 成功/终态弹窗：只有主按钮不是「完成」时才补一颗，避免无启动入口的软件出现两颗「完成」
        sheetFinished && dialogConfirm.text != finishLabel -> CouiDialogAction(
            text = finishLabel,
            onClick = { viewModel.dispatch(InstallerViewAction.Close) },
        )
        else -> null
    }
    val neutralAction = spec.secondary.getOrNull(1)?.let { (text, action) ->
        CouiDialogAction(text = text, onClick = action)
    }
    Box(Modifier.fillMaxSize()) {
    // 弹窗背后的真实内容层：应用图标放大模糊 + 凝光渐变。
    // 它是弹窗材质的采样源，同时充当安装页的窗口背景。
    // 订阅 generation：每次重抓背景后强制重组，避免沿用旧帧
    val backdropGeneration = RealScreenBackdrop.generation
    val realBackdrop = remember(backdropGeneration) { RealScreenBackdrop.bitmap }
    InstallerBackdropSurface(
        icon = appInfo.icon,
        real = realBackdrop,
        dark = dark,
        accent = accent,
        modifier = if (useMaterial) {
            Modifier
                .fillMaxSize()
                .couiBackdrop(pageBackdrop)
        } else {
            Modifier.fillMaxSize()
        },
    )
    if (uiState.viewSettings.useSheetPanel) {
        // 标准 COUI Kit 半屏面板：工具栏（leadingButton + titleContent + trailingButton）由库渲染
        val sheetVisible = remember { androidx.compose.runtime.mutableStateOf(true) }
        androidx.compose.runtime.LaunchedEffect(stage) {
            if (stage is com.rosan.installer.ui.page.main.installer.InstallerStage.Ready) sheetVisible.value = true
        }
        val sheetFinished = stage is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallSuccess ||
            stage is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallCompleted ||
            stage is com.rosan.installer.ui.page.main.installer.InstallerStage.UninstallSuccess
        val sheetTopLabel = if (sheetFinished) stringResource(R.string.finish) else stringResource(R.string.cancel)
        val sheetTopAction: () -> Unit = if (sheetFinished) {
            { viewModel.dispatch(InstallerViewAction.Close) }
        } else {
            onDismiss
        }
        // 主操作：确认页=安装；成功页=打开（actionRows 首行）；再回落 spec.secondary 首项
        val sheetPrimary = actionPrimaryPair
            ?: spec.primary
            ?: spec.actionRows.firstOrNull()?.firstOrNull()
            ?: spec.secondary.firstOrNull()?.takeIf { !sheetFinished }
        com.itos.coui.sheet.BottomSheet(
            visible = sheetVisible,
            onDismissRequest = onDismiss,
            dark = dark,
            sheetHeight = androidx.compose.ui.unit.Dp(
                when (stage) {
                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallPrepare,
                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallConfirm,
                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallChoice,
                    -> 540f

                    is com.rosan.installer.ui.page.main.installer.InstallerStage.Installing -> 460f

                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallSuccess,
                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallCompleted,
                    -> 560f

                    is com.rosan.installer.ui.page.main.installer.InstallerStage.InstallFailed ->
                        460f

                    else -> 400f
                },
            ),
            draggable = true,
            dismissOnClickOutside = uiState.isDismissible,
            colors = surfaceColors,
            backdrop = if (useMaterial) pageBackdrop else null,
            material = if (useMaterial) com.itos.coui.sheet.CouiSheetDefaults.material(dark) else null,
            showDragHandle = true,
            scrollableContent = false,
            leadingButton = com.itos.coui.sheet.CouiSheetButton(
                onClick = sheetTopAction,
                label = sheetTopLabel,
            ),
            titleContent = if (spec.title.isNotBlank()) {
                { Text(text = spec.title, kind = CouiTextKind.SheetTitle, color = colors.onSurface) }
            } else {
                null
            },
            trailingButton = sheetPrimary?.let { (text, action) ->
                com.itos.coui.sheet.CouiSheetButton(onClick = action, label = text)
            },
            content = {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        InstallBody(withTempSettings = true)
                    }
                    Spacer(Modifier.height(4.dp))
                    sheetSecondaryRows?.let { rows ->
                        if (rows.isNotEmpty()) {
                            Group {
                                rows.forEachIndexed { index, (label, action) ->
                                    CouiBaseItem(title = label, onClick = action)
                                    if (index != rows.lastIndex) CouiRowDivider()
                                }
                            }
                        }
                    }
                }
            },
        )
    } else {
    com.itos.coui.dialog.Dialog(
        onDismissRequest = onDismiss,
        confirmAction = dialogConfirm,
        dark = dark,
        title = spec.title,
        message = spec.message,
        dismissAction = dismissAction,
        neutralAction = neutralAction,
        placement = CouiDialogPlacement.Bottom,
        // 页面根层已有真实背景采样源：启用官方材质（Kawase 模糊 + 轮廓光）
        material = dialogMaterial,
        backdrop = if (useMaterial) pageBackdrop else null,
        colors = surfaceColors,
        content = {
            InstallBody(withTempSettings = true)
        },
    )
    }
    }
}
/** 一次弹窗渲染所需的全部静态内容。 */
private data class CouiDialogSpec(
    val title: String,
    val message: String? = null,
    val progress: Float? = null,
    val showAppInfo: Boolean = false,
    val output: List<String> = emptyList(),
    val primary: Pair<String, () -> Unit>? = null,
    val secondary: List<Pair<String, () -> Unit>> = emptyList(),
    /** alpha16 actionRows 自定义按钮排布；非空时优先于 primary/secondary。 */
    val actionRows: List<List<Pair<String, () -> Unit>>> = emptyList(),
)

@Composable
private fun buildCouiDialogSpec(
    stage: InstallerStage,
    viewModel: InstallerViewModel,
    appInfo: AppInfoState,
    isDismissible: Boolean,
): CouiDialogSpec {
    val close: () -> Unit = { viewModel.dispatch(InstallerViewAction.Close) }
    val cancel: () -> Unit = { viewModel.dispatch(InstallerViewAction.Cancel) }
    val background: () -> Unit = { viewModel.dispatch(InstallerViewAction.Background) }

    return when (stage) {
        is InstallerStage.Ready -> CouiDialogSpec(title = "")

        is InstallerStage.Resolving -> CouiDialogSpec(
            title = stringResource(R.string.installer_resolving),
            message = stringResource(R.string.installer_resolving_desc),
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.ResolveFailed -> CouiDialogSpec(
            title = stringResource(R.string.installer_resolve_failed),
            secondary = listOf(stringResource(R.string.close) to close),
        )

        is InstallerStage.Preparing -> CouiDialogSpec(
            title = stringResource(R.string.installer_preparing),
            message = stringResource(R.string.installer_preparing_desc),
            progress = stage.progress,
            secondary = listOf(
                stringResource(R.string.cancel) to cancel,
                stringResource(R.string.installer_move_to_background) to background,
            ),
        )

        is InstallerStage.Analysing -> CouiDialogSpec(
            title = stringResource(R.string.installer_analysing),
        )

        is InstallerStage.AnalyseFailed -> CouiDialogSpec(
            title = stringResource(R.string.installer_analyse_failed),
            secondary = listOf(stringResource(R.string.close) to close),
        )

        is InstallerStage.InstallChoice -> CouiDialogSpec(
            title = stringResource(R.string.config_label_install_options),
            // 勾选列表里已经列出实体，重复的 message / 应用卡会显得啰嗦
            message = null,
            showAppInfo = false,
            primary = stringResource(R.string.next) to { viewModel.dispatch(InstallerViewAction.InstallPrepare) },
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.InstallPrepare -> CouiDialogSpec(
            title = stringResource(
                if (viewModel.isInstallingModule) R.string.installer_install_module else R.string.installer_install_app,
            ),
            showAppInfo = true,
            primary = stringResource(R.string.install) to {
                viewModel.dispatch(InstallerViewAction.Install(true))
                // 不再自动转入后台：否则安装完成后 Activity 被 finish，
                // 「打开 / 完成」的成功页根本不会出现（用户看不到打开选项）。
            },
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.InstallExtendedMenu, is InstallerStage.InstallExtendedSubMenu -> CouiDialogSpec(
            title = stringResource(R.string.config_label_install_options),
            showAppInfo = true,
            primary = stringResource(R.string.install) to { viewModel.dispatch(InstallerViewAction.Install(true)) },
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.Installing -> CouiDialogSpec(
            title = stringResource(R.string.installer_installing),
            message = stage.appLabel,
            progress = stage.progress,
            showAppInfo = true,
            secondary = listOf(stringResource(R.string.installer_move_to_background) to background),
        )

        is InstallerStage.InstallingModule -> CouiDialogSpec(
            title = stringResource(
                if (stage.isFinished) R.string.installer_install_complete else R.string.installer_installing_module,
            ),
            output = stage.output,
            primary = if (stage.isFinished) stringResource(R.string.finish) to close else null,
            secondary = if (stage.isFinished) {
                emptyList()
            } else {
                listOf(stringResource(R.string.installer_move_to_background) to background)
            },
        )

        is InstallerStage.InstallWaitingUnknownSource -> CouiDialogSpec(
            title = stringResource(R.string.installer_waiting_unknown_source),
            secondary = listOf(
                stringResource(R.string.cancel) to cancel,
                stringResource(R.string.suggestion_allow_unknown_source) to {
                    viewModel.dispatch(InstallerViewAction.RequestUnknownSourcePermission)
                },
            ),
        )

        is InstallerStage.InstallConfirm -> CouiDialogSpec(
            title = stringResource(
                when (stage.requestType) {
                    com.rosan.installer.domain.session.model.ConfirmationRequestType.PRE_APPROVAL ->
                        R.string.installer_install_pre_approval

                    com.rosan.installer.domain.session.model.ConfirmationRequestType.PERMISSIONS ->
                        R.string.installer_permissions_confirm

                    com.rosan.installer.domain.session.model.ConfirmationRequestType.INSTALL ->
                        R.string.installer_install_confirm
                },
            ),
            message = stage.appLabel.toString(),
            showAppInfo = true,
            primary = stringResource(R.string.confirm) to {
                viewModel.dispatch(InstallerViewAction.ApproveSession(stage.sessionId, true))
            },
            secondary = listOf(stringResource(R.string.cancel) to {
                viewModel.dispatch(InstallerViewAction.ApproveSession(stage.sessionId, false))
            }),
        )

        is InstallerStage.InstallSuccess, is InstallerStage.InstallCompleted -> {
            val context = androidx.compose.ui.platform.LocalContext.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val openAppUseCase: OpenAppUseCase = org.koin.compose.koinInject()
            val capabilityProvider: DeviceCapabilityProvider = org.koin.compose.koinInject()
            val launchIntent = appInfo.packageName.takeIf { it.isNotBlank() }
                ?.let { context.packageManager.getLaunchIntentForPackage(it) }
            CouiDialogSpec(
                title = stringResource(R.string.installer_install_success),
                showAppInfo = true,
                actionRows = buildList {
                    if (launchIntent != null) {
                        add(
                            listOf(
                                stringResource(R.string.open) to {
                                    openInstalledApp(
                                        viewModel = viewModel,
                                        context = context,
                                        scope = scope,
                                        launchIntent = launchIntent,
                                        openAppUseCase = openAppUseCase,
                                        capabilityProvider = capabilityProvider,
                                    )
                                },
                            ),
                        )
                    }
                },
                // 没有启动入口（无界面/纯模块）时，主按钮就是「完成」
                secondary = if (launchIntent == null) {
                    listOf(stringResource(R.string.finish) to close)
                } else {
                    emptyList()
                },
            )
        }

        is InstallerStage.InstallFailed -> CouiDialogSpec(
            title = stringResource(R.string.installer_install_failed),
            message = uiStateErrorMessage(viewModel),
            secondary = listOf(stringResource(R.string.close) to close),
        )

        is InstallerStage.InstallRetryDowngradeUsingUninstall -> CouiDialogSpec(
            title = stringResource(R.string.installer_installing),
            showAppInfo = true,
            secondary = listOf(stringResource(R.string.installer_move_to_background) to background),
        )

        is InstallerStage.UninstallReady -> CouiDialogSpec(
            title = stringResource(
                if (uiStateIsArchived(viewModel)) R.string.uninstall_archive else R.string.installer_uninstall_app,
            ),
            showAppInfo = true,
            primary = stringResource(
                if (uiStateIsArchived(viewModel)) R.string.uninstall_archive else R.string.uninstall,
            ) to { viewModel.dispatch(InstallerViewAction.Uninstall) },
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.Uninstalling -> CouiDialogSpec(
            title = stringResource(R.string.installer_uninstalling),
            showAppInfo = true,
        )

        is InstallerStage.UninstallSuccess -> CouiDialogSpec(
            title = stringResource(R.string.uninstall_success_message),
            primary = stringResource(R.string.finish) to close,
        )

        is InstallerStage.UninstallFailed, is InstallerStage.UninstallResolveFailed -> CouiDialogSpec(
            title = stringResource(R.string.uninstall_failed_message),
            secondary = listOf(stringResource(R.string.close) to close),
        )

        is InstallerStage.UnarchiveReady -> CouiDialogSpec(
            title = stringResource(R.string.unarchive_title, stage.appLabel),
            message = stringResource(R.string.unarchive_message, stage.installerLabel),
            primary = stringResource(R.string.unarchive_restore) to {
                viewModel.dispatch(InstallerViewAction.StartUnarchive)
            },
            secondary = listOf(stringResource(R.string.cancel) to close),
        )

        is InstallerStage.Unarchiving -> CouiDialogSpec(
            title = stringResource(R.string.unarchive_restoring),
        )

        is InstallerStage.UnarchiveError -> CouiDialogSpec(
            title = stringResource(R.string.unarchive_error_action_required_title),
            message = stringResource(R.string.unarchive_error_action_required_message),
            primary = stringResource(stage.status.actionLabelResId) to {
                viewModel.dispatch(InstallerViewAction.OpenUnarchiveErrorAction)
            },
            secondary = listOf(stringResource(R.string.close) to close),
        )

        is InstallerStage.UnarchiveFailed -> CouiDialogSpec(
            title = stringResource(R.string.unarchive_failed),
            secondary = listOf(stringResource(R.string.close) to close),
        )
    }
}

@Composable
private fun uiStateErrorMessage(viewModel: InstallerViewModel): String? {
    val error = viewModel.uiState.value.error
    return error.message?.takeIf { it.isNotBlank() }
}

@Composable
private fun uiStateIsArchived(viewModel: InstallerViewModel): Boolean =
    viewModel.uiState.value.uiUninstallInfo?.isArchived == true

/**
 * 应用信息分组：图标 + 名称 + 包名，以及版本名 / 版本号 / SDK / 大小的新旧对比。
 *
 * 对比行完全按安装器设置渲染：
 * - [InstallerViewSettings.hideIdenticalComparisons] 为真且新旧一致时不显示旧值；
 * - [ConfigModel.displaySdk] 控制 SDK 行；
 * - [ConfigModel.displaySize] 控制大小行。
 */
@Composable
private fun CouiAppInfoGroup(
    appInfo: AppInfoState,
    currentPackage: PackageAnalysisResult?,
    settings: InstallerViewSettings,
    config: ConfigModel,
    dark: Boolean,
) {
    val colors = CouiTheme.colorScheme
    val entity = appInfo.primaryEntity
    val installed = currentPackage?.installedAppInfo

    // 应用头：ColorOS 安装确认样式，大图标 + 应用名 + 包名
    Group {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = com.itos.coui.layout.CouiPageDefaults.rowPadding,
                    vertical = 14.dp,
                ),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            val bitmap = appInfo.icon
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.container),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    val painter = rememberVectorPainter(CouiIcons.Filled.Certificate)
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.onSurfaceVariant),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(text = appInfo.label, kind = CouiTextKind.ItemTitle)
                Spacer(Modifier.height(3.dp))
                Text(text = appInfo.packageName, kind = CouiTextKind.ItemSummary)
            }
        }
    }

    // 版本与包信息：模块实体没有版本/SDK 字段，跳过空分组避免留下空标题
    if (entity is AppEntity.BaseEntity) Group(title = stringResource(R.string.installer_package_info)) {
        if (entity is AppEntity.BaseEntity) {
            CouiCompareRow(
                label = stringResource(R.string.installer_version_name_label),
                icon = com.rosan.installer.ui.icons.AppIcons.Info,
                newValue = entity.versionName,
                oldValue = installed?.versionName,
                hideIdentical = settings.hideIdenticalComparisons,
            )
            CouiRowDivider()
            CouiCompareRow(
                label = stringResource(R.string.installer_version_code_label),
                icon = com.rosan.installer.ui.icons.AppIcons.Rule,
                newValue = entity.versionCode.toString(),
                oldValue = installed?.versionCode?.toString(),
                hideIdentical = settings.hideIdenticalComparisons,
            )
            if (config.displaySdk) {
                CouiCompareRow(
                    label = stringResource(R.string.installer_package_min_sdk_label),
                    icon = com.rosan.installer.ui.icons.AppIcons.Android,
                    newValue = entity.minSdk ?: "-",
                    oldValue = installed?.minSdk?.toString(),
                    hideIdentical = settings.hideIdenticalComparisons,
                )
                CouiCompareRow(
                    label = stringResource(R.string.installer_package_target_sdk_label),
                    icon = com.rosan.installer.ui.icons.AppIcons.Android,
                    newValue = entity.targetSdk ?: "-",
                    oldValue = installed?.targetSdk?.toString(),
                    hideIdentical = settings.hideIdenticalComparisons,
                )
            }
            if (config.displaySize && entity.size > 0) {
                CouiCompareRow(
                    label = stringResource(R.string.installer_package_size_label),
                    icon = com.rosan.installer.ui.icons.AppIcons.ShowSize,
                    newValue = entity.size.formatSize(),
                    oldValue = null,
                    hideIdentical = settings.hideIdenticalComparisons,
                )
            }
        }
    }
}

/** 一行「标签 + 新值（→ 旧值）」对比，新旧相同时按设置隐藏旧值。 */
@Composable
private fun CouiCompareRow(
    label: String,
    newValue: String,
    oldValue: String?,
    hideIdentical: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val colors = CouiTheme.colorScheme
    val showOld = oldValue != null && (!hideIdentical || oldValue != newValue)
    val combined = if (showOld) "$oldValue → $newValue" else newValue
    // 值太长时优先保住标题：标题独占一行，值折到下一行可换行，避免标题被压成「版本…」
    val stacked = combined.length > 16

    val valueBlock: @Composable () -> Unit = {
        Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            modifier = if (stacked) Modifier.fillMaxWidth() else Modifier.widthIn(max = 200.dp),
        ) {
            if (showOld) {
                Text(
                    text = "$oldValue →",
                    kind = CouiTextKind.ItemSummary,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Text(
                text = newValue,
                kind = CouiTextKind.ItemValue,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (stacked) TextAlign.Start else TextAlign.End,
                modifier = Modifier.padding(start = if (showOld) 6.dp else 0.dp),
            )
        }
    }

    Item(
        icon = icon?.let { { com.rosan.installer.ui.page.coui.widgets.CouiRowIcon(it) } },
        iconSize = com.rosan.installer.ui.page.coui.widgets.CouiIconBlockSize,
        // 对比行是紧凑信息行：压缩 Item 默认的上下内边距，密度对齐设置页的 COUI 行
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = com.itos.coui.layout.CouiPageDefaults.rowPadding,
            vertical = 10.dp,
        ),
        summary = if (stacked) valueBlock else null,
        // trailing 不允许为 null：stacked 时给空内容，值已放到 summary 行
        trailing = if (stacked) ({}) else valueBlock,
    ) {
        Text(
            text = label,
            kind = CouiTextKind.ItemTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 凝光进度条：细胶囊轨道 + accent 实心填充 + 同行百分比，真机手感对齐 ColorOS 安装确认。
 *
 * 不再借用交互式 Slider（disabled 时轨道会整体变灰，且自带 48dp 触控高度与手柄语义），
 * 这里按凝光 Slider 的轨道语言自绘：胶囊 Shape、CouiSliderDefaults 的轨道配色。
 * progress < 0 视为不定进度，做往复游走动画。
 */
@Composable
private fun CouiProgressBar(progress: Float, dark: Boolean) {
    val colors = CouiTheme.colorScheme
    val trackColor = com.itos.coui.slider.CouiSliderDefaults.colors(colors.accent, dark, enabled = true)
    val indeterminate = progress < 0f

    // 进度平滑：进度跳变时弹簧跟随，避免一帧跳满
    val animated = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(progress, indeterminate) {
        if (indeterminate) {
            // 不定进度：0 → 0.75 往复，颜色内不做循环淡入淡出，保持凝光的克制
            while (true) {
                animated.animateTo(
                    0.75f,
                    androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing),
                )
                animated.snapTo(0f)
            }
        } else {
            animated.animateTo(
                progress.coerceIn(0f, 1f),
                androidx.compose.animation.core.spring(
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }

    Row(
        // 左端让出图标块宽度，与上方信息行的文字列对齐；右端贴卡片右内边
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = com.itos.coui.layout.CouiPageDefaults.rowPadding + 14.dp,
                end = com.itos.coui.layout.CouiPageDefaults.rowPadding,
                top = 10.dp,
                bottom = 12.dp,
            ),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(com.itos.coui.shape.CouiCapsuleShape)
                .background(trackColor.inactiveTrack),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated.value.coerceIn(0f, 1f))
                    .clip(com.itos.coui.shape.CouiCapsuleShape)
                    .background(trackColor.activeTrack),
            )
        }
        Text(
            text = if (indeterminate) "…" else "${(animated.value * 100).toInt()}%",
            kind = CouiTextKind.ItemValue,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            // 不定宽：百分比右端仍贴卡片右内边，同时与进度条只留 8dp，避免中间空一大截
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** 模块安装日志：以等宽小字分组显示，仅保留最后 200 行避免弹窗过长。 */
@Composable
private fun CouiOutputGroup(lines: List<String>, dark: Boolean) {
    val tail = remember(lines) { lines.takeLast(200) }
    Group(title = stringResource(R.string.installer_install_module)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            tail.forEach { line ->
                Text(
                    text = line,
                    kind = CouiTextKind.ItemSummary,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

/**
 * 临时设置区：自动删除、显示 SDK、显示大小三项，只对本次安装生效。
 *
 * 折叠状态初值由 [InstallerViewSettings.expandTemporarySettingsByDefault] 决定。
 */
@Composable
private fun CouiTemporarySettings(
    expanded: Boolean,
    onToggle: () -> Unit,
    config: ConfigModel,
    onConfigChange: ((ConfigModel) -> ConfigModel) -> Unit,
) {
    Group(title = stringResource(R.string.installer_settings)) {
        CouiBaseItem(
            title = stringResource(R.string.config_label_install_options),
            summary = if (expanded) null else stringResource(R.string.details),
            icon = com.rosan.installer.ui.icons.AppIcons.InstallMode,
            onClick = onToggle,
        )
        if (expanded) {
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_auto_delete),
                icon = com.rosan.installer.ui.icons.AppIcons.Delete,
                summary = stringResource(R.string.config_auto_delete_desc),
                checked = config.autoDelete,
                onCheckedChange = { value -> onConfigChange { it.copy(autoDelete = value) } },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_display_sdk_version),
                icon = com.rosan.installer.ui.icons.AppIcons.Android,
                checked = config.displaySdk,
                onCheckedChange = { value -> onConfigChange { it.copy(displaySdk = value) } },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_display_size),
                icon = com.rosan.installer.ui.icons.AppIcons.ShowSize,
                checked = config.displaySize,
                onCheckedChange = { value -> onConfigChange { it.copy(displaySize = value) } },
            )
        }
    }
}

/** 安装成功后打开应用：特权启动优先，失败回退标准 intent，随后按设置延迟关闭。 */
private fun openInstalledApp(
    viewModel: InstallerViewModel,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    launchIntent: android.content.Intent,
    openAppUseCase: OpenAppUseCase,
    capabilityProvider: DeviceCapabilityProvider,
) {
    val config = viewModel.uiState.value.config
    val hasPrivilege = config.isPrivileged(capabilityProvider)
    viewModel.dispatch(InstallerViewAction.PrepareClose)
    scope.launch {
        when (openAppUseCase(config = config, launchIntent = launchIntent)) {
            is OpenAppUseCase.Result.SuccessPrivileged -> {
                viewModel.dispatch(InstallerViewAction.Close)
            }

            is OpenAppUseCase.Result.FallbackRequired -> {
                context.startActivity(launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                kotlinx.coroutines.delay(
                    if (!hasPrivilege) {
                        viewModel.uiState.value.viewSettings.closeSessionCountDown * 1000L
                    } else {
                        OpenAppUseCase.PRIVILEGED_START_TIMEOUT_MS
                    },
                )
                viewModel.dispatch(InstallerViewAction.Close)
            }
        }
    }
}

/**
 * 安装页窗口的背景层：应用图标放大模糊 + 凝光色晕 + 压暗渐变。
 *
 * 它同时是弹窗/半屏面板官方材质的采样源（调用方负责在 modifier 上挂 couiBackdrop），
 * 所以必须是真实绘制的内容，不能是透明层——采样为空会让材质退化成纯色块。
 */
@Composable
private fun InstallerBackdropSurface(
    icon: ImageBitmap?,
    real: ImageBitmap?,
    dark: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val base = if (dark) Color(0xFF232A36) else Color(0xFFE9ECF4)
    Box(
        modifier
            .fillMaxSize()
            .background(base),
    ) {
        if (real != null) {
            // 真实屏幕帧（已精确缩到宽 320px）：放大铺满就是均匀模糊，再补少量细模糊
            Image(
                bitmap = real,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(5.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
            )
        } else if (icon != null && RealScreenBackdrop.generation == 0) {
            // 只在从未成功抓过真实帧时才用图标兜底。
            // 一旦抓过真帧，宁可显示纯色也不能拿图标冒充背景（会被误认为真实背景）。
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 1f,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(40.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
            )
        }
        // 色晕只给「没有真实帧」的兜底背景用。
        // 真实帧上叠主题色会把原画面冲淡成一条人造渐变，看着就不像背景了。
        if (real == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (dark) 0.70f else 0.45f),
                                Color.Transparent,
                            ),
                            radius = 1600f,
                        ),
                    ),
            )
        }
        // 压暗：真实帧只轻度压暗保住对比度，压重了整片发黑反而不像背景
        val dimTop = if (real != null) (if (dark) 0.06f else 0.02f) else (if (dark) 0.26f else 0.06f)
        val dimBottom = if (real != null) (if (dark) 0.18f else 0.08f) else (if (dark) 0.52f else 0.20f)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = dimTop),
                            Color.Black.copy(alpha = dimBottom),
                        ),
                    ),
                ),
        )
    }
}
