// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s InstallerX Revived contributors
package com.rosan.installer.data.session.handler

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.Process
import androidx.annotation.RequiresApi
import com.rosan.installer.R
import com.rosan.installer.data.session.repository.InstallerSessionRepositoryImpl
import com.rosan.installer.data.session.resolver.ConfigResolver
import com.rosan.installer.data.session.resolver.SourceResolver
import com.rosan.installer.data.session.resolver.UnarchiveResolver
import com.rosan.installer.data.session.resolver.UninstallResolver
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.exception.AnalyseException
import com.rosan.installer.domain.engine.exception.AuthenticationFailedException
import com.rosan.installer.domain.engine.exception.DescriptorAnalysisUnsupportedException
import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.error.AnalyseErrorType
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.engine.model.install.InstallMetadata
import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.domain.engine.model.install.SessionMode
import com.rosan.installer.domain.engine.model.install.sourcePath
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.source.AnalysisMaterializationKey
import com.rosan.installer.domain.engine.model.source.AnalysisMaterializationPolicy
import com.rosan.installer.domain.engine.usecase.AnalyzePackageUseCase
import com.rosan.installer.domain.engine.usecase.ApproveSessionUseCase
import com.rosan.installer.domain.engine.usecase.ClearAppIconCacheUseCase
import com.rosan.installer.domain.engine.usecase.GetSessionConfirmationDetailsUseCase
import com.rosan.installer.domain.engine.usecase.ProcessInstallationUseCase
import com.rosan.installer.domain.engine.usecase.ProcessUninstallUseCase
import com.rosan.installer.domain.packageupdate.model.PendingSelfUpdateHistory
import com.rosan.installer.domain.privileged.provider.ShellExecutionProvider
import com.rosan.installer.domain.session.model.ConfirmationRequest
import com.rosan.installer.domain.session.model.ConfirmationRequestType
import com.rosan.installer.domain.session.model.ConfirmationState
import com.rosan.installer.domain.session.model.InstallResult
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.session.model.SelectInstallEntity
import com.rosan.installer.domain.session.model.UnarchiveErrorInfo
import com.rosan.installer.domain.session.model.sessionIdOrNull
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.session.repository.NetworkResolver
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.BiometricAuthMode
import com.rosan.installer.domain.settings.model.config.ConfigModel.Companion.default
import com.rosan.installer.domain.settings.model.config.InstallMode
import com.rosan.installer.domain.settings.model.config.ToastMode
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import com.rosan.installer.domain.settings.repository.StringSetting
import com.rosan.installer.framework.auth.safeBiometricAuthOrThrow
import com.rosan.installer.framework.packageupdate.SelfUpdateRecoveryManager
import com.rosan.installer.util.getErrorMessage
import com.rosan.installer.util.isAuthorizerUnavailable
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

