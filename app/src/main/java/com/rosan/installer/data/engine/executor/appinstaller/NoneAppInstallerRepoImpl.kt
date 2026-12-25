// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.VersionedPackage
import android.os.Build
import android.os.Process
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.data.engine.executor.PackageManagerUtil
import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.engine.model.install.InstallEntity
import com.rosan.installer.domain.engine.model.install.InstallMetadata
import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.domain.engine.model.install.InstallWriteProgress
import com.rosan.installer.domain.engine.model.install.shouldAutoDeleteSource
import com.rosan.installer.domain.engine.model.install.sourcePath
import com.rosan.installer.domain.engine.repository.AppInstallerRepository
import com.rosan.installer.domain.privileged.model.PostInstallTaskInfo
import com.rosan.installer.domain.privileged.provider.PostInstallTaskProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

class NoneAppInstallerRepoImpl(
    private val context: Context,
    private val reflect: ReflectionProvider,
    private val postInstallTaskProvider: PostInstallTaskProvider,
) : AppInstallerRepository {
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    override suspend fun resolveInstallerPackageName(config: ConfigModel): String = context.packageName

    @SuppressLint("RequestInstallPackagesPolicy")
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
        onPhaseChanged(InstallPhase.WRITING)
        val allowInstallWithoutUserAction = config.allowInstallWithoutUserAction
        val totalBytes = InstallProgressWriter.totalBytesOrNull(entities.map { it.data.getSize() })
        val progressWriter = totalBytes?.let {
            InstallProgressWriter(totalBytes = it, onProgress = onProgress)
        }
        progressWriter?.start()
        val result = runCatching {
            if (!context.packageManager.canRequestPackageInstalls()) {
                throw InstallException(
                    InstallErrorType.MISSING_INSTALL_PERMISSION,
                    "Please make sure you have granted \"Install unknown apps\" permission!",
                )
            }

            val packageInstaller = context.packageManager.packageInstaller
            var session: PackageInstaller.Session? = null
            var platformSessionId: Int? = null

            try {
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                entities.firstOrNull()?.packageName?.let { params.setAppPackageName(it) }

                // Check API level to avoid NoSuchMethodError on older devices
                // Request silent update if conditions are met (requires UPDATE_PACKAGES_WITHOUT_USER_ACTION permission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && allowInstallWithoutUserAction) {
                    params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }

                val sessionId = packageInstaller.createSession(params)
                session = packageInstaller.openSession(sessionId)
                platformSessionId = sessionId
                metadata.onPlatformSessionActiveChanged(sessionId, true)

                var completedBytes = 0L
                var stagingProgressSupported =
                    totalBytes?.let { updateStagingProgress(session, 0f) } ?: false
                for (entity in entities) {
                    val entitySize = entity.data.getSize()
                    session.openWrite(
                        entity.name,
                        0,
                        entitySize.takeIf { it > 0L } ?: -1L,
                    ).use { outputStream ->
                        entity.data.getInstallInputStreamWhileNotEmpty()?.use { inputStream ->
                            if (progressWriter != null) {
                                val knownTotalBytes = checkNotNull(totalBytes)
                                progressWriter.copy(
                                    input = inputStream,
                                    output = outputStream,
                                    expectedBytes = entitySize,
                                ) { entityBytes ->
                                    val sessionProgress =
                                        (completedBytes + entityBytes).toDouble() / knownTotalBytes.toDouble()
                                    if (stagingProgressSupported) {
                                        stagingProgressSupported =
                                            updateStagingProgress(session, sessionProgress.toFloat())
                                    }
                                }
                            } else {
                                copyInstallSource(inputStream, outputStream)
                            }
                            session.fsync(outputStream)
                        } ?: throw IOException("Failed to open input stream for ${entity.name}")
                    }
                    if (entitySize > 0L) completedBytes += entitySize
                }

                onPhaseChanged(InstallPhase.INSTALLING)
                val receiver = LocalIntentReceiver(reflect)
                session.commit(receiver.getIntentSender())

                PackageManagerUtil.installResultVerify(context, receiver)
            } catch (e: Exception) {
                // Cleanup must not hide why the installation failed.
                session?.runCatching { abandon() }?.onFailure(e::addSuppressed)
                throw e
            } finally {
                session?.close()
                platformSessionId?.let { sessionId ->
                    metadata.onPlatformSessionActiveChanged(sessionId, false)
                }
            }
        }

        doFinishWork(config, entities, result)
        // If the installation failed, re-throw the exception to notify the caller.
        result.onFailure {
            throw it
        }
    }

    private fun updateStagingProgress(session: PackageInstaller.Session, progress: Float): Boolean = try {
        session.setStagingProgress(progress.coerceIn(0f, 1f))
        true
    } catch (error: Exception) {
        Timber.d("PackageInstaller staging progress is unavailable: ${error.message}")
        false
    }

    private fun doFinishWork(config: ConfigModel, entities: List<InstallEntity>, result: Result<Unit>) {
        Timber.tag("doFinishWork").d("isSuccess: ${result.isSuccess}")
        if (result.isSuccess) {
            val packageName = entities.firstOrNull()?.packageName ?: return

            val shouldDelete = config.shouldAutoDeleteSource(entities.firstOrNull()?.sourceType)
            val pathsToDelete = if (shouldDelete) entities.sourcePath().toList() else emptyList()

            // Launch a background coroutine to handle post-install tasks (like deletion).
            coroutineScope.launch {
                runCatching {
                    postInstallTaskProvider.executeTasks(
                        authorizer = Authorizer.None,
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

    override suspend fun getUninstallPackageInfo(config: ConfigModel, packageName: String, userId: Int, flags: Long): PackageInfo {
        validateUninstallUser(Process.myUid() / 100000, userId)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, flags.toInt())
        }
    }

    override suspend fun doUninstallWork(config: ConfigModel, packageName: String, userId: Int) {
        validateUninstallUser(Process.myUid() / 100000, userId)
        val result = runCatching {
            // Get the standard PackageInstaller
            val packageInstaller = context.packageManager.packageInstaller

            // Instantiate the receiver
            val receiver = LocalIntentReceiver(reflect)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && config.uninstallFlags != 0) {
                packageInstaller.uninstall(
                    VersionedPackage(packageName, PackageManager.VERSION_CODE_HIGHEST),
                    config.uninstallFlags,
                    receiver.getIntentSender(),
                )
            } else {
                // This will trigger a system dialog asking the user to confirm uninstallation.
                packageInstaller.uninstall(packageName, receiver.getIntentSender())
            }

            // Block and wait for the result verification
            PackageManagerUtil.uninstallResultVerify(context, receiver)
        }

        // Handle result failure if needed, similar to install logic
        result.onFailure {
            throw it
        }
    }

    override suspend fun approveSession(config: ConfigModel, sessionId: Int, granted: Boolean): Unit = throw UnsupportedOperationException("Session Approve is not supported in None authorizer")
}
