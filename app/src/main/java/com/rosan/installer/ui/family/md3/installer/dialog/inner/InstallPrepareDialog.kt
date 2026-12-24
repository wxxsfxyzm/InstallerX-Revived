// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.core.device.model.Manufacturer
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.sortedBest
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.usecase.AnalyzeInstallStateUseCase
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.installer.components.WarningTextBlock
import com.rosan.installer.ui.family.md3.installer.components.failedIcon
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.feature.installer.mapper.InstallNoticeResources
import com.rosan.installer.ui.feature.installer.mapper.InstallStateUiMapper
import com.rosan.installer.ui.md3.widgets.chip.Chip
import com.rosan.installer.ui.md3.widgets.chip.InstallInfoChipGroup
import com.rosan.installer.util.pm.dangerousPermissions
import org.koin.compose.koinInject

@Composable
private fun installPrepareEmptyDialog(viewModel: InstallerViewModel) = DialogParams(
    icon = DialogInnerParams(
        DialogParamsType.IconError.id,
        failedIcon,
    ),
    title = DialogInnerParams(
        DialogParamsType.InstallerPrepare.id,
    ) {
        Text(stringResource(R.string.installer_prepare_install))
    },
    text = DialogInnerParams(
        DialogParamsType.InstallerPrepareEmpty.id,
    ) {
        Text(stringResource(R.string.installer_prepare_install_empty))
    },
    buttons = dialogButtons(
        DialogParamsType.ButtonsCancel.id,
    ) {
        listOf(
            DialogButton(stringResource(R.string.previous)) {
                viewModel.dispatch(InstallerViewAction.InstallChoice)
            },
            DialogButton(stringResource(R.string.cancel)) {
                viewModel.dispatch(InstallerViewAction.Close)
            },
        )
    },
)

@Composable
private fun installPrepareTooManyDialog(viewModel: InstallerViewModel) = DialogParams(
    icon = DialogInnerParams(
        DialogParamsType.IconError.id,
        failedIcon,
    ),
    title = DialogInnerParams(
        DialogParamsType.InstallerPrepare.id,
    ) {
        Text(stringResource(R.string.installer_prepare_install))
    },
    text = DialogInnerParams(
        DialogParamsType.InstallerPrepareTooMany.id,
    ) {
        Text(stringResource(R.string.installer_prepare_install_too_many))
    },
    buttons = dialogButtons(
        DialogParamsType.ButtonsCancel.id,
    ) {
        listOf(
            DialogButton(stringResource(R.string.previous)) {
                viewModel.dispatch(InstallerViewAction.InstallChoice)
            },
            DialogButton(stringResource(R.string.cancel)) {
                viewModel.dispatch(InstallerViewAction.Close)
            },
        )
    },
)