class ActionHandler(override val scope: CoroutineScope, override val session: InstallerSessionRepositoryImpl) :
    Handler,
    KoinComponent {
    private val mutableProgressFlow: MutableSharedFlow<ProgressEntity>
        get() = session.progress

    private var job: Job? = null

    // A separate job for the current heavy task (Resolve, Install, etc.)
    private var processingJob: Job? = null

    // Helper property to get ID for logging
    private val sessionId get() = session.id

    private val context by inject<Context>()
    private val appSettingsRepo by inject<AppSettingsRepository>()
    private val shellExecutionProvider by inject<ShellExecutionProvider>()
    private val deviceCapabilityProvider by inject<DeviceCapabilityProvider>()
    private val selfUpdateRecoveryManager by inject<SelfUpdateRecoveryManager>()
    private val configResolver by inject<ConfigResolver>()
    private val uninstallResolver by inject<UninstallResolver>()
    private val unarchiveResolver by inject<UnarchiveResolver>()
    private val networkResolver by inject<NetworkResolver>()
    private val analyzePackage by inject<AnalyzePackageUseCase>()
    private val clearAppIconCache by inject<ClearAppIconCacheUseCase>()
    private val processInstallation by inject<ProcessInstallationUseCase>()
    private val processUninstall by inject<ProcessUninstallUseCase>()
    private val getSessionConfirmationDetails by inject<GetSessionConfirmationDetailsUseCase>()
    private val approveSession by inject<ApproveSessionUseCase>()

    // Cache directory
    private val cacheDirectory = File(context.cacheDir, "installer_sessions/$sessionId")
        .apply { mkdirs() }
        .absolutePath

    // Initializing helpers without passing ID
    private val sourceResolver = SourceResolver(
        context = context,
        networkResolver = networkResolver,
        appSettingsRepository = appSettingsRepo,
        cacheDirectory = cacheDirectory,
        progressFlow = mutableProgressFlow,
    )

    override suspend fun onStart() {
        Timber.d("[id=$sessionId] onStart: Starting to collect actions.")
        job = scope.launch {
            session.action.collect { action ->
                Timber.d("[id=$sessionId] Received action: ${action::class.simpleName}")

                when (action) {
                    is InstallerSessionRepositoryImpl.Action.Cancel -> {
                        handleCancel()
                    }

                    is InstallerSessionRepositoryImpl.Action.Finish -> {
                        processingJob?.cancel()
                        session.progress.emit(ProgressEntity.Finish)
                    }

                    is InstallerSessionRepositoryImpl.Action.ResolveConfirmInstall -> {
                        handleConfirmationAction(action)
                    }

                    is InstallerSessionRepositoryImpl.Action.ApproveSession -> {
                        handleConfirmationAction(action)
                    }

                    else -> {
                        startProcessingJob(action)
                    }
                }
            }
        }
    }

    private suspend fun handleConfirmationAction(action: InstallerSessionRepositoryImpl.Action) {
        try {
            handleAction(action)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.e(error, "${action::class.simpleName} failed")
            if (action is InstallerSessionRepositoryImpl.Action.ResolveConfirmInstall) {
                session.confirmationState.value = ConfirmationState.Idle
            }
            val message = error.getErrorMessage(context)
            val emitted = session.toastEvents.tryEmit(message)
            Timber.d(
                "[id=$sessionId] Confirmation failure toast emitted=$emitted, message=$message",
            )
            session.close()
        }
    }

    private suspend fun handleCancel() {
        Timber.d("[id=$sessionId] handleCancel: Cancelling current processing job.")
        // 1. Cancel the current task
        processingJob?.cancel("User requested cancellation")
        processingJob = null

        // 2. Perform cleanup (same as onFinish/close)
        Timber.d("[id=$sessionId] handleCancel: Cleaning up resources.")
        clearCache()

        // 3. Emit Finish instead of Ready. This effectively closes the session.
        Timber.d("[id=$sessionId] handleCancel: Emitting ProgressEntity.Finish.")
        session.progress.emit(ProgressEntity.Finish)
    }

    private fun startProcessingJob(action: InstallerSessionRepositoryImpl.Action) {
        // Cancel previous job if exists
        processingJob?.cancel("New action received, cancelling old one")

        processingJob = scope.launch {
            runCatching {
                handleAction(action)
            }.onFailure { e ->
                if (e is CancellationException) {
                    Timber.d("[id=$sessionId] Action ${action::class.simpleName} was cancelled.")
                    // Usually we don't need to emit error on cancellation, just stop.
                } else {
                    Timber.e(e, "[id=$sessionId] Action ${action::class.simpleName} failed")
                    session.error = e

                    val errorState = when (action) {
                        is InstallerSessionRepositoryImpl.Action.Install ->
                            if ((e as? InstallException)?.errorType == InstallErrorType.MISSING_INSTALL_PERMISSION) {
                                ProgressEntity.InstallWaitingUnknownSource
                            } else {
                                ProgressEntity.InstallFailed
                            }

                        is InstallerSessionRepositoryImpl.Action.Analyse -> ProgressEntity.InstallAnalysedFailed

                        is InstallerSessionRepositoryImpl.Action.Uninstall -> ProgressEntity.UninstallFailed

                        is InstallerSessionRepositoryImpl.Action.ResolveUnarchive,
                        is InstallerSessionRepositoryImpl.Action.StartUnarchive,
                        is InstallerSessionRepositoryImpl.Action.ResolveUnarchiveError,
                        is InstallerSessionRepositoryImpl.Action.OpenUnarchiveErrorAction,
                        -> ProgressEntity.UnarchiveFailed

                        else -> ProgressEntity.InstallResolvedFailed
                    }

                    val currentState = session.progress.first()
                    // Avoid overwriting a Finish state or existing error loop
                    if (currentState != errorState &&
                        (
                            errorState is ProgressEntity.InstallWaitingUnknownSource ||
                                currentState !is ProgressEntity.InstallFailed
                            )
                    ) {
                        Timber.d("[id=$sessionId] Emitting error state: $errorState")
                        session.progress.emit(errorState)
                    }
                }
            }
        }
    }

    override suspend fun onFinish() {
        Timber.d("[id=$sessionId] onFinish: Cleaning up resources and cancelling job.")
        clearCache()
        processingJob?.cancel()
        job?.cancel()
    }

    private suspend fun handleAction(action: InstallerSessionRepositoryImpl.Action) {
        // Check for cancellation before starting
        if (!currentCoroutineContext().isActive) return

        when (action) {
            is InstallerSessionRepositoryImpl.Action.ResolveInstall -> resolve(action.activity)

            is InstallerSessionRepositoryImpl.Action.Analyse -> analyse()

            is InstallerSessionRepositoryImpl.Action.Install -> handleSingleInstall(action.triggerAuth, action.background)

            is InstallerSessionRepositoryImpl.Action.InstallMultiple -> handleMultiInstall(action.triggerAuth)

            is InstallerSessionRepositoryImpl.Action.ResolveUninstall -> resolveUninstall(action.activity, action.packageName)

            is InstallerSessionRepositoryImpl.Action.Uninstall -> uninstall(action.packageName)

            is InstallerSessionRepositoryImpl.Action.ResolveConfirmInstall -> resolveConfirm(
                action.activity,
                action.request,
            )

            is InstallerSessionRepositoryImpl.Action.ResolveUnarchive -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    resolveUnarchive(
                        action.activity,
                        action.packageName,
                        action.intentSender,
                    )
                } else {
                    unsupportedUnarchive()
                }
            }

            is InstallerSessionRepositoryImpl.Action.StartUnarchive -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    startUnarchive()
                } else {
                    unsupportedUnarchive()
                }
            }

            is InstallerSessionRepositoryImpl.Action.ResolveUnarchiveError -> resolveUnarchiveError(action.info)

            is InstallerSessionRepositoryImpl.Action.OpenUnarchiveErrorAction -> openUnarchiveErrorAction()

            // Handle Session Confirmation
            is InstallerSessionRepositoryImpl.Action.ApproveSession -> handleConfirm(action.sessionId, action.granted)

            // Handle Reboot Action
            is InstallerSessionRepositoryImpl.Action.Reboot -> handleReboot(action.reason)

            // Cancel and Finish are handled in the collector directly
            is InstallerSessionRepositoryImpl.Action.Cancel,
            is InstallerSessionRepositoryImpl.Action.Finish,
            -> {
            }
        }
    }

    private suspend fun resolve(activity: Activity) {
        Timber.d("[id=$sessionId] resolve: Starting new task.")
        resetState()
        Timber.d("[id=$sessionId] resolve: State has been reset. Emitting ProgressEntity.InstallResolving.")
        session.progress.emit(ProgressEntity.InstallResolving)

        // Resolve Config
        session.config = configResolver.resolve(activity)

        if (session.config.installMode.isNotification) {
            Timber.d("[id=$sessionId] Notification mode detected. Switching to background.")
            session.background(true)
        }

        // Resolve Data (IO Heavy - Cancellable via SourceResolver)
        Timber.d("[id=$sessionId] resolve: Resolving data URIs...")
        val resolveResult = sourceResolver.resolve(activity.intent)

        // Check active after IO
        if (!currentCoroutineContext().isActive) throw CancellationException()

        // Store both stringified URIs and parsed data into the session
        session.sourceUris = resolveResult.uris
        session.referrerUri = activity.referrer?.toString()
        session.data = resolveResult.data

        Timber.d("[id=$sessionId] resolve: Data resolved successfully (${session.data.size} items).")

        // Post-Resolution Logic
        val forceDialog = session.data.size > 1 || session.data.any { it.sourcePath()?.endsWith(".zip", true) == true }
        if (forceDialog) {
            Timber.d("[id=$sessionId] resolve: Batch share or module file detected. Forcing install mode to Dialog.")
            session.config = session.config.copy(installMode = InstallMode.Dialog)
        }

        if (session.config.installMode.isNotification) {
            Timber.d("[id=$sessionId] Notification mode detected early. Switching to background.")
            session.background(true)
        }

        if (session.config.installMode == InstallMode.Ignore) {
            Timber.d("[id=$sessionId] resolve: InstallMode is Ignore. Finishing task.")
            session.progress.emit(ProgressEntity.Finish)
            return
        }

        Timber.d("[id=$sessionId] resolve: Emitting ProgressEntity.InstallResolveSuccess.")
        Timber.d("[id=$sessionId] Final InstallMode before emitting success: ${session.config.installMode}")
        session.progress.emit(ProgressEntity.InstallResolveSuccess)
    }

    private suspend fun analyse() {
        Timber.d("[id=$sessionId] analyse: Starting. Emitting ProgressEntity.InstallAnalysing.")
        session.progress.emit(ProgressEntity.InstallAnalysing)

        val isModuleEnabled = appSettingsRepo.getBoolean(BooleanSetting.LabEnableModuleFlash, false).first()
        Timber.d("[id=$sessionId] Module flashing enabled: $isModuleEnabled")

        val checkAppSignature = appSettingsRepo.getBoolean(BooleanSetting.CheckAppSignature, true).first()
        Timber.d("[id=$sessionId] App signature checks enabled: $checkAppSignature")

        val checkSourceStamp = appSettingsRepo.getBoolean(BooleanSetting.CheckSourceStamp, true).first()
        Timber.d("[id=$sessionId] Source stamp analysis enabled: $checkSourceStamp")

        val scanNestedArchitectures = appSettingsRepo.getBoolean(BooleanSetting.ShowArchitectureInfo, true).first() &&
            appSettingsRepo.getBoolean(BooleanSetting.ScanBundleArchitectures, true).first()
        Timber.d("[id=$sessionId] Nested architecture scan enabled: $scanNestedArchitectures")

        val extra = AnalyseExtraEntity(
            cacheDirectory = cacheDirectory,
            isModuleFlashEnabled = isModuleEnabled,
            checkAppSignature = checkAppSignature,
            checkSourceStamp = checkSourceStamp,
            scanNestedArchitectures = scanNestedArchitectures,
        )

        val materializedSources = mutableSetOf<AnalysisMaterializationKey>()
        var results: List<PackageAnalysisResult>
        while (true) {
            try {
                results = analyzePackage(
                    sessionId = session.id,
                    config = session.config,
                    data = session.data,
                    extra = extra,
                )
                break
            } catch (error: DescriptorAnalysisUnsupportedException) {
                val source = error.source
                if (
                    source.analysisMaterializationPolicy !=
                    AnalysisMaterializationPolicy.RETAINED_SOURCE_REPLACEMENT
                ) {
                    // Stream only refuses cached analysis fallback.
                    throw error
                }

                val key = source.analysisMaterializationKey ?: throw error
                if (!materializedSources.add(key)) {
                    Timber.e(error, "Repeated materialization request for the same analysis source")
                    throw error
                }

                Timber.i(
                    error,
                    "[id=$sessionId] Direct HTTP descriptor analysis is unsupported; " +
                        "retaining the complete Automatic-mode source and retrying.",
                )
                session.data = sourceResolver.materializeForAnalysis(session.data, source)
                session.progress.emit(ProgressEntity.InstallAnalysing)
            }
        }

        if (results.isEmpty()) {
            throw AnalyseException(
                errorType = AnalyseErrorType.ALL_FILES_UNSUPPORTED,
                message = "No valid installation entities found in the provided sources.",
            )
        }

        session.analysisResults = results

        Timber.d("[id=$sessionId] analyse: Emitting ProgressEntity.InstallAnalysedSuccess.")
        session.progress.emit(ProgressEntity.InstallAnalysedSuccess)
    }

    /**
     * Requests the user to perform biometric authentication.
     *
     * This function displays the biometric prompt to the user (fingerprint, face, device credential,
     * or other supported biometrics) and suspends until the user successfully authenticates.
     * The prompt's subtitle changes depending on whether this is for an install or uninstall action.
     *
     * @param isInstall `true` if authentication is for an install operation, `false` for uninstall.
     *
     * @throws AuthenticationFailedException Thrown if the user fails or cancels biometric authentication.
     */
    private suspend fun requestUserBiometricAuthentication(isInstall: Boolean) {
        val requireBiometricAuth = if (isInstall) {
            shouldRequireInstallBiometricAuth(
                globalMode = getInstallerBiometricAuthMode(),
                configRequireBiometricAuth = session.config.requireBiometricAuth,
            )
        } else {
            appSettingsRepo.getBoolean(BooleanSetting.UninstallerRequireBiometricAuth, false).first()
        }

        if (!requireBiometricAuth) return

        return context.safeBiometricAuthOrThrow(
            title = context.getString(R.string.auth_to_continue_work),
            subTitle = context.getString(
                if (isInstall) {
                    R.string.auth_summary_install
                } else {
                    R.string.auth_summary_uninstall
                },
            ),
        )
    }

    private suspend fun getInstallerBiometricAuthMode(): BiometricAuthMode = appSettingsRepo.getString(
        StringSetting.InstallerBiometricAuthMode,
        BiometricAuthMode.FollowConfig.value,
    ).first().let { BiometricAuthMode.fromValueOrDefault(it) }

    private suspend fun handleSingleInstall(triggerAuth: Boolean, background: Boolean) {
        val isRetry = session.progress.first() is ProgressEntity.InstallFailed
        executeSingleInstall(
            session = session,
            triggerAuth = triggerAuth,
            background = background,
            authenticate = { requestUserBiometricAuthentication(true) },
            performInstall = { keepRetryVisible(isRetry, install = ::performInstallLogic) },
        )
    }

    private suspend fun handleMultiInstall(triggerAuth: Boolean) {
        if (triggerAuth) {
            requestUserBiometricAuthentication(true)
        }
        val queue = session.multiInstallQueue
        if (queue.isEmpty()) return

        val groupedQueue: List<List<SelectInstallEntity>> = queue
            .groupBy { it.app.packageName }
            .values
            .toList()

        // Clear previous logs
        session.moduleLog = emptyList()

        // Loop through the queue
        while (session.currentMultiInstallIndex < groupedQueue.size) {
            if (!currentCoroutineContext().isActive) break

            val appEntities = groupedQueue[session.currentMultiInstallIndex]
            val firstEntity = appEntities.first()

            val currentProgressIndex = session.currentMultiInstallIndex + 1
            val totalCount = groupedQueue.size

            try {
                // Construct a temporary result list for the processor
                val originalResults = session.analysisResults
                val targetResult = findResultForEntity(firstEntity, originalResults)

                if (targetResult != null) {
                    val entitiesToInstall = appEntities.map { it.copy(selected = true) }
                    val tempResults = listOf(targetResult.copy(appEntities = entitiesToInstall))

                    runWithSelfUpdateRecovery(tempResults) {
                        // Perform install
                        processInstallation(
                            config = session.config,
                            analysisResults = tempResults,
                            metadata = installMetadata(),
                            current = currentProgressIndex,
                            total = totalCount,
                        ).collect { progress ->
                            if (progress is ProgressEntity.InstallingModule) {
                                session.moduleLog = progress.output
                            }
                            session.progress.emit(progress)
                        }
                    }

                    appEntities.forEach { entity ->
                        session.multiInstallResults.add(InstallResult(entity, true))
                    }
                } else {
                    throw IllegalStateException("Original package info not found")
                }
            } catch (e: Exception) {
                if ((e as? InstallException)?.errorType == InstallErrorType.MISSING_INSTALL_PERMISSION) {
                    Timber.w(e, "Batch install is waiting for unknown source permission.")
                    session.error = e
                    session.multiInstallResults.clear()
                    session.currentMultiInstallIndex = 0
                    session.progress.emit(ProgressEntity.InstallWaitingUnknownSource)
                    return
                }
                Timber.e(e, "Batch install failed for ${firstEntity.app.packageName}")
                appEntities.forEach { entity ->
                    session.multiInstallResults.add(InstallResult(entity, false, e))
                }
                // Continue to next app even if one fails
            }

            session.currentMultiInstallIndex++
        }

        // Emit final completion state with results
        session.progress.emit(ProgressEntity.InstallCompleted(session.multiInstallResults.toList()))
    }

    /**
     * Finds the [PackageAnalysisResult] for a given [SelectInstallEntity].
     * Returns null if not found.
     * @param target The [SelectInstallEntity] to search for.
     * @param allResults The list of [PackageAnalysisResult] to search in.
     * @return The [PackageAnalysisResult] if found, null otherwise.
     */
    private fun findResultForEntity(
        target: SelectInstallEntity,
        allResults: List<PackageAnalysisResult>,
    ): PackageAnalysisResult? = allResults.find { it.packageName == target.app.packageName }

    /**
     * Performs the installation logic.
     */
    private suspend fun performInstallLogic() {
        Timber.d("[id=$sessionId] install: Starting installation process via UseCase.")

        runWithSelfUpdateRecovery(session.analysisResults) {
            processInstallation(
                config = session.config,
                analysisResults = session.analysisResults,
                metadata = installMetadata(),
            ).collect { progress ->
                // Sync module logs back to the session repository if applicable
                if (progress is ProgressEntity.InstallingModule) {
                    session.moduleLog = progress.output
                }
                // Emit progress to the UI layer
                session.progress.emit(progress)
            }
        }

        // Cache cleanup strategy
        val mode = session.analysisResults.firstOrNull()?.sessionMode ?: SessionMode.Single
        if (mode == SessionMode.Single) {
            Timber.d("[id=$sessionId] Single-app install succeeded. Clearing cache now.")
            clearCache()
        } else {
            Timber.d("[id=$sessionId] Multi-app install step succeeded. Deferring cache cleanup.")
        }
    }

    /**
     * Performs the installation logic with self-update recovery.
     * @param analysisResults The list of [PackageAnalysisResult] to install.
     * @param install The suspend function to perform the installation.
     */
    private suspend fun runWithSelfUpdateRecovery(analysisResults: List<PackageAnalysisResult>, install: suspend () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
            install()
            return
        }

        val selfUpdate = analysisResults.firstOrNull { result ->
            result.packageName == context.packageName && result.appEntities.any { it.selected }
        }
        // Android 17 may kill this process before a successful self-update call returns.
        // Persist the expected package state immediately before handing control to PackageManager.
        val recoveryArmed = selfUpdate != null && selfUpdateRecoveryManager.arm(
            sessionId = sessionId,
            history = selfUpdate.toPendingSelfUpdateHistory(),
        )

        try {
            install()
        } catch (error: Throwable) {
            if (recoveryArmed) {
                withContext(NonCancellable) {
                    selfUpdateRecoveryManager.clear(sessionId)
                }
            }
            throw error
        }
    }

    private fun PackageAnalysisResult.toPendingSelfUpdateHistory(): PendingSelfUpdateHistory? {
        val selectedEntities = appEntities.filter { it.selected }
        val base = selectedEntities
            .map { it.app }
            .filterIsInstance<AppEntity.BaseEntity>()
            .firstOrNull()
            ?: appEntities
                .map { it.app }
                .filterIsInstance<AppEntity.BaseEntity>()
                .firstOrNull()
            ?: return null
        val installed = installedAppInfo?.takeUnless { it.isUninstalled }

        return PendingSelfUpdateHistory(
            packageName = packageName,
            appLabel = base.label ?: installed?.label,
            oldVersionName = installed?.versionName,
            oldVersionCode = installed?.versionCode,
            newVersionName = base.versionName,
            newVersionCode = base.versionCode,
            sourcePaths = selectedEntities
                .mapNotNull { it.app.data.sourcePath() }
                .distinct(),
            initiatorPackageName = session.config.initiatorPackageName,
            authorizer = session.config.authorizer,
            installMode = session.config.installMode,
            operationSessionKey = sessionId,
        )
    }

    private suspend fun resolveConfirm(activity: Activity, request: ConfirmationRequest) {
        val sysSessionId = request.sessionId
        val requestType = request.requestType
        val existingState = session.confirmationState.value
        if (existingState.sessionIdOrNull() == sysSessionId &&
            existingState !is ConfirmationState.Idle
        ) {
            Timber.d(
                "[id=$sessionId] Ignoring duplicate confirm request for platform session $sysSessionId, " +
                    "state=${existingState::class.simpleName}.",
            )
            return
        }
        if (existingState !is ConfirmationState.Idle) {
            Timber.w(
                "[id=$sessionId] Ignoring platform session $sysSessionId while confirmation " +
                    "${existingState.sessionIdOrNull()} is active.",
            )
            return
        }

        session.confirmationState.value = ConfirmationState.Resolving(request)
        Timber.d(
            "[id=$sessionId] resolveConfirmInstall: Starting for system session $sysSessionId, " +
                "type=$requestType, callerUid=${request.callerUid}.",
        )

        // Preserve the current visual progress, but identify ownership only from platform session
        // IDs registered by the executor that created them.
        val previousState = session.progress.replayCache.firstOrNull()
        val installingState = previousState as? ProgressEntity.Installing
        val isSelfSession = sysSessionId in session.activePlatformSessionIds.value

        // Extract the progress, defaulting to 1 if it wasn't an Installing state
        val currentProgress = installingState?.current ?: 1
        val totalProgress = installingState?.total ?: 1

        if (!isSelfSession) {
            session.config = configResolver.resolve(activity)
        }

        // Pass the captured progress into the UseCase
        val unresolvedDetails = getSessionConfirmationDetails(
            sessionId = sysSessionId,
            config = session.config,
            requestType = requestType,
            isSelfSession = isSelfSession,
            currentProgress = currentProgress,
            totalProgress = totalProgress,
        )

        val hasCallerIdentity =
            request.callerUid != if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Process.INVALID_UID else INVALID_UID
        val isCallerVerified = isSelfSession ||
            (hasCallerIdentity && request.callerUid == unresolvedDetails.installerUid) ||
            request.callerUid == Process.SYSTEM_UID
        if (hasCallerIdentity && !isCallerVerified) {
            throw SecurityException(
                "Confirmation caller uid ${request.callerUid} does not own platform session " +
                    "$sysSessionId (installerUid=${unresolvedDetails.installerUid})",
            )
        }
        if (!isCallerVerified) {
            Timber.w(
                "[id=$sessionId] Caller identity is unavailable for platform session " +
                    "$sysSessionId; relying on its recorded installer ${unresolvedDetails.installerPackageName}.",
            )
        }
        val details = unresolvedDetails.copy(isCallerVerified = isCallerVerified)

        val externalInstallerPackageName = details.installerPackageName.takeIf { !isSelfSession }
        if (externalInstallerPackageName != null) {
            session.config = configResolver.resolveForPackage(externalInstallerPackageName)
        }
        val hasResolvedSessionDetails = details.packageName.isNotBlank() || details.installerPackageName != null

        if (requestType == ConfirmationRequestType.PRE_APPROVAL && hasResolvedSessionDetails && !details.isPreApprovalRequested) {
            if (!isCallerVerified) {
                throw SecurityException(
                    "Unverified caller requested pre-approval for non-pre-approval session " +
                        sysSessionId,
                )
            }
            Timber.w("[id=$sessionId] resolveConfirmInstall: Session $sysSessionId is not requesting pre-approval. Rejecting.")
            session.confirmationDetails.value = details
            session.confirmationState.value = ConfirmationState.AwaitingDecision(details)
            handleConfirm(sysSessionId, false, triggerAuth = false)
            return
        }

        session.confirmationDetails.value = details
        session.confirmationState.value = ConfirmationState.AwaitingDecision(details)

        val canAutoApproveSession = shouldAutoApproveSession(
            requestType = requestType,
            isCallerVerified = isCallerVerified,
            installerPackageName = details.installerPackageName,
            configAutoApproveSession = session.config.autoApproveSession,
        )

        if (canAutoApproveSession) {
            Timber.d("[id=$sessionId] resolveConfirmInstall: Auto approving system session $sysSessionId.")
            handleConfirm(sysSessionId, true, triggerAuth = false)
            return
        }

        Timber.d("[id=$sessionId] resolveConfirmInstall: Success. Emitting InstallConfirming.")
        session.progress.emit(ProgressEntity.InstallConfirming)
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun resolveUnarchive(activity: Activity, packageName: String, intentSender: IntentSender) {
        Timber.d("[id=$sessionId] resolveUnarchive: Resolving $packageName.")
        session.progress.emit(ProgressEntity.UnarchiveResolving)

        session.unarchiveInfo.value = unarchiveResolver.resolve(
            activity = activity,
            sessionId = sessionId,
            packageName = packageName,
            intentSender = intentSender,
        )
        session.progress.emit(ProgressEntity.UnarchiveReady)
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private suspend fun startUnarchive() {
        val info = session.unarchiveInfo.value ?: error("Unarchive info is not resolved")
        Timber.d("[id=$sessionId] startUnarchive: Requesting unarchive for ${info.packageName}.")

        session.progress.emit(ProgressEntity.Unarchiving)
        unarchiveResolver.start(info)
        session.progress.emit(ProgressEntity.Finish)
    }

    private suspend fun unsupportedUnarchive() {
        session.error = IllegalStateException("Archived app restore requires Android 15 or later")
        session.progress.emit(ProgressEntity.UnarchiveFailed)
    }

    private suspend fun resolveUnarchiveError(info: UnarchiveErrorInfo) {
        Timber.d("[id=$sessionId] resolveUnarchiveError: status=${info.status}.")
        session.unarchiveErrorInfo.value = info
        session.progress.emit(ProgressEntity.UnarchiveErrorReady)
    }

    private fun openUnarchiveErrorAction() {
        val info = session.unarchiveErrorInfo.value ?: return
        unarchiveResolver.openErrorAction(info)
    }

    private suspend fun resolveUninstall(activity: Activity, packageName: String) {
        Timber.d("[id=$sessionId] resolveUninstall: Starting for $packageName.")
        session.progress.emit(ProgressEntity.UninstallResolving)

        val result = uninstallResolver.resolve(
            activity = activity,
            sessionId = sessionId,
            packageName = packageName,
        )

        session.config = result.config
        session.uninstallInfo.update {
            result.uninstallInfo
        }

        Timber.d("[id=$sessionId] resolveUninstall: Success. Emitting UninstallReady.")
        session.progress.emit(ProgressEntity.UninstallReady)
    }

    private suspend fun uninstall(packageName: String) {
        requestUserBiometricAuthentication(false)
        Timber.d("[id=$sessionId] uninstall: Starting for $packageName. Emitting ProgressEntity.Uninstalling.")
        session.progress.emit(ProgressEntity.Uninstalling)

        val uninstallInfo = checkNotNull(session.uninstallInfo.value) { "Uninstall request has not been resolved" }
        check(uninstallInfo.packageName == packageName) { "Uninstall package does not match the resolved request" }
        processUninstall(
            config = session.config,
            packageName = packageName,
            userId = uninstallInfo.userId,
        )
        Timber.d("[id=$sessionId] uninstall: Succeeded for $packageName. Emitting ProgressEntity.UninstallSuccess.")
        session.progress.emit(ProgressEntity.UninstallSuccess)
    }

    private suspend fun handleConfirm(sessionId: Int, granted: Boolean, triggerAuth: Boolean = granted) {
        val detailsBeforeApprove = when (val state = session.confirmationState.value) {
            is ConfirmationState.AwaitingDecision -> state.details.takeIf {
                it.sessionId == sessionId
            }

            is ConfirmationState.Submitting,
            is ConfirmationState.Completed,
            -> {
                Timber.d(
                    "[id=${this.sessionId}] Ignoring duplicate decision for platform session $sessionId, " +
                        "state=${state::class.simpleName}.",
                )
                return
            }

            else -> null
        } ?: run {
            Timber.w(
                "[id=${this.sessionId}] Ignoring decision for non-active platform session $sessionId.",
            )
            return
        }

        session.confirmationState.value = ConfirmationState.Submitting(detailsBeforeApprove, granted)
        Timber.d("[id=${this.sessionId}] ApproveSession: $granted for session $sessionId")
        try {
            val requireAuth = shouldRequireSessionConfirmationBiometricAuth(
                granted = granted,
                triggerAuth = triggerAuth,
                isSelfSession = detailsBeforeApprove.isSelfSession,
                globalMode = getInstallerBiometricAuthMode(),
                configRequireBiometricAuth = session.config.requireBiometricAuth,
            )
            if (requireAuth) {
                requestUserBiometricAuthentication(true)
            }
            approveSession(
                sessionId = sessionId,
                granted = granted,
                config = session.config,
                details = detailsBeforeApprove,
            )
        } catch (error: AuthenticationFailedException) {
            Timber.w("[id=${this.sessionId}] Biometric auth failed for platform session $sessionId.")
            session.confirmationState.value = ConfirmationState.AwaitingDecision(detailsBeforeApprove)
            val emitted = session.toastEvents.tryEmit(error.getErrorMessage(context))
            Timber.d("[id=${this.sessionId}] Auth failure toast emitted=$emitted")
            return
        } catch (error: CancellationException) {
            session.confirmationState.value = ConfirmationState.AwaitingDecision(detailsBeforeApprove)
            throw error
        } catch (error: Exception) {
            session.confirmationState.value = ConfirmationState.AwaitingDecision(detailsBeforeApprove)
            throw error
        }
        session.confirmationState.value = ConfirmationState.Completed(sessionId)

        if (granted && session.config.toastMode != ToastMode.Disable) {
            val sourceLabel = detailsBeforeApprove.sourceAppLabel
                ?: session.config.initiatorPackageName
                ?: context.getString(R.string.installer_label_unknown)
            val message = context.getString(R.string.install_confirm_approved_toast, sourceLabel)
            val emitted = session.toastEvents.tryEmit(message)
            Timber.d("[id=${this.sessionId}] Approve success toast emitted=$emitted")
        }

        val isSelfSession = detailsBeforeApprove.isSelfSession

        if (!isSelfSession) {
            // For external apps, approving/denying the session is the end of our job.
            session.close()
        } else {
            // For our own installations, we need to wait for the system callback.
            if (granted) {
                // Restore the Installing UI while we wait for LocalIntentReceiver.
                val current = detailsBeforeApprove.currentProgress
                val total = detailsBeforeApprove.totalProgress
                val label = detailsBeforeApprove.appLabel.toString()

                session.progress.emit(
                    ProgressEntity.Installing(
                        current = current,
                        total = total,
                        appLabel = label,
                        writeProgress = 1f,
                        phase = InstallPhase.INSTALLING,
                    ),
                )
            } else {
                // DO NOT emit InstallFailed manually here!
                // The system will abort the session and send an INSTALL_FAILED_ABORTED intent
                // to our LocalIntentReceiver. The suspended ProcessInstallationUseCase will catch it,
                // throw the correct InstallException, update session.error, and naturally emit InstallFailed.
                Timber.d("[id=$sessionId] Self-session rejected. Waiting for system abort callback to trigger InstallException.")
            }
        }
    }

    private suspend fun handleReboot(reason: String) {
        Timber.d("[id=$sessionId] handleReboot: Starting cleanup before reboot.")
        val systemUseRoot =
            deviceCapabilityProvider.isSystemApp &&
                appSettingsRepo.getBoolean(BooleanSetting.AlwaysUseRootInSystem, false).first()
        if (systemUseRoot) session.config = session.config.copy(authorizer = Authorizer.Root)
        // Execute cleanup immediately
        // Call clearCache() explicitly to ensure temporary files are removed
        // before the system goes down
        clearCache()

        Timber.d("[id=$sessionId] handleReboot: Cleanup finished. Executing reboot command.")

        // Execute the reboot command
        withContext(Dispatchers.IO) {
            val cmd = when (reason) {
                "ksud_soft_reboot" -> {
                    "ksud soft-reboot"
                }

                "recovery" -> {
                    // KEYCODE_POWER = 26. Hides incorrect "Factory data reset" message in recovery
                    "input keyevent 26 ; svc power reboot $reason || reboot $reason"
                }

                else -> {
                    val reasonArg = if (reason.isNotEmpty()) " $reason" else ""
                    "svc power reboot$reasonArg || reboot$reasonArg"
                }
            }

            val commandArray = arrayOf("sh", "-c", cmd)

            shellExecutionProvider.executeCommandArray(session.config, commandArray)
        }

        session.progress.emit(ProgressEntity.Finish)
    }

    private fun resetState() {
        session.error = Throwable()
        session.config = default
        session.sourceUris = emptyList()
        session.referrerUri = null
        session.data = emptyList()
        session.analysisResults = emptyList()
        session.progress.tryEmit(ProgressEntity.Ready)
    }

    private suspend fun clearCache() {
        Timber.d("[id=$sessionId] clearCacheDirectory: Clearing cache...")

        // 1. Clear file system trackers
        sourceResolver.getTrackedCloseables().forEach { val _ = runCatching { it.close() } }

        // 2. Clear physical cache files
        val _ = File(cacheDirectory).runCatching {
            if (exists()) deleteRecursively()
        }

        // 3. Use UseCase to clear memory icon cache for this specific session
        clearAppIconCache(sessionId = sessionId)

        // 4. Ensure the global system cache is also refreshed
        val lastProgress = session.progress.replayCache.firstOrNull()
        when (lastProgress) {
            is ProgressEntity.InstallSuccess, is ProgressEntity.UninstallSuccess -> {
                session.analysisResults.firstOrNull()?.packageName?.let {
                    clearAppIconCache(packageName = it)
                }
            }

            is ProgressEntity.InstallCompleted -> {
                session.multiInstallResults
                    .filter { it.success }
                    .forEach { result ->
                        clearAppIconCache(packageName = result.entity.app.packageName)
                    }
            }

            else -> {}
        }
    }

    private fun installMetadata(): InstallMetadata = InstallMetadata(
        sourceUris = session.sourceUris,
        referrerUri = session.referrerUri,
        operationSessionKey = session.id,
        onPlatformSessionActiveChanged = session::setPlatformSessionActive,
    )

    private val InstallMode.isNotification get() = this == InstallMode.Notification || this == InstallMode.AutoNotification

    private companion object {
        const val INVALID_UID = -1
    }
}

internal suspend fun executeSingleInstall(
    session: InstallerSessionRepository,
    triggerAuth: Boolean,
    background: Boolean,
    authenticate: suspend () -> Unit,
    performInstall: suspend () -> Unit,
) {
    if (triggerAuth) {
        authenticate()
    }
    if (background) {
        session.background(true)
    }
    session.moduleLog = emptyList()
    performInstall()
}

/**
 * Delays an immediate authorizer failure on a retry.
 *
 * Session progress keeps only the latest state, so a failure within a few milliseconds replaces
 * the installing state before it is shown and the retry looks like it did nothing.
 */
internal suspend fun keepRetryVisible(
    isRetry: Boolean,
    timeSource: TimeSource = TimeSource.Monotonic,
    install: suspend () -> Unit,
) {
    val startedAt = timeSource.markNow()
    try {
        install()
    } catch (error: Exception) {
        if (isRetry && error.isAuthorizerUnavailable()) {
            delay(MIN_RETRY_VISIBLE_DURATION - startedAt.elapsedNow())
        }
        throw error
    }
}

private val MIN_RETRY_VISIBLE_DURATION = 500.milliseconds

internal fun shouldRequireInstallBiometricAuth(
    globalMode: BiometricAuthMode,
    configRequireBiometricAuth: Boolean,
): Boolean = when (globalMode) {
    BiometricAuthMode.Disable -> false
    BiometricAuthMode.Enable -> true
    BiometricAuthMode.FollowConfig -> configRequireBiometricAuth
}

/**
 * Decides whether a session is approved without asking the user.
 *
 * The confirmation caller is usually unknown: the platform has no API for it before Android 14 and
 * hides it afterwards unless the caller shares its identity. The installer recorded in the session
 * is enough in that case. The profile is matched against it, and the system only lets apps holding
 * INSTALL_PACKAGES record a package other than their own. Without it the profile comes from the
 * spoofable referrer, so the user has to decide. Pre-approval always needs a verified caller.
 *
 * A known caller that does not own the session is rejected before this point.
 */
internal fun shouldAutoApproveSession(
    requestType: ConfirmationRequestType,
    isCallerVerified: Boolean,
    installerPackageName: String?,
    configAutoApproveSession: Boolean,
): Boolean = configAutoApproveSession &&
    (isCallerVerified || requestType != ConfirmationRequestType.PRE_APPROVAL && !installerPackageName.isNullOrBlank())

/**
 * Session confirmation requires biometric auth only for manual approvals of external sessions.
 * Self sessions were already authenticated when InstallerX started the install.
 */
internal fun shouldRequireSessionConfirmationBiometricAuth(
    granted: Boolean,
    triggerAuth: Boolean,
    isSelfSession: Boolean,
    globalMode: BiometricAuthMode,
    configRequireBiometricAuth: Boolean,
): Boolean = granted &&
    triggerAuth &&
    !isSelfSession &&
    shouldRequireInstallBiometricAuth(globalMode, configRequireBiometricAuth)
