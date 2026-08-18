// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.history

import android.content.ClipData
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.history.model.InstallMethod
import com.rosan.installer.domain.history.model.OperationHistoryModel
import com.rosan.installer.domain.history.model.OperationStatus
import com.rosan.installer.ui.family.miuix.widgets.AppMiuixBackButton
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopAppBar
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopBarIconButton
import com.rosan.installer.ui.family.miuix.widgets.installerMiuixTopBarScroll
import com.rosan.installer.ui.feature.settings.history.HistoryBadgeType
import com.rosan.installer.ui.feature.settings.history.HistorySearchField
import com.rosan.installer.ui.feature.settings.history.HistorySearchResult
import com.rosan.installer.ui.feature.settings.history.HistoryViewAction
import com.rosan.installer.ui.feature.settings.history.HistoryViewModel
import com.rosan.installer.ui.feature.settings.history.filterHistoryRecords
import com.rosan.installer.ui.feature.settings.history.formatHistoryTime
import com.rosan.installer.ui.feature.settings.history.hasNoHistorySearchResults
import com.rosan.installer.ui.feature.settings.history.historyAuthorizerText
import com.rosan.installer.ui.feature.settings.history.historyBadgeType
import com.rosan.installer.ui.feature.settings.history.labelRes
import com.rosan.installer.ui.feature.settings.history.rememberHistorySearchTexts
import com.rosan.installer.ui.miuix.icons.AppMiuixIcons
import com.rosan.installer.ui.miuix.theme.rememberMiuixBlurBackdrop
import com.rosan.installer.ui.miuix.widgets.InstallerMiuixBackdropSurface
import com.rosan.installer.ui.miuix.widgets.MiuixBadge
import com.rosan.installer.ui.miuix.widgets.MiuixDropdown
import com.rosan.installer.ui.miuix.widgets.rememberMiuixPopupBackdropActive
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.util.toast
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MiuixHistoryPage(
    enableBlur: Boolean,
    useOs4: Boolean = false,
    viewModel: HistoryViewModel = koinViewModel(),
    title: String,
    outerPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isContentScrolled by remember(listState, scrollBehavior) {
        computedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }
    val layoutDirection = LocalLayoutDirection.current
    val topBarBackdrop = rememberMiuixBlurBackdrop(enableBlur)
    val menuBackdrop = rememberMiuixBlurBackdrop(useOs4 && enableBlur)
    val historyMenuAnchor = rememberGlassPopupAnchor()
    var showHistoryMenu by remember { mutableStateOf(false) }
    val historyMenuActive = rememberMiuixPopupBackdropActive(showHistoryMenu)
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val searchTexts = rememberHistorySearchTexts(state.isSystemApp)
    val visibleRecords = remember(
        state.records,
        state.searchQuery,
        state.searchField,
        searchTexts
    ) {
        filterHistoryRecords(state.records, state.searchField, state.searchQuery, searchTexts)
    }
    val hasNoSearchResults = hasNoHistorySearchResults(
        records = state.records,
        query = state.searchQuery,
        visibleRecords = visibleRecords
    )

    var selectedRecord by remember { mutableStateOf<OperationHistoryModel?>(null) }
    var showRecordDetailSheet by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var showDisableConfirmDialog by remember { mutableStateOf(false) }
    val historyEnableText = stringResource(R.string.history_enable)
    val historyShowIndicatorsText = stringResource(R.string.history_show_indicators)
    val historyMenuEntries = remember(
        state.isHistoryEnabled,
        state.areIndicatorsEnabled,
        historyEnableText,
        historyShowIndicatorsText,
    ) {
        listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = historyEnableText,
                        selected = state.isHistoryEnabled,
                        onClick = {
                            if (state.isHistoryEnabled) {
                                showDisableConfirmDialog = true
                            } else {
                                viewModel.dispatch(HistoryViewAction.SetHistoryEnabled(enabled = true))
                            }
                        },
                    ),
                ),
            ),
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = historyShowIndicatorsText,
                        selected = state.areIndicatorsEnabled,
                        onClick = {
                            viewModel.dispatch(
                                HistoryViewAction.SetIndicatorsEnabled(
                                    enabled = !state.areIndicatorsEnabled,
                                ),
                            )
                        },
                    ),
                ),
            ),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (menuBackdrop != null && historyMenuActive) Modifier.layerBackdrop(menuBackdrop) else Modifier),
            topBar = {
                Column {
                    InstallerMiuixTopAppBar(
                        useOs4 = useOs4,
                        backdrop = topBarBackdrop,
                        isContentScrolled = isContentScrolled,
                        title = title,
                        actions = {
                            if (useOs4) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val canClearHistory = state.isHistoryEnabled && state.records.isNotEmpty()
                                    if (canClearHistory) {
                                        InstallerMiuixTopBarIconButton(onClick = { showClearConfirmDialog = true }) {
                                            Icon(
                                                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                                contentDescription = stringResource(R.string.history_clear),
                                                modifier = Modifier.size(24.dp),
                                                tint = MiuixTheme.colorScheme.onSurface,
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            enabled = false,
                                            onClick = {},
                                            minWidth = GlassTopAppBarDefaults.ButtonSize,
                                            minHeight = GlassTopAppBarDefaults.ButtonSize,
                                        ) {
                                            Icon(
                                                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                                contentDescription = stringResource(R.string.history_clear),
                                                modifier = Modifier.size(24.dp),
                                                tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                                            )
                                        }
                                    }
                                    InstallerMiuixTopBarIconButton(
                                        onClick = { showHistoryMenu = !showHistoryMenu },
                                        modifier = Modifier.glassPopupAnchor(
                                            anchor = historyMenuAnchor,
                                            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                            floating = isContentScrolled,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Tune.toImageVector(),
                                            contentDescription = stringResource(R.string.history_recording),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .glassPopupAnchorContent(historyMenuAnchor),
                                            tint = MiuixTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            } else {
                                IconButton(
                                    enabled = state.isHistoryEnabled && state.records.isNotEmpty(),
                                    onClick = { showClearConfirmDialog = true },
                                ) {
                                    Icon(
                                        imageVector = AppMiuixIcons.Delete,
                                        contentDescription = stringResource(R.string.history_clear),
                                    )
                                }
                                OverlayIconDropdownMenu(
                                    entries = historyMenuEntries,
                                    // Keep the grouped toggle menu open, as in the Miuix example's
                                    // grouped and multi-select menus, so both states can be adjusted together.
                                    collapseOnSelection = false,
                                ) {
                                    Icon(
                                        imageVector = AppMiuixIcons.Tune,
                                        contentDescription = stringResource(R.string.history_recording),
                                    )
                                }
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                    if (state.isHistoryEnabled) {
                        val searchFields = HistorySearchField.entries
                        val selectedFieldIndex = searchFields.indexOf(state.searchField).coerceAtLeast(0)
                        MiuixDropdown(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = horizontalSafeInsets.calculateStartPadding(layoutDirection),
                                    end = horizontalSafeInsets.calculateEndPadding(layoutDirection)
                                ),
                            items = searchFields.map { stringResource(it.labelRes()) },
                            selectedIndex = selectedFieldIndex,
                            onSelectedIndexChange = { index ->
                                searchFields.getOrNull(index)?.let {
                                    viewModel.dispatch(HistoryViewAction.SelectSearchField(it))
                                }
                            }
                        )
                        InputField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp + horizontalSafeInsets.calculateStartPadding(layoutDirection),
                                    end = 16.dp + horizontalSafeInsets.calculateEndPadding(layoutDirection),
                                    bottom = 8.dp
                                ),
                            query = state.searchQuery,
                            onQueryChange = { viewModel.dispatch(HistoryViewAction.Search(it)) },
                            label = stringResource(R.string.search),
                            expanded = false,
                            onExpandedChange = {},
                            onSearch = {}
                        )
                    }
                }
            },
        ) { innerPadding ->
            InstallerMiuixBackdropSurface(
                backdrop = topBarBackdrop,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.isLoading && state.records.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = innerPadding.calculateTopPadding(),
                                bottom = outerPadding.calculateBottomPadding(),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            InfiniteProgressIndicator()
                            Text(
                                text = stringResource(id = R.string.loading),
                                style = MiuixTheme.textStyles.main,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (useOs4) Modifier.scrollEndHaptic() else Modifier)
                            .installerMiuixTopBarScroll(scrollBehavior),
                        contentPadding = PaddingValues(
                            start = innerPadding.calculateStartPadding(layoutDirection) + outerPadding.calculateStartPadding(
                                layoutDirection,
                            ) + 16.dp,
                            top = innerPadding.calculateTopPadding() + 16.dp,
                            end = innerPadding.calculateEndPadding(layoutDirection) + outerPadding.calculateEndPadding(
                                layoutDirection,
                            ) + 16.dp,
                            bottom = outerPadding.calculateBottomPadding() + 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        overscrollEffect = null,
                    ) {
                        if (!state.isHistoryEnabled || visibleRecords.isEmpty()) {
                            item {
                                EmptyHistory(
                                    isHistoryEnabled = state.isHistoryEnabled,
                                    noMatches = hasNoSearchResults,
                                    modifier = Modifier
                                        .fillParentMaxSize()
                                        .padding(horizontal = 8.dp),
                                )
                            }
                        } else {
                            items(visibleRecords, key = { it.id }) { record ->
                                HistoryRecordBriefCard(
                                    record = record,
                                    showIndicator = state.areIndicatorsEnabled,
                                    onClick = {
                                        selectedRecord = record
                                        showRecordDetailSheet = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (useOs4) {
            GlassIconDropdownMenu(
                show = showHistoryMenu,
                onDismissRequest = { showHistoryMenu = false },
                anchor = historyMenuAnchor,
                anchorContent = {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Tune.toImageVector(),
                        contentDescription = stringResource(R.string.history_recording),
                        modifier = Modifier.size(24.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                },
                entries = historyMenuEntries,
                backdrop = menuBackdrop,
                visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(InstallerTheme.isDark)),
                collapseOnSelection = false,
            )
        }
    }

    HistoryClearConfirmDialog(
        show = showClearConfirmDialog,
        onDismiss = { showClearConfirmDialog = false },
        onConfirm = {
            showClearConfirmDialog = false
            viewModel.dispatch(HistoryViewAction.ClearHistory)
        },
    )

    HistoryDisableConfirmDialog(
        show = showDisableConfirmDialog,
        onDismiss = { showDisableConfirmDialog = false },
        onDisableAndKeep = {
            showDisableConfirmDialog = false
            viewModel.dispatch(HistoryViewAction.SetHistoryEnabled(enabled = false))
        },
        onDisableAndClear = {
            showDisableConfirmDialog = false
            viewModel.dispatch(
                HistoryViewAction.SetHistoryEnabled(
                    enabled = false,
                    clearHistory = true,
                ),
            )
        },
    )

    selectedRecord?.let { record ->
        WindowBottomSheet(
            show = showRecordDetailSheet,
            backgroundColor = MiuixTheme.colorScheme.surfaceContainerHigh,
            startAction = {
                val dismissState = LocalDismissState.current
                AppMiuixBackButton(
                    icon = AppMiuixIcons.Close,
                    iconTint = MiuixTheme.colorScheme.onSurface,
                    onClick = { dismissState?.invoke() ?: run { showRecordDetailSheet = false } },
                )
            },
            title = record.appLabel ?: record.packageName,
            insideMargin = DpSize(24.dp, 0.dp),
            onDismissRequest = { showRecordDetailSheet = false },
            onDismissFinished = { selectedRecord = null },
        ) {
            HistoryRecordDetailContent(
                record = record,
                isSystemApp = state.isSystemApp,
                modifier = Modifier
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmptyHistory(isHistoryEnabled: Boolean, noMatches: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = if (noMatches && isHistoryEnabled) Arrangement.Top else Arrangement.Center,
    ) {
        Text(
            text = stringResource(
                if (isHistoryEnabled) {
                    if (noMatches) R.string.history_search_empty_title else R.string.history_empty_title
                } else {
                    R.string.history_disabled_title
                },
            ),
            style = MiuixTheme.textStyles.title2,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = stringResource(
                if (isHistoryEnabled) {
                    if (noMatches) R.string.history_search_empty_desc else R.string.history_empty_desc
                } else {
                    R.string.history_disabled_desc
                },
            ),
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun HistoryRecordBriefCard(record: OperationHistoryModel, showIndicator: Boolean, onClick: () -> Unit) {
    val statusColor = if (record.status == OperationStatus.SUCCESS) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.error
    }
    val badgeType = record.historyBadgeType(LocalContext.current.packageName)
    val badgeColor = if (badgeType == HistoryBadgeType.DOWNGRADE) {
        MiuixTheme.colorScheme.error
    } else {
        MiuixTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = record.appLabel ?: record.packageName,
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (showIndicator && badgeType != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    MiuixBadge(
                        text = stringResource(badgeType.labelRes()),
                        textColor = badgeColor,
                        containerColor = badgeColor.copy(alpha = 0.2f),
                    )
                }
            }
            Text(
                text = stringResource(record.status.labelRes()),
                style = MiuixTheme.textStyles.subtitle,
                color = statusColor,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        Spacer(modifier = Modifier.size(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = record.packageName,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = record.timestamp.formatHistoryTime(),
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun HistoryRecordDetailContent(record: OperationHistoryModel, isSystemApp: Boolean, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_package_name),
                value = record.packageName,
            )
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_operation_type),
                value = stringResource(record.operationType.labelRes()),
            )
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_time),
                value = record.timestamp.formatHistoryTime(),
            )
        }
        if (record.installMethod != InstallMethod.SESSION) {
            item {
                HistoryInfoLine(
                    title = stringResource(R.string.history_version_change),
                    value = stringResource(record.versionChange.labelRes()),
                )
            }
            item {
                HistoryInfoLine(
                    title = stringResource(R.string.history_version_name),
                    value = versionNameText(record),
                )
            }
            item {
                HistoryInfoLine(
                    title = stringResource(R.string.history_version_code),
                    value = versionCodeText(record),
                )
            }
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_initiator),
                value = record.initiatorPackageName ?: stringResource(R.string.history_unknown),
            )
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_installer_package),
                value = record.installerPackageName ?: stringResource(R.string.history_unknown),
            )
        }
        if (record.installMethod != InstallMethod.SESSION) {
            item {
                HistoryInfoLine(
                    title = stringResource(R.string.history_apk_path),
                    value = sourcePathText(record),
                )
            }
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_method),
                value = stringResource(record.installMethod.labelRes()),
            )
        }
        item {
            HistoryInfoLine(
                title = stringResource(R.string.history_authorizer),
                value = historyAuthorizerText(record.authorizer, isSystemApp),
            )
        }
        if (record.status == OperationStatus.FAILED) {
            item {
                HistoryInfoLine(
                    title = stringResource(R.string.history_error),
                    value = listOfNotNull(record.errorType, record.errorSummary).joinToString(": ")
                        .ifBlank { stringResource(R.string.history_unknown) },
                    valueColor = MiuixTheme.colorScheme.error,
                )
            }
        }
        item {
            Spacer(
                modifier = Modifier
                    .padding(
                        bottom = 24.dp +
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                            WindowInsets.captionBar.asPaddingValues().calculateBottomPadding(),
                    ),
            )
        }
    }
}

@Composable
private fun HistoryInfoLine(
    title: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.onSurface,
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(value) {
                detectTapGestures(
                    onLongPress = {
                        coroutineScope.launch {
                            clipboard.setClipEntry(ClipData.newPlainText(title, value).toClipEntry())
                        }
                        context.toast(R.string.copied_format, value)
                    },
                )
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.main,
            color = valueColor,
        )
    }
}

