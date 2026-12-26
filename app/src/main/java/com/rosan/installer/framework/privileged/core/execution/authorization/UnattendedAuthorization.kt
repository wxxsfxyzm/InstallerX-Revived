// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.privileged.core.execution.authorization

import android.content.Context
import android.content.pm.PackageManager
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.installer.BuildConfig
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import com.rosan.installer.domain.settings.model.config.Authorizer
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.sui.Sui

private val SHIZUKU_BINDER_TIMEOUT = 2.seconds
private val SHIZUKU_BINDER_POLL_INTERVAL = 50.milliseconds

/**
 * Throws [PrivilegedException] when Shizuku or Dhizuku is not running or not granted yet, without
 * opening a permission dialog.
 *
 * Call this before a privileged operation nobody is watching. The regular path would open the
 * dialog and block until it is answered, holding the shared recycler lock meanwhile. The other
 * authorizers have no state to query up front and always pass.
 */
suspend fun requireGrantedWithoutPrompt(context: Context, authorizer: Authorizer) {
    when (authorizer) {
        Authorizer.Shizuku -> requireGranted(PrivilegedErrorType.SHIZUKU_NOT_WORK, authorizer) {
            Sui.init(BuildConfig.APPLICATION_ID)
            awaitShizukuBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }

        Authorizer.Dhizuku -> requireGranted(PrivilegedErrorType.DHIZUKU_NOT_WORK, authorizer) {
            Dhizuku.init(context) && Dhizuku.isPermissionGranted()
        }

        else -> Unit
    }
}

/** Shizuku delivers its binder asynchronously, so a process that has just started may not have it yet. */
private suspend fun awaitShizukuBinder(): Boolean = withTimeoutOrNull(SHIZUKU_BINDER_TIMEOUT) {
    while (!Shizuku.pingBinder()) delay(SHIZUKU_BINDER_POLL_INTERVAL)
    true
} ?: false

private inline fun requireGranted(errorType: PrivilegedErrorType, authorizer: Authorizer, isGranted: () -> Boolean) {
    val granted = try {
        isGranted()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw PrivilegedException(errorType, cause = e)
    }
    if (!granted) throw PrivilegedException(errorType, "$authorizer is not running or not granted.")
}
