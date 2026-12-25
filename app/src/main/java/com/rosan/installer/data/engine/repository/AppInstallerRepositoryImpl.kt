// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s InstallerX Revived contributors
package com.rosan.installer.data.engine.repository

import android.content.Context
import android.content.pm.PackageInfo
import android.os.Build
import android.os.DeadObjectException
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.data.engine.executor.appinstaller.DhizukuAppInstallerRepoImpl
import com.rosan.installer.data.engine.executor.appinstaller.NoneAppInstallerRepoImpl
import com.rosan.installer.data.engine.executor.appinstaller.ProcessAppInstallerRepoImpl
import com.rosan.installer.data.engine.executor.appinstaller.ShizukuAppInstallerRepoImpl
import com.rosan.installer.data.engine.executor.appinstaller.ShizukuNonAdbAppInstallerRepoImpl
import com.rosan.installer.data.engine.executor.appinstaller.SystemAppInstallerRepoImpl
import com.rosan.installer.data.engine.policy.PlatformInstallPolicyChecker
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.model.install.InstallEntity
import com.rosan.installer.domain.engine.model.install.InstallMetadata
import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.domain.engine.model.install.InstallWriteProgress
import com.rosan.installer.domain.engine.model.install.shouldAutoDeleteSource
import com.rosan.installer.domain.engine.model.install.sourcePath
import com.rosan.installer.domain.engine.repository.AppInstallerRepository
import com.rosan.installer.domain.packageupdate.model.PendingSourceDeletion
import com.rosan.installer.domain.packageupdate.repository.SelfUpdateRecoveryRepository
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import com.rosan.installer.domain.privileged.provider.PostInstallTaskProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import timber.log.Timber

