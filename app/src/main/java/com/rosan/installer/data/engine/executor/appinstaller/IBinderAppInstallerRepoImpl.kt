// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.IPackageInstaller
import android.content.pm.IPackageInstallerSession
import android.content.pm.IPackageManager
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.Session
import android.content.pm.PackageManager
import android.content.pm.PackageManagerHidden
import android.content.pm.VersionedPackage
import android.content.res.AssetFileDescriptor
import android.os.Build
import android.os.IBinder
import android.os.IInterface
import android.os.Process as AndroidProcess
import android.os.ServiceManager
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.installer.BuildConfig
import com.rosan.installer.core.bitmask.addFlag
import com.rosan.installer.core.bitmask.removeFlag
import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.core.reflection.getValue
import com.rosan.installer.data.engine.executor.PackageInstallerUtil.abiOverride
import com.rosan.installer.data.engine.executor.PackageInstallerUtil.installFlags
import com.rosan.installer.data.engine.executor.PackageManagerUtil
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.engine.model.install.InstallEntity
import com.rosan.installer.domain.engine.model.install.InstallMetadata
import com.rosan.installer.domain.engine.model.install.InstallOption
import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.domain.engine.model.install.InstallWriteProgress
import com.rosan.installer.domain.engine.model.install.shouldAutoDeleteSource
import com.rosan.installer.domain.engine.model.install.sourcePath
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.repository.AppInstallerRepository
import com.rosan.installer.domain.privileged.model.PostInstallTaskInfo
import com.rosan.installer.domain.privileged.provider.PostInstallTaskProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.config.InstallerMode
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import com.rosan.installer.framework.privileged.core.execution.authorization.requireDhizukuPermissionGranted
import com.rosan.installer.util.pm.isFreshInstallCandidate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