@Composable
private fun versionNameText(record: OperationHistoryModel): String = stringResource(
    R.string.history_version_pair,
    record.oldVersionName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.history_none),
    record.newVersionName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.history_none),
)

@Composable
private fun versionCodeText(record: OperationHistoryModel): String = stringResource(
    R.string.history_version_pair,
    record.oldVersionCode?.toString() ?: stringResource(R.string.history_none),
    record.newVersionCode?.toString() ?: stringResource(R.string.history_none),
)

@Composable
private fun sourcePathText(record: OperationHistoryModel): String = record.sourcePaths.takeIf { it.isNotEmpty() }?.joinToString(separator = "\n")
    ?: stringResource(R.string.history_none)

@Composable
private fun HistoryClearConfirmDialog(show: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    WindowDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.history_clear_confirm_title),
        content = {
            Column {
                Text(
                    text = stringResource(R.string.history_clear_confirm_desc),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.size(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                        text = stringResource(R.string.cancel),
                    )
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm,
                        text = stringResource(R.string.clear),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

@Composable
private fun HistoryDisableConfirmDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onDisableAndKeep: () -> Unit,
    onDisableAndClear: () -> Unit,
) {
    WindowDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.history_disable_confirm_title),
        content = {
            Column {
                Text(
                    text = stringResource(R.string.history_disable_confirm_desc),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.size(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDisableAndKeep,
                        text = stringResource(R.string.history_disable_and_keep),
                    )
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDisableAndClear,
                        text = stringResource(R.string.history_disable_and_clear),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}