class AppInstallerRepositoryImpl(
    private val context: Context,
    private val reflect: ReflectionProvider,
    private val appSettingsRepo: AppSettingsRepository,
    private val deviceCapabilityProvider: DeviceCapabilityProvider,
    private val postInstallTaskProvider: PostInstallTaskProvider,
    private val platformInstallPolicyChecker: PlatformInstallPolicyChecker,
    private val selfUpdateRecoveryRepository: SelfUpdateRecoveryRepository,
) : AppInstallerRepository {
    override suspend fun resolveInstallerPackageName(config: ConfigModel): String? = executeWithRepo(config, resolveInstallRepo(config)) { repo ->
        repo.resolveInstallerPackageName(config)
    }

    override suspend fun doInstallWork(
        config: ConfigModel,
        entities: List<InstallEntity>,
        metadata: InstallMetadata,
        respectPlatformInstallPolicy: Boolean,
        blacklist: List<String>,
        sharedUserIdBlacklist: List<String>,
        sharedUserIdExemption: List<String>,
        onProgress: suspend (InstallWriteProgress) -> Unit,
        onPhaseChanged: suspend (InstallPhase) -> Unit,
    ) = executeWithRepo(config, resolveInstallRepo(config)) { repo ->
        persistSelfUpdatePostInstallState(config, entities, metadata)

        val requestedRespectPlatformInstallPolicy =
            AppConfig.isRespectPlatformInstallPolicyAvailable &&
                (
                    respectPlatformInstallPolicy ||
                        appSettingsRepo.getBoolean(BooleanSetting.LabRespectPlatformInstallPolicy).first()
                    )
        val canCheckPlatformInstallPolicy = canCheckPlatformInstallPolicy(config)
        val effectiveRespectPlatformInstallPolicy =
            requestedRespectPlatformInstallPolicy && canCheckPlatformInstallPolicy
        Timber.tag(TAG).d(
            "doInstallWork: respectPlatformPolicy=%s, requestedByCaller=%s, requestedEffective=%s, authorizer=%s, source=%s, sourceUid=%s, confidence=%s",
            effectiveRespectPlatformInstallPolicy,
            respectPlatformInstallPolicy,
            requestedRespectPlatformInstallPolicy,
            config.authorizer,
            config.initiatorPackageName,
            config.installSourceUid,
            config.installSourceConfidence,
        )
        if (requestedRespectPlatformInstallPolicy) {
            if (canCheckPlatformInstallPolicy) {
                Timber.tag(TAG).d("Running platform install policy checker.")
                platformInstallPolicyChecker.check(config)
            } else {
                Timber.tag(TAG).d(
                    "Skipping platform policy checker: authorizer=%s, isSystemApp=%s",
                    config.authorizer,
                    deviceCapabilityProvider.isSystemApp,
                )
            }
        }
        repo.doInstallWork(
            config,
            entities,
            metadata,
            effectiveRespectPlatformInstallPolicy,
            blacklist,
            sharedUserIdBlacklist,
            sharedUserIdExemption,
            onProgress,
            onPhaseChanged,
        )
    }

    private suspend fun persistSelfUpdatePostInstallState(
        config: ConfigModel,
        entities: List<InstallEntity>,
        metadata: InstallMetadata,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) return
        if (entities.firstOrNull()?.packageName != context.packageName) return
        val sessionId = metadata.operationSessionKey ?: return

        val shouldDelete = config.shouldAutoDeleteSource(entities.firstOrNull()?.sourceType)
        val deletePaths = if (shouldDelete) {
            // This is the normal post-install delete input. Keep only absolute filesystem paths;
            // Android 17 recovery must not persist a transient content URI or a URI grant.
            entities.sourcePath()
                .filter { File(it).isAbsolute }
                .distinct()
        } else {
            emptyList()
        }
        val sourceDeletion = deletePaths.takeIf { it.isNotEmpty() }?.let { paths ->
            PendingSourceDeletion(
                paths = paths,
                authorizer = config.authorizer,
                customizeAuthorizer = config.customizeAuthorizer,
            )
        }

        try {
            selfUpdateRecoveryRepository.updatePostInstallState(
                sessionId = sessionId,
                sourceDeletion = sourceDeletion,
                historyAuthorizer = config.authorizer,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Failure to persist optional recovery tasks must not prevent the package update itself.
            Timber.w(error, "Failed to persist Android 17 self-update post-install state.")
        }
    }

    private fun canCheckPlatformInstallPolicy(config: ConfigModel): Boolean = when (config.authorizer) {
        Authorizer.Root,
        Authorizer.Shizuku,
        Authorizer.Customize,
        -> true

        Authorizer.None -> deviceCapabilityProvider.isSystemApp

        Authorizer.Dhizuku,
        Authorizer.Global,
        -> false
    }

    private companion object {
        const val TAG = "AppInstallerRepository"
    }

    override suspend fun getUninstallPackageInfo(config: ConfigModel, packageName: String, userId: Int, flags: Long): PackageInfo = executeWithRepo(config) { repo ->
        repo.getUninstallPackageInfo(config, packageName, userId, flags)
    }

    override suspend fun doUninstallWork(config: ConfigModel, packageName: String, userId: Int) = executeWithRepo(config) { repo ->
        repo.doUninstallWork(config, packageName, userId)
    }

    override suspend fun approveSession(config: ConfigModel, sessionId: Int, granted: Boolean) = executeWithRepo(config, resolveSessionApprovalRepo(config)) { repo ->
        repo.approveSession(config, sessionId, granted)
    }

    /**
     * Execute an action with the InstallerRepo based on the provided
     */
    private suspend fun <T> executeWithRepo(
        config: ConfigModel,
        repo: AppInstallerRepository = resolveRepo(config),
        action: suspend (AppInstallerRepository) -> T,
    ): T {
        try {
            return action(repo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            throw when (repo) {
                is ShizukuAppInstallerRepoImpl if e.isAuthorizerConnectionLost() ->
                    PrivilegedException(
                        errorType = PrivilegedErrorType.SHIZUKU_NOT_WORK,
                        message = "Shizuku service connection lost during operation.",
                        cause = e,
                    )

                is DhizukuAppInstallerRepoImpl if e.isAuthorizerConnectionLost() ->
                    PrivilegedException(
                        errorType = PrivilegedErrorType.DHIZUKU_NOT_WORK,
                        message = "Dhizuku service connection lost during operation.",
                        cause = e,
                    )

                is ProcessAppInstallerRepoImpl if e is IllegalStateException && e.message?.contains("Failed to initialize AppProcess for Hook Mode") == true ->
                    PrivilegedException(
                        errorType = if (config.authorizer == Authorizer.Root) {
                            PrivilegedErrorType.ROOT_NOT_WORK
                        } else {
                            PrivilegedErrorType.APP_PROCESS_NOT_WORK
                        },
                        message = "AppProcess hook initialization failed during operation.",
                        cause = e,
                    )

                else -> e
            }
        }
    }

    private fun resolveSessionApprovalRepo(config: ConfigModel): AppInstallerRepository {
        if (!deviceCapabilityProvider.isSystemApp) return resolveRepo(config)

        Timber.tag(TAG).d(
            "Using the system app Binder path for session approval; configured authorizer=%s",
            config.authorizer,
        )
        return createSystemAppRepo()
    }

    private fun createSystemAppRepo() = SystemAppInstallerRepoImpl(
        context,
        reflect,
        deviceCapabilityProvider,
        postInstallTaskProvider,
        appSettingsRepo,
    )

    // Keep the experiment scoped to installation; uninstall and external approvals use resolveRepo.
    private suspend fun resolveInstallRepo(config: ConfigModel): AppInstallerRepository = if (config.authorizer == Authorizer.Shizuku &&
        appSettingsRepo.getBoolean(BooleanSetting.LabShizukuNonAdbInstall, false).first()
    ) {
        ShizukuNonAdbAppInstallerRepoImpl(context, reflect, deviceCapabilityProvider, postInstallTaskProvider, appSettingsRepo)
    } else {
        resolveRepo(config)
    }

    private fun resolveRepo(config: ConfigModel) = when (config.authorizer) {
        Authorizer.Shizuku -> ShizukuAppInstallerRepoImpl(context, reflect, deviceCapabilityProvider, postInstallTaskProvider, appSettingsRepo)

        Authorizer.Dhizuku -> DhizukuAppInstallerRepoImpl(context, reflect, deviceCapabilityProvider, postInstallTaskProvider, appSettingsRepo)

        Authorizer.None -> {
            if (deviceCapabilityProvider.isSystemApp) {
                createSystemAppRepo()
            } else {
                NoneAppInstallerRepoImpl(context, reflect, postInstallTaskProvider)
            }
        }

        else -> ProcessAppInstallerRepoImpl(context, reflect, deviceCapabilityProvider, postInstallTaskProvider, appSettingsRepo)
    }
}

/**
 * Whether Shizuku or Dhizuku died while a wrapped binder was in use.
 *
 * A call in flight fails with [DeadObjectException], which both wrappers rethrow as a
 * [RuntimeException]. Later calls find no binder. Dhizuku can also answer before its own
 * process has finished starting, which surfaces as the Koin message.
 */
internal fun RuntimeException.isAuthorizerConnectionLost(): Boolean = cause is DeadObjectException ||
    (
        this is IllegalStateException &&
            (
                message?.contains("binder haven't been received") == true ||
                    message?.contains("KoinApplication has not been started") == true
                )
        )