abstract class IBinderAppInstallerRepoImpl(
    protected val context: Context,
    protected val reflect: ReflectionProvider,
    protected val capabilityProvider: DeviceCapabilityProvider,
    protected val postInstallTaskProvider: PostInstallTaskProvider,
    private val appSettingsRepo: AppSettingsRepository,
) : AppInstallerRepository {
    private companion object {
        const val INSTALL_FLAGS_TAG = "InstallFlags"
    }

    private val taskScope = CoroutineScope(Dispatchers.IO)

    protected abstract suspend fun iBinderWrapper(iBinder: IBinder): IBinder

    protected suspend fun resolvePackageInstallerBinder(): IPackageInstaller {
        val packageManager =
            IPackageManager.Stub.asInterface(iBinderWrapper(ServiceManager.getService("package")))
        return IPackageInstaller.Stub.asInterface(iBinderWrapper(packageManager.packageInstaller.asBinder()))
    }

    override suspend fun resolveInstallerPackageName(config: ConfigModel): String = when (config.authorizer) {
        Authorizer.Dhizuku -> getDhizukuComponentName()
        Authorizer.None if (!capabilityProvider.isSystemApp) -> BuildConfig.APPLICATION_ID
        else -> config.resolveConfiguredInstallerPackageName()
    }

    private suspend fun resolvePackageInstallerCallerPackageName(config: ConfigModel): String = when (config.authorizer) {
        Authorizer.Dhizuku -> getDhizukuComponentName()
        Authorizer.None -> if (capabilityProvider.isSystemApp) context.packageName else BuildConfig.APPLICATION_ID
        else -> config.resolveConfiguredInstallerPackageName()
    }

    private fun ConfigModel.resolveConfiguredInstallerPackageName(): String = when (installerMode) {
        InstallerMode.Self -> BuildConfig.APPLICATION_ID
        InstallerMode.Initiator -> initiatorPackageName ?: BuildConfig.APPLICATION_ID
        InstallerMode.Custom -> installer ?: BuildConfig.APPLICATION_ID
    }

    protected open suspend fun getPackageInstaller(config: ConfigModel): PackageInstaller {
        val packageInstaller = resolvePackageInstallerBinder()

        // Resolve the target user ID based on config
        val finalUserId = if (config.enableCustomizeUser) config.targetUserId else AndroidProcess.myUid() / 100000

        val callerPackageName = resolvePackageInstallerCallerPackageName(config)

        return (
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                reflect.getDeclaredConstructor(
                    PackageInstaller::class.java,
                    IPackageInstaller::class.java,
                    String::class.java,
                    String::class.java,
                    Int::class.java,
                )!!.newInstance(packageInstaller, callerPackageName, null, finalUserId)
            } else {
                reflect.getDeclaredConstructor(
                    PackageInstaller::class.java,
                    IPackageInstaller::class.java,
                    String::class.java,
                    Int::class.java,
                )!!.newInstance(
                    packageInstaller,
                    callerPackageName,
                    finalUserId,
                )
            }
            ) as PackageInstaller
    }

    private suspend fun getDhizukuComponentName(): String = requireDhizukuPermissionGranted {
        Dhizuku.getOwnerPackageName()
    }

    protected open suspend fun setSessionIBinder(session: Session) {
        val iPackageInstallerSession = reflect.getValue<IInterface>(session, "mSession") ?: return
        val iBinder = iPackageInstallerSession.asBinder()
        reflect.setFieldValue(
            session,
            "mSession",
            session::class.java,
            IPackageInstallerSession.Stub.asInterface(iBinderWrapper(iBinder)),
        )
    }

    override suspend fun approveSession(config: ConfigModel, sessionId: Int, granted: Boolean) {
        val packageInstaller = resolvePackageInstallerBinder()

        try {
            Timber.d("Approving session $sessionId (granted: $granted) via Binder wrapper")

            packageInstaller.setPermissionsResult(sessionId, granted)
        } catch (e: Exception) {
            Timber.e(e, "Failed to approve session via Binder")

            if (!granted) {
                try {
                    packageInstaller.abandonSession(sessionId)
                    Timber.d("Fallback: Session $sessionId abandoned.")
                } catch (_: Exception) {
                }
            }
            throw e
        }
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
    ) {
        val enableAbiOverride = appSettingsRepo.getBoolean(BooleanSetting.LabEnableAbiOverride).first()
        val tryDifferentArchitecture = enableAbiOverride &&
            appSettingsRepo.getBoolean(BooleanSetting.LabTryDifferentArchitecture).first()
        onPhaseChanged(InstallPhase.WRITING)
        val totalBytes = InstallProgressWriter.totalBytesOrNull(entities.map { it.data.getSize() })
        val progressWriter = totalBytes?.let {
            InstallProgressWriter(totalBytes = it, onProgress = onProgress)
        }
        progressWriter?.start()
        val result = runCatching {
            entities.groupBy { it.packageName }.forEach { (packageName, entities) ->
                doInnerWork(
                    config,
                    entities,
                    metadata,
                    respectPlatformInstallPolicy,
                    enableAbiOverride,
                    tryDifferentArchitecture,
                    packageName,
                    blacklist,
                    sharedUserIdBlacklist,
                    sharedUserIdExemption,
                    progressWriter,
                    onPhaseChanged,
                )
            }
        }
        doFinishWork(config, entities, result)
        result.onFailure {
            throw it
        }
    }

    override suspend fun getUninstallPackageInfo(config: ConfigModel, packageName: String, userId: Int, flags: Long): PackageInfo {
        require(userId >= 0) { "Invalid uninstall user: $userId" }
        val pm = IPackageManager.Stub.asInterface(iBinderWrapper(ServiceManager.getService("package")))
        return (
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, flags, userId)
            } else {
                pm.getPackageInfo(packageName, flags.toInt(), userId)
            }
            ) ?: throw PackageManager.NameNotFoundException(packageName)
    }

    @SuppressLint("MissingPermission")
    override suspend fun doUninstallWork(config: ConfigModel, packageName: String, userId: Int) {
        val packageInstaller = resolvePackageInstallerBinder()

        // Prepare parameters for the direct AIDL call.
        val receiver = LocalIntentReceiver(reflect)
        val flags = config.uninstallFlags
        val versionedPackage = VersionedPackage(packageName, PackageManager.VERSION_CODE_HIGHEST)
        val callerPackageName = when (config.authorizer) {
            Authorizer.Dhizuku -> getDhizukuComponentName()
            else -> context.packageName
        }

        require(userId >= 0) { "Invalid uninstall user: $userId" }
        Timber.d("Directly calling IPackageInstaller.uninstall with flags: $flags, userId: $userId")

        // Directly call the method from the stub interface.
        packageInstaller.uninstall(
            versionedPackage,
            callerPackageName,
            flags,
            receiver.getIntentSender(),
            userId,
        )

        // The result verification logic remains the same.
        PackageManagerUtil.uninstallResultVerify(context, receiver)
    }

    private suspend fun doInnerWork(
        config: ConfigModel,
        entities: List<InstallEntity>,
        metadata: InstallMetadata,
        respectPlatformInstallPolicy: Boolean,
        enableAbiOverride: Boolean,
        tryDifferentArchitecture: Boolean,
        packageName: String,
        managedBlacklistPackages: List<String>,
        sharedUserIdBlacklist: List<String>,
        sharedUserIdExemption: List<String>,
        progressWriter: InstallProgressWriter?,
        onPhaseChanged: suspend (InstallPhase) -> Unit,
    ) {
        if (!config.bypassBlacklistInstallSetByUser) {
            // Blacklisted package names
            if (managedBlacklistPackages.contains(packageName)) {
                Timber.w("Installation blocked for $packageName because it is in the blacklist.")
                throw InstallException(
                    InstallErrorType.BLACKLISTED_PACKAGE,
                    "Installation blocked for $packageName because it is in the blacklist.",
                )
            }

            // Blacklisted SharedUserID
            // Simply take the first entity's sharedUserId because they are all the same.
            val sharedUid = entities.firstOrNull()?.sharedUserId

            if (sharedUid != null) {
                if (sharedUserIdBlacklist.contains(sharedUid) && !sharedUserIdExemption.contains(packageName)) {
                    Timber.w("Installation blocked for $packageName because its sharedUserId '$sharedUid' is blacklisted.")
                    throw InstallException(
                        InstallErrorType.BLACKLISTED_PACKAGE,
                        "Installation blocked for $packageName because its sharedUserId '$sharedUid' is blacklisted.",
                    )
                }
            }
        }

        if (entities.isEmpty()) return
        val packageInstaller = getPackageInstaller(config)
        var session: Session? = null
        var platformSessionId: Int? = null
        try {
            val createdSession = createSession(
                config,
                entities,
                metadata,
                respectPlatformInstallPolicy,
                enableAbiOverride,
                tryDifferentArchitecture,
                packageInstaller,
                packageName,
            )
            session = createdSession.second
            platformSessionId = createdSession.first
            metadata.onPlatformSessionActiveChanged(createdSession.first, true)
            installIts(entities, session, progressWriter)
            Timber.d("Session ${createdSession.first}: all entries written for $packageName")
            onPhaseChanged(InstallPhase.INSTALLING)
            commit(config, createdSession.first, session)
        } catch (e: Exception) {
            // Cleanup must not hide why the installation failed.
            session?.runCatching { abandon() }?.onFailure(e::addSuppressed)
            throw e
        } finally {
            val _ = session?.runCatching { close() }
            platformSessionId?.let { sessionId ->
                metadata.onPlatformSessionActiveChanged(sessionId, false)
            }
        }
    }

    private suspend fun createSession(
        config: ConfigModel,
        entities: List<InstallEntity>,
        metadata: InstallMetadata,
        respectPlatformInstallPolicy: Boolean,
        enableAbiOverride: Boolean,
        tryDifferentArchitecture: Boolean,
        packageInstaller: PackageInstaller,
        packageName: String,
    ): Pair<Int, Session> {
        val pm = context.packageManager
        val sourceType = entities.first().sourceType
        val params = if (sourceType == DataType.MULTI_APK_ZIP || sourceType == DataType.MULTI_APK) {
            PackageInstaller.SessionParams(
                // Always use full mode when apk is definite
                PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            )
        } else {
            PackageInstaller.SessionParams(
                when (entities.count { it.name == "base.apk" }) {
                    1 -> PackageInstaller.SessionParams.MODE_FULL_INSTALL
                    0 -> PackageInstaller.SessionParams.MODE_INHERIT_EXISTING
                    else -> throw IllegalArgumentException("Multiple base APK entries in a single install session")
                },
            )
        }
        config.callingFromUid?.let { params.setOriginatingUid(it) }
        params.setAppPackageName(packageName)
        params.applySessionContext(
            config = config,
            metadata = metadata,
            entities = entities,
            installerPackageName = resolveInstallerPackageName(config),
            respectPlatformInstallPolicy = respectPlatformInstallPolicy,
        )

        // --- InstallFlags Start ---
        Timber.tag(INSTALL_FLAGS_TAG).d("Initial install flags: ${params.installFlags}")
        Timber.tag(INSTALL_FLAGS_TAG).d("Install flags from config: ${config.installFlags}")
        // Start with the base flags from params and config
        var newFlags = params.installFlags.addFlag(config.installFlags)
        // Force-enable the 'ReplaceExisting' flag as a baseline
        newFlags = newFlags.addFlag(PackageManagerHidden.INSTALL_REPLACE_EXISTING)
        Timber.tag(INSTALL_FLAGS_TAG).d("After adding baseline flags: $newFlags")
        params.installFlags = newFlags
        Timber.tag(INSTALL_FLAGS_TAG).d("Install flags after customization: ${params.installFlags}")
        // --- InstallFlags End ---

        // --- Disable not supported stuff ---
        val shouldGrantAll =
            config.allowAllRequestedPermissions &&
                config.authorizer != Authorizer.Dhizuku &&
                config.authorizer != Authorizer.None &&
                pm.isFreshInstallCandidate(packageName)

        if (!shouldGrantAll) {
            params.installFlags = params.installFlags.removeFlag(InstallOption.GrantAllRequestedPermissions.value)
        }
        // --- Disable End ---

        // Android System will ignore INSTALL_ALLOW_DOWNGRADE for None ROOT/SYSTEM on Android 15+, no need to disable it here

        // --- Set abiOverride ---
        // Leave ABI selection to Android by default. The main lab opt-in allows overrides
        // within the device's architecture family; the sub-option restores cross-family attempts.
        val baseApkArch = entities.firstOrNull { it.name == "base.apk" }?.arch
        Timber.d("Current Arch to install: $baseApkArch")
        val abiToOverride = resolveSessionAbiOverride(
            sourceType = sourceType,
            baseArchitecture = baseApkArch,
            deviceArchitecture = DeviceConfig.currentArchitecture,
            enableAbiOverride = enableAbiOverride,
            tryDifferentArchitecture = tryDifferentArchitecture,
        )
        if (abiToOverride != null) {
            Timber.d("Setting abiOverride to $abiToOverride")
            params.abiOverride = abiToOverride
        }
        // --- abiOverride End ---

        prepareSessionCreation(config, params, respectPlatformInstallPolicy)
        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)
        setSessionIBinder(session)
        return sessionId to session
    }

    private suspend fun installIts(entities: List<InstallEntity>, session: Session, progressWriter: InstallProgressWriter?) {
        val sessionTotalBytes = progressWriter?.let {
            InstallProgressWriter.totalBytes(entities.map { entity -> entity.data.getSize() })
        }
        var sessionCompletedBytes = 0L
        var stagingProgressSupported =
            sessionTotalBytes?.let { updateStagingProgress(session, 0f) } ?: false

        for (entity in entities) {
            installIt(entity, session, progressWriter) { entityBytes ->
                val total = checkNotNull(sessionTotalBytes)
                val sessionProgress =
                    (sessionCompletedBytes + entityBytes).toDouble() / total.toDouble()
                if (stagingProgressSupported) {
                    stagingProgressSupported =
                        updateStagingProgress(session, sessionProgress.toFloat())
                }
            }
            val entitySize = entity.data.getSize()
            if (entitySize > 0L) sessionCompletedBytes += entitySize
        }
    }

    private suspend fun installIt(
        entity: InstallEntity,
        session: Session,
        progressWriter: InstallProgressWriter?,
        onEntryProgress: (Long) -> Unit,
    ) {
        Timber.d("Installing entity: ${entity.name}, data path: ${entity.data}, top source: ${entity.data.getSourceTop()}")
        val sizeBytes = entity.data.getSize()

        if (sizeBytes == 0L || sizeBytes < AssetFileDescriptor.UNKNOWN_LENGTH) {
            throw IllegalStateException("Invalid data size: $sizeBytes.")
        }

        val inputStream = entity.data.getInstallInputStreamWhileNotEmpty()
            ?: throw IllegalStateException("Unable to open install entity input stream: ${entity.data}")
        inputStream.use { input ->
            session.openWrite(
                entity.name,
                0,
                sizeBytes,
            ).use { outputStream ->
                if (progressWriter != null) {
                    progressWriter.copy(
                        input = input,
                        output = outputStream,
                        expectedBytes = sizeBytes,
                        onEntryProgress = onEntryProgress,
                    )
                } else {
                    copyInstallSource(input, outputStream)
                }
                session.fsync(outputStream)
            }
        }
    }

    private fun updateStagingProgress(session: Session, progress: Float): Boolean = try {
        session.setStagingProgress(progress.coerceIn(0f, 1f))
        true
    } catch (error: Exception) {
        Timber.d("PackageInstaller staging progress is unavailable: ${error.message}")
        false
    }

    protected open suspend fun prepareSessionCreation(
        config: ConfigModel,
        params: PackageInstaller.SessionParams,
        respectPlatformInstallPolicy: Boolean,
    ) = Unit

    @SuppressLint("RequestInstallPackagesPolicy")
    protected open suspend fun commit(config: ConfigModel, sessionId: Int, session: Session) {
        val receiver = LocalIntentReceiver(reflect)
        session.commit(receiver.getIntentSender())
        Timber.d("Session $sessionId: committed with ${config.authorizer}, waiting for the system result")
        PackageManagerUtil.installResultVerify(context, receiver)
    }

    open suspend fun doFinishWork(config: ConfigModel, entities: List<InstallEntity>, result: Result<Unit>) {
        Timber.tag("doFinishWork").d("isSuccess: ${result.isSuccess}")
        if (result.isSuccess) {
            val packageName = entities.firstOrNull()?.packageName ?: return

            val shouldDelete = config.shouldAutoDeleteSource(entities.firstOrNull()?.sourceType)

            val pathsToDelete = if (shouldDelete) entities.sourcePath().toList() else emptyList()

            taskScope.launch {
                runCatching {
                    postInstallTaskProvider.executeTasks(
                        authorizer = config.authorizer,
                        customizeAuthorizer = config.customizeAuthorizer,
                        info = PostInstallTaskInfo(
                            packageName = packageName,
                            enableDexopt = config.enableManualDexopt,
                            dexoptMode = config.dexoptMode.value,
                            forceDexopt = config.forceDexopt,
                            enableAutoDelete = shouldDelete,
                            deletePaths = pathsToDelete,
                        ),
                    )
                }.onFailure { e ->
                    Timber.e(e, "Async post-install tasks failed")
                }
            }
        }
    }
}

