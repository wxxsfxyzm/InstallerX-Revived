// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.engine.provider.InstalledAppInfoProvider
import com.rosan.installer.domain.engine.repository.AppInstallerRepository
import com.rosan.installer.domain.history.model.InstallMethod
import com.rosan.installer.domain.history.model.OperationHistoryModel
import com.rosan.installer.domain.history.model.OperationStatus
import com.rosan.installer.domain.history.model.OperationType
import com.rosan.installer.domain.history.model.VersionChange
import com.rosan.installer.domain.history.usecase.RecordOperationHistoryUseCase
import com.rosan.installer.domain.history.usecase.historyErrorSummary
import com.rosan.installer.domain.history.usecase.historyErrorType
import com.rosan.installer.domain.settings.model.config.ConfigModel
import timber.log.Timber

/**
 * UseCase for executing the uninstallation of a package.
 */
class ProcessUninstallUseCase(
    private val appInstaller: AppInstallerRepository,
    private val installedAppInfoProvider: InstalledAppInfoProvider,
    private val recordOperationHistory: RecordOperationHistoryUseCase,
    private val getSmartAuthorizerCandidates: GetSmartAuthorizerCandidatesUseCase,
) {
    /**
     * Executes the uninstallation work.
     *
     * With smart authorization on, an unavailable authorizer falls back to the next candidate.
     * A rejection from the system is reported without trying other authorizers.
     */
    suspend operator fun invoke(config: ConfigModel, packageName: String, userId: Int) {
        val installed = installedAppInfoProvider.getByPackageName(packageName)
        var actualConfig = config
        val result = runCatching {
            withAuthorizerFallback(config, getSmartAuthorizerCandidates(config)) { attemptConfig ->
                actualConfig = attemptConfig
                appInstaller.doUninstallWork(attemptConfig, packageName, userId)
            }
        }

        runCatching {
            recordOperationHistory(
                OperationHistoryModel(
                    operationType = OperationType.UNINSTALL,
                    status = if (result.isSuccess) OperationStatus.SUCCESS else OperationStatus.FAILED,
                    packageName = packageName,
                    appLabel = installed?.label,
                    isFreshInstall = null,
                    versionChange = VersionChange.UNKNOWN,
                    oldVersionName = installed?.versionName,
                    oldVersionCode = installed?.versionCode,
                    newVersionName = null,
                    newVersionCode = null,
                    initiatorPackageName = config.initiatorPackageName,
                    installMethod = InstallMethod.PACKAGE_MANAGER,
                    authorizer = actualConfig.authorizer,
                    installMode = config.installMode,
                    errorSummary = result.exceptionOrNull()?.historyErrorSummary(),
                    errorType = result.exceptionOrNull()?.historyErrorType(),
                ),
            )
        }.onFailure { e ->
            Timber.e(e, "Failed to record uninstall history for $packageName")
        }

        result.onFailure { throw it }
    }
}