@Composable
fun installPrepareDialog(viewModel: InstallerViewModel): DialogParams {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val config = uiState.config
    val currentPackageName = uiState.currentPackageName
    val currentPackage = uiState.analysisResults.find { it.packageName == currentPackageName }
    val settings = uiState.viewSettings

    // If there is no specific package to prepare, show an empty/error dialog.
    if (currentPackage == null) {
        return if (uiState.analysisResults.size > 1) {
            installPrepareTooManyDialog(viewModel)
        } else {
            installPrepareEmptyDialog(viewModel)
        }
    }

    val allAvailableApps = currentPackage.appEntities.map { it.app }

    val selectedEntities = currentPackage.appEntities.filter { it.selected }.map { it.app }
    if (selectedEntities.isEmpty()) return installPrepareEmptyDialog(viewModel)

    val effectivePrimaryEntity = selectedEntities.filterIsInstance<AppEntity.BaseEntity>().firstOrNull()
        ?: selectedEntities.filterIsInstance<AppEntity.ModuleEntity>().firstOrNull()
        ?: selectedEntities.filterIsInstance<AppEntity.SplitEntity>().firstOrNull()
        ?: selectedEntities.firstOrNull()
        ?: allAvailableApps.sortedBest().firstOrNull()
    val primaryEntity = effectivePrimaryEntity ?: return installPrepareEmptyDialog(viewModel)

    val entityToInstall = selectedEntities.filterIsInstance<AppEntity.BaseEntity>().firstOrNull()
    val containerType = primaryEntity.sourceType
    val preInstallAppInfo = currentPackage.installedAppInfo // Get pre-install info from the new model

    val isPureSplit = primaryEntity is AppEntity.SplitEntity
    val isBundleSplitUpdate = primaryEntity is AppEntity.BaseEntity &&
        entityToInstall == null &&
        selectedEntities.isNotEmpty()

    val isSplitUpdateMode = (isBundleSplitUpdate || isPureSplit) && preInstallAppInfo != null

    var showChips by remember(settings.expandTemporarySettingsByDefault) {
        mutableStateOf(settings.expandTemporarySettingsByDefault)
    }
    // Call InstallInfoDialog for base structure
    val baseParams = installInfoDialog(
        viewModel = viewModel,
        onTitleExtraClick = { showChips = !showChips },
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    val tagDowngrade = stringResource(R.string.tag_downgrade)
    val downgradeWarning = stringResource(R.string.installer_prepare_type_downgrade)
    val tagSignature = stringResource(R.string.tag_signature)
    val tagSignatureMatch = stringResource(R.string.tag_signature_match)
    val tagSignatureRotation = stringResource(R.string.tag_signature_rotation)
    val tagSignatureRotationUnconfirmed = stringResource(R.string.tag_signature_rotation_unconfirmed)
    val tagAospSignature = stringResource(R.string.tag_aosp_signature)
    val textAospSignature = stringResource(R.string.installer_prepare_aosp_signature)
    val sigNewInstall = stringResource(R.string.installer_prepare_signature_new_install)
    val sigMatch = stringResource(R.string.installer_prepare_signature_match)
    val sigRotationCompatible = stringResource(R.string.installer_prepare_signature_rotation_compatible)
    val sigCandidateRotationUnconfirmed =
        stringResource(R.string.installer_prepare_signature_candidate_rotation_unconfirmed)
    val sigMismatchWarning = stringResource(R.string.installer_prepare_signature_mismatch)
    val sigUnknownWarning = stringResource(R.string.installer_prepare_signature_unknown)
    val sigAnalysisIssue = stringResource(R.string.installer_prepare_signature_analysis_issue)
    val sigSigningBlockNotInstalled =
        stringResource(R.string.installer_prepare_signature_signing_block_not_installed)
    val sigSigningBlockMatch = stringResource(R.string.installer_prepare_signature_signing_block_match)
    val sigSigningBlockUnknown = stringResource(R.string.installer_prepare_signature_signing_block_unknown)
    val labelPendingSignature = stringResource(R.string.installer_signature_pending_package)
    val labelInstalledSignature = stringResource(R.string.installer_signature_installed_package)
    val labelSignatureAnalysisIssues = stringResource(R.string.installer_signature_analysis_issues)
    val labelSignatureVerificationFailedFiles = stringResource(R.string.installer_signature_verification_failed_files)
    val labelSignatureSplitMismatchFiles = stringResource(R.string.installer_signature_split_mismatch_files)
    val labelSignatureDuplicateSplitNames = stringResource(R.string.installer_signature_duplicate_split_names)
    val labelSignatureSchemes = stringResource(R.string.installer_signature_schemes)
    val labelSignatureDeclaredSchemes = stringResource(R.string.installer_signature_declared_schemes)
    val labelSignatureCertificate = stringResource(R.string.installer_signature_certificate)
    val labelSignatureCurrentCertificate = stringResource(R.string.installer_signature_current_certificate)
    val labelSignatureCertificateLineage = stringResource(R.string.installer_signature_certificate_lineage)
    val labelSignatureLineageCertificate = stringResource(R.string.installer_signature_lineage_certificate)
    val labelSignatureCurrentMarker = stringResource(R.string.installer_signature_current_marker)
    val labelSignatureSha256 = stringResource(R.string.installer_signature_sha256)
    val labelSignatureSourceStampSha256 = stringResource(R.string.installer_signature_source_stamp_sha256)
    val labelSignatureSourceStamp = stringResource(R.string.installer_signature_source_stamp)
    val labelSignatureSourceStampStatus = stringResource(R.string.installer_signature_source_stamp_status)
    val textSourceStampUnverified = stringResource(R.string.installer_signature_source_stamp_unverified)
    val textSourceStampVerified = stringResource(R.string.installer_signature_source_stamp_verified)
    val textSourceStampFailed = stringResource(R.string.installer_signature_source_stamp_failed)
    val textSourceStampCertificateMismatch = stringResource(R.string.installer_signature_source_stamp_certificate_mismatch)
    val textSourceStampVerificationError = stringResource(R.string.installer_signature_source_stamp_verification_error)
    val labelSignatureSourceStampTimestamp = stringResource(R.string.installer_signature_source_stamp_timestamp)
    val labelSignatureSourceStampCertificate = stringResource(R.string.installer_signature_source_stamp_certificate)
    val labelSignatureSourceStampLineage = stringResource(R.string.installer_signature_source_stamp_lineage)
    val labelSignatureInformation = stringResource(R.string.installer_signature_information)
    val labelSignatureSha1 = stringResource(R.string.installer_signature_sha1)
    val labelSignatureSubject = stringResource(R.string.installer_signature_subject)
    val labelSignatureIssuer = stringResource(R.string.installer_signature_issuer)
    val labelSignatureValidFrom = stringResource(R.string.installer_signature_valid_from)
    val labelSignatureValidUntil = stringResource(R.string.installer_signature_valid_until)
    val labelSignaturePublicKeyAlgorithm = stringResource(R.string.installer_signature_public_key_algorithm)
    val labelSignatureAlgorithm = stringResource(R.string.installer_signature_algorithm)
    val labelSignatureWarnings = stringResource(R.string.installer_signature_warnings)
    val labelSignatureErrors = stringResource(R.string.installer_signature_errors)
    val labelSignatureNoCertificates = stringResource(R.string.installer_signature_no_certificates)
    val tagSdk = stringResource(R.string.tag_sdk)
    val sdkIncompatibleWarning = stringResource(R.string.installer_prepare_sdk_incompatible)
    val tagOplusOsdk = stringResource(R.string.tag_oplus_osdk)
    val oplusOsdkIncompatibleWarning = stringResource(R.string.installer_prepare_oplus_osdk_incompatible)
    val tagArch32 = stringResource(R.string.tag_arch_32)
    val textArch32 = stringResource(R.string.installer_prepare_arch_32_notice)
    val tagEmulated = stringResource(R.string.tag_arch_emulated)
    val textArchMismatch = stringResource(R.string.installer_prepare_arch_mismatch_notice)
    val tagArchUniversal = stringResource(R.string.tag_arch_universal)
    val tagArchNone = stringResource(R.string.tag_arch_none)
    val textArchInfo = stringResource(R.string.installer_prepare_arch_info)
    val textArchNone = stringResource(R.string.installer_prepare_arch_none_notice)
    val textArchChanged = stringResource(R.string.installer_prepare_arch_changed_notice)
    val tagPermissionsAdded = stringResource(R.string.tag_permissions_added)
    val tagPermissionsRemoved = stringResource(R.string.tag_permissions_removed)
    val tagPermissionsChanged = stringResource(R.string.tag_permissions_changed)
    val tagPermissionAdded = stringResource(R.string.tag_permission_added)
    val tagPermissionRemoved = stringResource(R.string.tag_permission_removed)
    val tagPermissionChanged = stringResource(R.string.tag_permission_changed)
    val tagPermissionsChangedOneRemoved = stringResource(R.string.tag_permissions_changed_one_removed)
    val tagPermissionChangedManyRemoved = stringResource(R.string.tag_permission_changed_many_removed)
    val textPermissionsAdded = stringResource(R.string.installer_prepare_permissions_added)
    val textPermissionsRemoved = stringResource(R.string.installer_prepare_permissions_removed)
    val textPermissionDangerous = stringResource(R.string.installer_prepare_permission_dangerous)
    val tagIdentical = stringResource(R.string.tag_identical)
    val textIdentical = stringResource(R.string.installer_prepare_identical_notice)
    val tagXposed = stringResource(R.string.tag_xposed)
    val labelXposedMinApi = stringResource(R.string.installer_xposed_min_api)
    val labelXposedTargetApi = stringResource(R.string.installer_xposed_target_api)

    val labelSignatureHybridClassical = stringResource(R.string.installer_signature_hybrid_classical)
    val labelSignatureHybridPqc = stringResource(R.string.installer_signature_hybrid_pqc)

    val installResources = remember(primaryColor, errorColor, tertiaryColor, tagAospSignature, textAospSignature) {
        InstallNoticeResources(
            tagDowngrade = tagDowngrade,
            textDowngrade = downgradeWarning,
            tagSignature = tagSignature,
            tagSignatureMatch = tagSignatureMatch,
            tagSignatureRotation = tagSignatureRotation,
            tagSignatureRotationUnconfirmed = tagSignatureRotationUnconfirmed,
            tagAospSignature = tagAospSignature,
            textAospSignature = textAospSignature,
            textSigNewInstall = sigNewInstall,
            textSigMatch = sigMatch,
            textSigRotationCompatible = sigRotationCompatible,
            textSigCandidateRotationUnconfirmed = sigCandidateRotationUnconfirmed,
            textSigMismatch = sigMismatchWarning,
            textSigUnknown = sigUnknownWarning,
            textSigAnalysisIssue = sigAnalysisIssue,
            textSigSigningBlockNotInstalled = sigSigningBlockNotInstalled,
            textSigSigningBlockMatch = sigSigningBlockMatch,
            textSigSigningBlockUnknown = sigSigningBlockUnknown,
            labelPendingSignature = labelPendingSignature,
            labelInstalledSignature = labelInstalledSignature,
            labelSignatureAnalysisIssues = labelSignatureAnalysisIssues,
            labelSignatureVerificationFailedFiles = labelSignatureVerificationFailedFiles,
            labelSignatureSplitMismatchFiles = labelSignatureSplitMismatchFiles,
            labelSignatureDuplicateSplitNames = labelSignatureDuplicateSplitNames,
            labelSignatureSchemes = labelSignatureSchemes,
            labelSignatureDeclaredSchemes = labelSignatureDeclaredSchemes,
            labelSignatureCertificate = labelSignatureCertificate,
            labelSignatureCurrentCertificate = labelSignatureCurrentCertificate,
            labelSignatureCertificateLineage = labelSignatureCertificateLineage,
            labelSignatureLineageCertificate = labelSignatureLineageCertificate,
            labelSignatureCurrentMarker = labelSignatureCurrentMarker,
            labelSignatureHybridClassical = labelSignatureHybridClassical,
            labelSignatureHybridPqc = labelSignatureHybridPqc,
            labelSignatureSha256 = labelSignatureSha256,
            labelSignatureSourceStampSha256 = labelSignatureSourceStampSha256,
            labelSignatureSourceStamp = labelSignatureSourceStamp,
            labelSignatureSourceStampStatus = labelSignatureSourceStampStatus,
            textSourceStampUnverified = textSourceStampUnverified,
            textSourceStampVerified = textSourceStampVerified,
            textSourceStampFailed = textSourceStampFailed,
            textSourceStampCertificateMismatch = textSourceStampCertificateMismatch,
            textSourceStampVerificationError = textSourceStampVerificationError,
            labelSignatureSourceStampTimestamp = labelSignatureSourceStampTimestamp,
            labelSignatureSourceStampCertificate = labelSignatureSourceStampCertificate,
            labelSignatureSourceStampLineage = labelSignatureSourceStampLineage,
            labelSignatureInformation = labelSignatureInformation,
            labelSignatureSha1 = labelSignatureSha1,
            labelSignatureSubject = labelSignatureSubject,
            labelSignatureIssuer = labelSignatureIssuer,
            labelSignatureValidFrom = labelSignatureValidFrom,
            labelSignatureValidUntil = labelSignatureValidUntil,
            labelSignaturePublicKeyAlgorithm = labelSignaturePublicKeyAlgorithm,
            labelSignatureAlgorithm = labelSignatureAlgorithm,
            labelSignatureWarnings = labelSignatureWarnings,
            labelSignatureErrors = labelSignatureErrors,
            labelSignatureNoCertificates = labelSignatureNoCertificates,
            tagSdk = tagSdk,
            textSdkIncompatible = sdkIncompatibleWarning,
            tagOplusOsdk = tagOplusOsdk,
            textOplusOsdkIncompatible = oplusOsdkIncompatibleWarning,
            tagArch32 = tagArch32,
            textArch32 = textArch32,
            tagEmulated = tagEmulated,
            textArchMismatchFormat = textArchMismatch,
            tagArchUniversal = tagArchUniversal,
            tagArchNone = tagArchNone,
            textArchInfoFormat = textArchInfo,
            textArchNone = textArchNone,
            textArchChangedFormat = textArchChanged,
            tagPermissionsAddedFormat = tagPermissionsAdded,
            tagPermissionsRemovedFormat = tagPermissionsRemoved,
            tagPermissionsChangedFormat = tagPermissionsChanged,
            tagPermissionAddedFormat = tagPermissionAdded,
            tagPermissionRemovedFormat = tagPermissionRemoved,
            tagPermissionChangedFormat = tagPermissionChanged,
            tagPermissionsChangedOneRemovedFormat = tagPermissionsChangedOneRemoved,
            tagPermissionChangedManyRemovedFormat = tagPermissionChangedManyRemoved,
            textPermissionsAdded = textPermissionsAdded,
            textPermissionsRemoved = textPermissionsRemoved,
            textPermissionDangerous = textPermissionDangerous,
            tagIdentical = tagIdentical,
            textIdentical = textIdentical,
            tagXposed = tagXposed,
            labelXposedMinApi = labelXposedMinApi,
            labelXposedTargetApi = labelXposedTargetApi,
            errorColor = errorColor,
            tertiaryColor = tertiaryColor,
            primaryColor = primaryColor,
        )
    }

    // Inject the pure domain use case
    val analyzeInstallStateUseCase = koinInject<AnalyzeInstallStateUseCase>()
    val deviceCapabilityProvider = koinInject<DeviceCapabilityProvider>()
    val checkOplusOsdk = settings.showOPPOSpecial &&
        (
            DeviceConfig.currentManufacturer == Manufacturer.OPPO ||
                DeviceConfig.currentManufacturer == Manufacturer.ONEPLUS
            )
    val deviceOplusOsdkVersion = if (checkOplusOsdk) deviceCapabilityProvider.oplusOSdkVersion else null

    // Instantiate the UI mapper with the required Compose resources
    val installStateUiMapper = remember(installResources) {
        InstallStateUiMapper(installResources)
    }

    // Execute domain logic and map to UI state within the remember block
    val checkAppSignature = settings.checkAppSignature
    val dangerousPermissions = remember(context, entityToInstall?.permissions) {
        context.dangerousPermissions(entityToInstall?.permissions.orEmpty())
    }
    val installStateResult = remember(
        currentPackage,
        entityToInstall,
        isSplitUpdateMode,
        containerType,
        checkAppSignature,
        settings.showSignatureInfoOnMatch,
        settings.showSignatureDetails,
        settings.detectXposedModule,
        checkOplusOsdk,
        deviceOplusOsdkVersion,
        dangerousPermissions,
        installStateUiMapper,
    ) {
        // 1. Get pure domain state
        val domainState = analyzeInstallStateUseCase(
            currentPackage = currentPackage,
            entityToInstall = entityToInstall,
            primaryEntity = primaryEntity,
            isSplitUpdateMode = isSplitUpdateMode,
            containerType = containerType,
            systemArch = DeviceConfig.currentArchitecture,
            systemSdkInt = Build.VERSION.SDK_INT,
            checkOplusOsdk = checkOplusOsdk,
            deviceOplusOsdkVersion = deviceOplusOsdkVersion,
            checkAppSignature = checkAppSignature,
            showSignatureInfoOnMatch = settings.showSignatureInfoOnMatch,
            showSignatureDetails = settings.showSignatureDetails,
            detectXposedModule = settings.detectXposedModule,
            dangerousPermissions = dangerousPermissions,
        )

        // 2. Map to UI state
        installStateUiMapper.mapToUiState(domainState)
    }
    val notices = installStateResult.notices
    val buttonTextId = installStateResult.buttonTextId

    return baseParams.copy(
        // Subtitle is inherited from InstallInfoDialog (shows new version + package name)
        text = DialogInnerParams(
            DialogParamsType.InstallerPrepareInstall.id,
        ) {
            LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {
                item {
                    InstallInfoChipGroup(
                        confirmLabel = stringResource(R.string.confirm),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        notices = notices,
                    )
                }
                item {
                    AnimatedVisibility(
                        visible = (primaryEntity is AppEntity.ModuleEntity) &&
                            primaryEntity.description.isNotBlank() &&
                            config.displaySdk,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = (primaryEntity as AppEntity.ModuleEntity).description,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
                item {
                    AnimatedVisibility(
                        visible = showChips,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Chip(
                                selected = config.autoDelete, // Read directly from config
                                onClick = {
                                    // Update via ViewModel
                                    viewModel.updateConfig { it.copy(autoDelete = !it.autoDelete) }
                                },
                                label = stringResource(id = R.string.config_auto_delete),
                                icon = AppIcons.Delete,
                            )
                            Chip(
                                selected = config.displaySdk, // Read directly from config
                                onClick = {
                                    // Update via ViewModel
                                    viewModel.updateConfig { it.copy(displaySdk = !it.displaySdk) }
                                },
                                label = stringResource(id = R.string.config_display_sdk_version),
                                icon = AppIcons.Info,
                            )
                            Chip(
                                selected = config.displaySize, // Read directly from config
                                onClick = {
                                    // Update via ViewModel
                                    viewModel.updateConfig { it.copy(displaySize = !it.displaySize) }
                                },
                                label = stringResource(id = R.string.config_display_size),
                                icon = AppIcons.ShowSize,
                            )
                            if (DeviceConfig.currentManufacturer == Manufacturer.OPPO ||
                                DeviceConfig.currentManufacturer == Manufacturer.ONEPLUS
                            ) {
                                Chip(
                                    selected = settings.showOPPOSpecial, // From viewSettings
                                    onClick = {
                                        val newValue = !settings.showOPPOSpecial
                                        viewModel.dispatch(InstallerViewAction.SetTempShowOPPOSpecial(newValue))
                                    },
                                    label = stringResource(id = R.string.installer_show_oem_special),
                                    icon = AppIcons.OEMSpecial,
                                )
                            }
                        }
                    }
                }

                val isInvalidSplitInstall = currentPackage.installedAppInfo == null &&
                    entityToInstall == null &&
                    selectedEntities.any { it is AppEntity.SplitEntity }

                if (isInvalidSplitInstall) {
                    item {
                        WarningTextBlock(
                            listOf(Pair(stringResource(R.string.installer_splits_invalid_tip), MaterialTheme.colorScheme.error)),
                        )
                    }
                }
            }
        },
        buttons = dialogButtons(
            DialogParamsType.InstallerPrepareInstall.id,
        ) {
            // --- Use buildList to dynamically create buttons ---
            buildList {
                val isAPK =
                    containerType == DataType.APKS || containerType == DataType.XAPK || containerType == DataType.APKM ||
                        containerType == DataType.MIXED_MODULE_APK

                val canInstallBaseEntity = (primaryEntity as? AppEntity.BaseEntity)?.let { base ->
                    if (entityToInstall != null) {
                        // Installing Base: Check SDK
                        base.minSdk?.toIntOrNull()?.let { sdk -> sdk <= Build.VERSION.SDK_INT } ?: true
                    } else {
                        // Bundle Split Update: Allowed if installed
                        isSplitUpdateMode
                    }
                } ?: false

                val canInstallModuleEntity = (primaryEntity as? AppEntity.ModuleEntity)?.let {
                    settings.enableModuleInstall
                } ?: false

                val canInstallSplitEntity = (primaryEntity as? AppEntity.SplitEntity)?.let {
                    currentPackage.installedAppInfo != null
                } ?: false

                val canInstall = !installStateResult.isOplusOsdkIncompatible &&
                    (canInstallBaseEntity || canInstallModuleEntity || canInstallSplitEntity)

                // only when the entity is a split APK, XAPK, or APKM
                if (canInstall && settings.showExtendedMenu && isAPK) {
                    add(
                        DialogButton(stringResource(R.string.install_choice), 1f) {
                            viewModel.dispatch(InstallerViewAction.InstallChoice)
                        },
                    )
                }
                if (canInstall) {
                    add(
                        DialogButton(
                            text = stringResource(buttonTextId),
                            weight = 1f,
                            onLongClick = if (settings.longClickBackgroundInstall) {
                                {
                                    // Trigger install directly and background after auth unless installing a module
                                    viewModel.dispatch(
                                        InstallerViewAction.Install(
                                            triggerAuth = true,
                                            background = !viewModel.isInstallingModule,
                                        ),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                viewModel.dispatch(
                                    InstallerViewAction.Install(
                                        triggerAuth = true,
                                        background = settings.autoSilentInstall && !viewModel.isInstallingModule,
                                    ),
                                )
                            },
                        ),
                    )
                }
                // else if app can be installed and extended menu is shown
                if (canInstall && settings.showExtendedMenu && primaryEntity !is AppEntity.ModuleEntity) {
                    add(
                        DialogButton(stringResource(R.string.menu), 1f) {
                            viewModel.dispatch(InstallerViewAction.InstallExtendedMenu)
                        },
                    )
                }
                if (canInstall && !settings.showExtendedMenu && isAPK) {
                    add(
                        DialogButton(stringResource(R.string.install_choice), 1f) {
                            viewModel.dispatch(InstallerViewAction.InstallChoice)
                        },
                    )
                }
                // Cancel button always shown
                add(
                    DialogButton(stringResource(R.string.cancel), 1f) {
                        viewModel.dispatch(InstallerViewAction.Close)
                    },
                )
            }
            // --- BuildList END ---
        },
    )
}
