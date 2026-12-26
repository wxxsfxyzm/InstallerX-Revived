// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.framework.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rosan.installer.R
import com.rosan.installer.core.app.DefaultInstallerActions.ACTION_SET_DEFAULT_INSTALLER
import com.rosan.installer.core.app.DefaultInstallerActions.EXTRA_LOCK
import com.rosan.installer.core.exception.InstallerException
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.usecase.GetSmartAuthorizerCandidatesUseCase
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.provider.PrivilegedProvider
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.framework.privileged.core.execution.authorization.requireGrantedWithoutPrompt
import com.rosan.installer.util.getErrorMessage
import com.rosan.installer.util.toast
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

/**
 * Exported entry point for locking or unlocking InstallerX as the default installer, so external
 * automation can restore the lock without going through the UI.
 *
 * Guarded by android.permission.DUMP in the manifest. A custom permission would leave this
 * unreachable, since callers can only hold one by declaring it in their own manifest, which the
 * shell UID and third-party automation cannot do.
 */
class DefaultInstallerReceiver :
    BroadcastReceiver(),
    KoinComponent {
    private val appSettingsRepo by inject<AppSettingsRepository>()
    private val privilegedProvider by inject<PrivilegedProvider>()
    private val capabilityProvider by inject<DeviceCapabilityProvider>()
    private val getSmartAuthorizerCandidates by inject<GetSmartAuthorizerCandidatesUseCase>()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_DEFAULT_INSTALLER) {
            Timber.w("Received an intent with unexpected action: ${intent.action}")
            return
        }

        val lock = intent.requestedLockState()
        if (lock == null) {
            Timber.w("Ignoring a request without a boolean \"$EXTRA_LOCK\" extra.")
            context.toast(R.string.default_installer_missing_lock_extra)
            return
        }

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            // The privileged calls block their thread, so cancellation cannot interrupt them. The attempt
            // runs detached and the timeout bounds only the waiting, which keeps this broadcast on time.
            val attempt = attemptScope.async { attemptMutex.withLock { applyLockState(context, lock) } }
            try {
                withTimeout(REQUEST_TIMEOUT) { attempt.await() }
            } catch (e: TimeoutCancellationException) {
                Timber.w("No authorizer answered before the broadcast window closed.")
                context.toastFailure(NoAuthorizerResponseException())
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Timber.e(t, "Failed to change the default installer lock state.")
                context.toastFailure(t)
            } finally {
                // Keeps a timed out attempt from trying further authorizers, or from starting at all if
                // it is still queued.
                attempt.cancel()
                // finish() has to run even when the refresh below fails, otherwise the goAsync
                // broadcast stays pending until the system times it out.
                runCatching { capabilityProvider.refreshPrivilegeStatus() }
                    .onFailure { Timber.w(it, "Failed to refresh the capability state.") }
                pendingResult.finish()
            }
        }
    }

    private suspend fun applyLockState(context: Context, lock: Boolean) {
        val prefs = appSettingsRepo.preferencesFlow.first()

        // Mirrors the guard on the in-app buttons: once a third-party Xposed module is declared as
        // forcing the takeover, there is nothing left for the app to lock or unlock.
        if (prefs.userSetLSPosedActive) {
            Timber.i("Xposed module manages the default installer; ignoring the request.")
            context.toastOnMain(context.getString(R.string.default_installer_lsposed_managed))
            return
        }

        // isDefaultInstaller short-circuits to true while the provider's Xposed flag is set, and that
        // flag is a mirror the settings screen keeps in sync rather than a live reading. Aligning it
        // with the preference just read keeps the check further down a real readback: a mirror left
        // over from an earlier state would otherwise let the check pass without reading anything.
        capabilityProvider.isLSPosedActive = prefs.userSetLSPosedActive

        // Empty when smart authorization is off. The profile's own authorizer is then the only one, as
        // it is for the home page buttons.
        val requestedAuthorizers = getSmartAuthorizerCandidates(
            ConfigModel.default.copy(
                authorizer = prefs.authorizer,
                customizeAuthorizer = prefs.customizeAuthorizer,
            ),
        ).ifEmpty { listOf(prefs.authorizer) }

        // Authorizer.None only acts when the app runs as the system package installer; without that it
        // returns without doing anything, so leaving it in would credit a success that never happened.
        // The buttons are disabled outright in that case, so this matches them too.
        val candidates = requestedAuthorizers.filter {
            it != Authorizer.None || capabilityProvider.isSystemApp
        }

        var lastFailure: Throwable = NoUsableAuthorizerException()
        for (authorizer in candidates) {
            try {
                requireGrantedWithoutPrompt(context, authorizer)
                privilegedProvider.setDefaultInstaller(authorizer, prefs.customizeAuthorizer, lock)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Every failure has to advance to the next candidate. A broken Root setup surfaces
                // as IllegalStateException from ProcessHookRecycler rather than PrivilegedException,
                // and stopping there would skip the fallback this receiver exists for.
                lastFailure = e
                Timber.w(e, "Authorizer $authorizer unavailable, trying next candidate.")
                continue
            }

            // A normal return is not proof that the state changed: an unlock issued through a
            // weaker authorizer clears only the standard preferred activity and leaves a persistent
            // entry behind, so it would report success while the lock is still in place.
            if (capabilityProvider.isDefaultInstaller != lock) {
                lastFailure = LockStateUnchangedException(authorizer, lock)
                Timber.w("Authorizer $authorizer reported success, but the readback disagrees (lock=$lock).")
                continue
            }

            val state = if (lock) "locked" else "unlocked"
            Timber.i("Default installer $state with $authorizer by request.")
            if (authorizer != prefs.authorizer) {
                context.toastOnMain(
                    context.getString(
                        R.string.default_installer_changed_with,
                        context.getString(authorizer.displayNameRes),
                    ),
                )
            }
            return
        }

        throw lastFailure
    }

    /** Returns null when the extra is missing or not a boolean, so a mistyped unlock never locks. */
    private fun Intent.requestedLockState(): Boolean? {
        val value = getBooleanExtra(EXTRA_LOCK, false)
        return value.takeIf { it == getBooleanExtra(EXTRA_LOCK, true) }
    }

    private suspend fun Context.toastFailure(t: Throwable) {
        // This receiver's own failures already read as complete sentences, so wrapping them in the
        // generic failure line would only repeat the same thing twice.
        val message = if (t is ExportedActionFailure) {
            t.getErrorMessage(this)
        } else {
            getString(R.string.default_installer_change_failed, t.getErrorMessage(this))
        }
        toastOnMain(message)
    }

    private suspend fun Context.toastOnMain(message: CharSequence) {
        withContext(Dispatchers.Main) { toast(message) }
    }

    companion object {
        // Bounds how long a command waits, so the goAsync result is finished inside the broadcast window.
        private val REQUEST_TIMEOUT = 8.seconds

        // Attempts outlive the broadcast coroutine, because a blocked privileged call cannot be cancelled.
        private val attemptScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        // Keeps commands in order: a slow attempt must not apply its state after a newer one. A command
        // queued behind it times out and reports the failure.
        private val attemptMutex = Mutex()
    }
}

/**
 * Base for failures raised by this receiver. Their string resources are complete sentences, so they
 * are shown on their own instead of being wrapped in the generic failure line.
 */
private sealed class ExportedActionFailure(message: String) : InstallerException(message)

private class LockStateUnchangedException(authorizer: Authorizer, lock: Boolean) : ExportedActionFailure("Default installer lock state did not change after $authorizer (lock=$lock).") {
    override fun getStringResId() = R.string.default_installer_unchanged
}

private class NoUsableAuthorizerException : ExportedActionFailure("No authorizer candidate was available.") {
    override fun getStringResId() = R.string.default_installer_no_authorizer
}

private class NoAuthorizerResponseException : ExportedActionFailure("No authorizer answered in time.") {
    override fun getStringResId() = R.string.default_installer_timed_out
}