internal fun resolveSessionAbiOverride(
    sourceType: DataType,
    baseArchitecture: Architecture?,
    deviceArchitecture: Architecture,
    enableAbiOverride: Boolean = false,
    tryDifferentArchitecture: Boolean = false,
): String? {
    if (!enableAbiOverride) return null
    val eligibleSource = sourceType == DataType.APK ||
        sourceType == DataType.MULTI_APK ||
        sourceType == DataType.MULTI_APK_ZIP
    if (!eligibleSource) return null
    val architecture = when (baseArchitecture) {
        null, Architecture.NONE -> return null
        Architecture.UNKNOWN -> Architecture.ARM
        else -> baseArchitecture
    }
    if (!tryDifferentArchitecture && !architecture.isSameFamilyAs(deviceArchitecture)) return null
    return architecture.arch
}

private fun Architecture.isSameFamilyAs(other: Architecture): Boolean = when (this) {
    Architecture.ARMEABI, Architecture.ARM, Architecture.ARM64 ->
        other in listOf(Architecture.ARMEABI, Architecture.ARM, Architecture.ARM64)

    Architecture.X86, Architecture.X86_64 -> other in listOf(Architecture.X86, Architecture.X86_64)

    Architecture.MIPS, Architecture.MIPS64 -> other in listOf(Architecture.MIPS, Architecture.MIPS64)

    Architecture.UNKNOWN, Architecture.NONE -> false
}
