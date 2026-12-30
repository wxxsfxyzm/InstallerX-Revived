// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.installer.sheetcontent

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.data.engine.parser.getDisplayName
import com.rosan.installer.data.engine.parser.getSplitDisplayName
import com.rosan.installer.domain.engine.model.install.MmzSelectionMode
import com.rosan.installer.domain.engine.model.install.SessionMode
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.miuix.widgets.MiuixCheckboxWidget
import com.rosan.installer.ui.miuix.widgets.MiuixInstallerTipCard
import com.rosan.installer.ui.miuix.widgets.MiuixMultiApkCheckboxWidget
import com.rosan.installer.ui.miuix.widgets.MiuixNavigationItemWidget
import com.rosan.installer.ui.miuix.widgets.WarningCard
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.miuixSheetCardColors
import com.rosan.installer.ui.util.getSupportSubtitle
import com.rosan.installer.ui.util.isGestureNavigation
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun InstallChoiceContent(
    viewModel: InstallerViewModel,
    selectionMode: MmzSelectionMode,
    onSelectionModeChange: (MmzSelectionMode) -> Unit,
    onSelectMixedModuleType: (Boolean) -> Unit,
    onBackToTypeChoice: () -> Unit,
    onCancel: () -> Unit,
) {
    val isDarkMode = InstallerTheme.isDark
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val analysisResults = uiState.analysisResults
    val sourceType = analysisResults.firstOrNull()?.appEntities?.firstOrNull()?.app?.sourceType ?: DataType.NONE
    val currentSessionMode = analysisResults.firstOrNull()?.sessionMode ?: SessionMode.Single
    val isMultiApk = currentSessionMode == SessionMode.Batch
    val isModuleApk = sourceType == DataType.MIXED_MODULE_APK
    val isMixedModuleZip = sourceType == DataType.MIXED_MODULE_ZIP
    val totalModuleCount = analysisResults.flatMap { it.appEntities }
        .count { it.app is AppEntity.ModuleEntity }
    val isInstallTypeChoice = isModuleApk ||
        (isMixedModuleZip && selectionMode == MmzSelectionMode.INITIAL_CHOICE && totalModuleCount == 1)
    val primaryButtonTextRes = if (isMultiApk) R.string.install else R.string.next
    val primaryButtonAction = if (isMultiApk) {
        { viewModel.dispatch(InstallerViewAction.InstallMultiple) }
    } else {
        { viewModel.dispatch(InstallerViewAction.InstallPrepare) }
    }

    // Flatten all selected entities across all package results
    val allSelectedEntities = analysisResults.flatMap { it.appEntities }.filter { it.selected }

    // Count modules and apps separately
    val selectedModuleCount = allSelectedEntities.count { it.app is AppEntity.ModuleEntity }
    val selectedAppCount = allSelectedEntities.count { it.app !is AppEntity.ModuleEntity }

    // Define error conditions
    val isMixedError = selectedModuleCount > 0 && selectedAppCount > 0
    // Error: Cannot select multiple modules
    val isMultiModuleError = selectedModuleCount > 1

    // Determine error message
    val errorMessage = when {
        isMixedError -> stringResource(R.string.installer_error_mixed_selection)
        isMultiModuleError -> stringResource(R.string.installer_error_multiple_modules)
        else -> null
    }

    // Determine if the primary action should be enabled
    // Must have at least one selection, and no errors
    val isPrimaryActionEnabled = allSelectedEntities.isNotEmpty() && !isMixedError && !isMultiModuleError

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val cardText = sourceType.getSupportSubtitle(selectionMode = selectionMode)
        cardText?.let { MiuixInstallerTipCard(it) }

        AnimatedVisibility(
            visible = errorMessage != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            WarningCard(isDark = isDarkMode, message = errorMessage ?: "")
        }

        if (isMixedModuleZip && selectionMode == MmzSelectionMode.INITIAL_CHOICE && totalModuleCount == 1) {
            Box(modifier = Modifier.weight(1f, fill = false)) {
                MixedModuleZip_InitialChoice(
                    analysisResults = analysisResults,
                    viewModel = viewModel,
                    apkChooseAll = uiState.config.apkChooseAll,
                    onSelectMixedModuleType = onSelectMixedModuleType,
                ) { onSelectionModeChange(MmzSelectionMode.APK_CHOICE) }
            }
        } else {
            val resultsForList = if (isMixedModuleZip && selectionMode == MmzSelectionMode.APK_CHOICE) {
                analysisResults.mapNotNull { pkgResult ->
                    val apkEntities = pkgResult.appEntities.filter {
                        it.app is AppEntity.BaseEntity || it.app is AppEntity.SplitEntity || it.app is AppEntity.DexMetadataEntity
                    }
                    if (apkEntities.isEmpty()) {
                        null
                    } else {
                        pkgResult.copy(appEntities = apkEntities)
                    }
                }
            } else {
                analysisResults
            }

            Box(modifier = Modifier.weight(1f, fill = false)) {
                ChoiceLazyList(
                    analysisResults = resultsForList,
                    viewModel = viewModel,
                    isModuleApk = isModuleApk,
                    isMultiApk = isMultiApk || (isMixedModuleZip && selectionMode == MmzSelectionMode.APK_CHOICE),
                    onSelectMixedModuleType = onSelectMixedModuleType,
                )
            }
        }

        if (!isInstallTypeChoice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = if (isGestureNavigation()) 24.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isMultiApk || isMixedModuleZip) {
                    val isBack = isMixedModuleZip && selectionMode == MmzSelectionMode.APK_CHOICE
                    TextButton(
                        onClick = {
                            if (isBack) {
                                onBackToTypeChoice()
                            } else {
                                onCancel()
                            }
                        },
                        text = stringResource(if (isBack) R.string.back else R.string.cancel),
                        colors = ButtonDefaults.textButtonColors(
                            color = if (isDynamicColor) MiuixTheme.colorScheme.secondaryContainerVariant else MiuixTheme.colorScheme.secondaryVariant,
                            textColor = if (isDynamicColor) MiuixTheme.colorScheme.onSecondaryContainerVariant else MiuixTheme.colorScheme.onSecondaryVariant,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Determine if primary button should be shown
                // 1. MultiApk mode (always show)
                // 2. Normal mode (not module, not mixed zip)
                // 3. Mixed zip in APK choice mode
                val showPrimaryButton = isMultiApk ||
                    (!isModuleApk && !isMixedModuleZip) ||
                    (isMixedModuleZip && selectionMode == MmzSelectionMode.APK_CHOICE)

                if (showPrimaryButton) {
                    val (currentPrimaryTextRes, currentPrimaryAction) =
                        if (isMixedModuleZip && selectionMode == MmzSelectionMode.APK_CHOICE) {
                            R.string.install to { viewModel.dispatch(InstallerViewAction.InstallMultiple) }
                        } else {
                            primaryButtonTextRes to primaryButtonAction
                        }

                    TextButton(
                        onClick = currentPrimaryAction,
                        text = stringResource(currentPrimaryTextRes),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        enabled = isPrimaryActionEnabled,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceLazyList(
    analysisResults: List<PackageAnalysisResult>,
    viewModel: InstallerViewModel,
    isModuleApk: Boolean,
    isMultiApk: Boolean,
    onSelectMixedModuleType: (Boolean) -> Unit,
) {
    if (isModuleApk) {
        val allSelectableEntities = analysisResults.flatMap { it.appEntities }
        val baseSelectableEntity = allSelectableEntities.firstOrNull { it.app is AppEntity.BaseEntity }
        val moduleSelectableEntity = allSelectableEntities.firstOrNull { it.app is AppEntity.ModuleEntity }

        LazyColumn(
            modifier = Modifier
                .wrapContentSize()
                .scrollEndHaptic()
                .overScrollVertical(),
            overscrollEffect = null,
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = miuixSheetCardColors(),
                ) {
                    if (baseSelectableEntity != null) {
                        val baseEntityInfo = baseSelectableEntity.app as AppEntity.BaseEntity
                        MiuixNavigationItemWidget(
                            title = baseEntityInfo.label ?: "N/A",
                            description = stringResource(R.string.installer_package_name, baseEntityInfo.packageName),
                            onClick = {
                                onSelectMixedModuleType(false)
                            },
                        )
                    }

                    if (moduleSelectableEntity != null) {
                        val moduleEntityInfo = moduleSelectableEntity.app as AppEntity.ModuleEntity
                        MiuixNavigationItemWidget(
                            title = moduleEntityInfo.name,
                            description = stringResource(R.string.installer_module_id, moduleEntityInfo.id),
                            onClick = {
                                onSelectMixedModuleType(true)
                            },
                        )
                    }
                }
            }
        }
    } else if (isMultiApk) {
        val allPackagesSelected = analysisResults.isNotEmpty() && analysisResults.all { pkg ->
            pkg.appEntities.any { it.app !is AppEntity.ModuleEntity && it.selected }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            if (analysisResults.size > 1) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = miuixSheetCardColors(),
                ) {
                    MiuixCheckboxWidget(
                        title = stringResource(
                            if (allPackagesSelected) R.string.installer_deselect_all else R.string.installer_select_all,
                        ),
                        description = "",
                        checked = allPackagesSelected,
                        onCheckedChange = {
                            viewModel.dispatch(InstallerViewAction.SetApkSelection(!allPackagesSelected))
                        },
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .wrapContentSize()
                    .scrollEndHaptic()
                    .overScrollVertical(),
                overscrollEffect = null,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                itemsIndexed(analysisResults, key = { _, it -> it.packageName }) { _, packageResult ->
                val itemsInGroup = packageResult.appEntities
                // Filter specifically for Base entities to determine display logic
                val baseEntities = remember(itemsInGroup) {
                    itemsInGroup.filter { it.app is AppEntity.BaseEntity }
                }
                // Treat as single item if there is at most 1 Base APK,
                // even if there are multiple files (splits) in the group.
                val isTreatAsSingle = baseEntities.size <= 1

                val baseInfo = remember(itemsInGroup) {
                    itemsInGroup.firstNotNullOfOrNull { it.app as? AppEntity.BaseEntity }
                }
                val moduleInfo = remember(itemsInGroup) {
                    itemsInGroup.firstNotNullOfOrNull { it.app as? AppEntity.ModuleEntity }
                }
                val appLabel = baseInfo?.label ?: moduleInfo?.name ?: packageResult.packageName

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = miuixSheetCardColors(),
                ) {
                    if (isTreatAsSingle) {
                        // --- Single Base (possibly with Splits) - Use MiuixCheckboxWidget inside Card ---
                        // We prefer the Base entity for display, fallback to the first item if no base found (rare)
                        val displayItem = baseEntities.firstOrNull() ?: itemsInGroup.first()
                        val app = displayItem.app
                        val versionText = (app as? AppEntity.BaseEntity)?.let {
                            stringResource(R.string.installer_version, it.versionName, it.versionCode)
                        } ?: (app as? AppEntity.ModuleEntity)?.let {
                            stringResource(R.string.installer_version_code_label) + it.versionCode
                        } ?: ""

                        MiuixCheckboxWidget(
                            title = appLabel,
                            description = "${packageResult.packageName}\n$versionText",
                            checked = displayItem.selected,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    InstallerViewAction.TogglePackageSelection(
                                        packageName = packageResult.packageName,
                                        entity = displayItem,
                                    ),
                                )
                            },
                        )
                    } else {
                        // --- Multiple options - Use Column inside Card ---
                        BasicComponent(
                            title = appLabel,
                            summary = packageResult.packageName,
                        )
                        HorizontalDivider(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                        itemsInGroup
                            .sortedByDescending { (it.app as? AppEntity.BaseEntity)?.versionCode ?: 0 }
                            .forEach { item ->
                                val appBaseEntity = item.app as? AppEntity.BaseEntity
                                val titleText = if (appBaseEntity != null) {
                                    stringResource(
                                        R.string.installer_version,
                                        appBaseEntity.versionName,
                                        appBaseEntity.versionCode,
                                    )
                                } else {
                                    item.app.name
                                }
                                val summaryText = appBaseEntity?.data?.getSourceTop()?.toString()?.removeSuffix("/")
                                    ?.substringAfterLast('/')

                                MiuixMultiApkCheckboxWidget(
                                    title = titleText,
                                    summary = summaryText,
                                    checked = item.selected,
                                    onCheckedChange = {
                                        viewModel.dispatch(
                                            InstallerViewAction.ToggleSelection(
                                                packageName = packageResult.packageName,
                                                entity = item,
                                                isMultiSelect = false,
                                            ),
                                        )
                                    },
                                )
                            }
                    }
                }
            }
        }
        }
    } else { // Single-Package Split Mode
        val allEntities = analysisResults.firstOrNull()?.appEntities ?: emptyList()
        val baseEntities =
            allEntities.filter { it.app is AppEntity.BaseEntity || it.app is AppEntity.DexMetadataEntity }
        val splitEntities = allEntities.filter { it.app is AppEntity.SplitEntity }

        // Group splits by type
        val groupedSplits = splitEntities
            .groupBy { (it.app as AppEntity.SplitEntity).type }
            .toSortedMap(compareBy { it.ordinal }) // Sort groups by enum order

        LazyColumn(
            modifier = Modifier
                .wrapContentSize()
                .scrollEndHaptic()
                .overScrollVertical(),
            overscrollEffect = null,
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            // --- Base Application ---
            if (baseEntities.isNotEmpty()) {
                item {
                    SmallTitle(
                        stringResource(R.string.split_name_base_group_title),
                        insideMargin = PaddingValues(16.dp, 8.dp),
                    )
                }
                itemsIndexed(baseEntities, key = { _, it -> it.app.name + it.app.packageName }) { _, item ->
                    val (title, description) = when (val app = item.app) {
                        is AppEntity.BaseEntity -> {
                            val desc =
                                "${app.packageName}\n${
                                    stringResource(
                                        R.string.installer_version,
                                        app.versionName,
                                        app.versionCode,
                                    )
                                }"
                            (app.label ?: app.packageName) to desc
                        }

                        is AppEntity.DexMetadataEntity -> {
                            app.dmName to app.packageName
                        }

                        else -> item.app.name to item.app.packageName
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = miuixSheetCardColors(),
                        pressFeedbackType = PressFeedbackType.Sink,
                    ) {
                        MiuixCheckboxWidget(
                            title = title,
                            description = description,
                            checked = item.selected,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    InstallerViewAction.ToggleSelection(
                                        packageName = item.app.packageName,
                                        entity = item,
                                        isMultiSelect = true,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            // --- Grouped Splits ---
            groupedSplits.forEach { (splitType, entitiesInGroup) ->
                if (entitiesInGroup.isEmpty()) return@forEach

                item {
                    SmallTitle(
                        text = splitType.getDisplayName(),
                        insideMargin = PaddingValues(16.dp, 8.dp),
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = miuixSheetCardColors(),
                    ) {
                        Column {
                            entitiesInGroup.forEach { item ->
                                val app = item.app as AppEntity.SplitEntity
                                val title = getSplitDisplayName(
                                    type = app.type,
                                    configValue = app.configValue,
                                    fallbackName = app.splitName,
                                )
                                val description = stringResource(R.string.installer_file_name, app.name)

                                MiuixCheckboxWidget(
                                    title = title,
                                    description = description,
                                    checked = item.selected,
                                    onCheckedChange = {
                                        viewModel.dispatch(
                                            InstallerViewAction.ToggleSelection(
                                                packageName = item.app.packageName,
                                                entity = item,
                                                isMultiSelect = true,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MixedModuleZip_InitialChoice(
    analysisResults: List<PackageAnalysisResult>,
    viewModel: InstallerViewModel,
    apkChooseAll: Boolean,
    onSelectMixedModuleType: (Boolean) -> Unit,
    onSelectApk: () -> Unit,
) {
    val allSelectableEntities = analysisResults.flatMap { it.appEntities }
    val moduleSelectableEntity = allSelectableEntities.firstOrNull { it.app is AppEntity.ModuleEntity }
    val baseSelectableEntity = allSelectableEntities.firstOrNull { it.app is AppEntity.BaseEntity }

    LazyColumn(
        modifier = Modifier
            .wrapContentSize()
            .scrollEndHaptic()
            .overScrollVertical(),
        overscrollEffect = null,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = miuixSheetCardColors(),
            ) {
                if (moduleSelectableEntity != null) {
                    val moduleEntityInfo = moduleSelectableEntity.app as AppEntity.ModuleEntity
                    MiuixNavigationItemWidget(
                        title = stringResource(R.string.installer_choice_install_as_module),
                        description = stringResource(R.string.installer_module_id, moduleEntityInfo.id),
                        onClick = {
                            onSelectMixedModuleType(true)
                        },
                    )
                }

                if (baseSelectableEntity != null) {
                    MiuixNavigationItemWidget(
                        title = stringResource(R.string.installer_choice_install_as_app),
                        description = stringResource(R.string.installer_choice_install_as_app_desc),
                        onClick = {
                            if (apkChooseAll) {
                                viewModel.dispatch(InstallerViewAction.SetApkSelection(true))
                            }
                            onSelectApk()
                        },
                    )
                }
            }
        }
    }
}
