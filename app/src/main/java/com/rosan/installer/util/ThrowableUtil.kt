// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.util

import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.core.exception.InstallerException
import com.rosan.installer.domain.engine.exception.AnalyseException
import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.exception.ModuleInstallException
import com.rosan.installer.domain.engine.model.error.AnalyseErrorType
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.engine.model.error.ModuleInstallErrorType
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import java.util.zip.ZipException

/**
 * Common implementation.
 *
 * A private helper function that serves as the single source of truth,
 * responsible for mapping a {@link Throwable} to its corresponding
 * string resource ID.
 *
 * @return The string resource ID defined in `R.string`.
 */
@StringRes
private fun Throwable.getStringRes() = when (this) {
    is InstallerException -> this.getStringResId()
    is ZipException -> R.string.exception_zip_exception
    is PackageManager.NameNotFoundException -> R.string.exception_package_manager_name_not_found
    else -> R.string.exception_install_failed_unknown
}

/**
 * Returns a user-friendly error message for this [Throwable]
 * in a Jetpack Compose environment.
 *
 * This is the Compose-specific API and should be used inside
 * composable functions.
 *
 * @receiver The [Throwable] to be converted into a readable message.
 * @return A localized error message string.
 *
 */
@Composable
fun Throwable.help() = stringResource(this.getStringRes())

/**
 * Returns a user-friendly error message for this [Throwable]
 * in a non-Compose environment.
 *
 * This function is intended for use in components such as
 * Service, BroadcastReceiver, or other framework classes
 * where Compose is not available.
 *
 * @receiver The [Throwable] to be converted into a readable message.
 * @param context The [Context] used to resolve the string resource.
 * @return A localized error message string.
 *
 */
fun Throwable.getErrorMessage(context: Context) = context.getString(this.getStringRes())

/**
 * Returns a [Boolean] indicating whether this [Throwable]
 * has a specific [InstallErrorType].
 *
 * @param types The [InstallErrorType] to check for.
 * @return `true` if the [InstallErrorType] is found, `false` otherwise.
 */
fun Throwable.hasErrorType(vararg types: InstallErrorType): Boolean = this is InstallException && this.errorType in types

/**
 * Returns a [Boolean] indicating whether this [Throwable]
 * has a specific [ModuleInstallErrorType].
 *
 * @param types The [ModuleInstallErrorType] to check for.
 * @return `true` if the [ModuleInstallErrorType] is found, `false` otherwise.
 */
fun Throwable.hasErrorType(vararg types: ModuleInstallErrorType): Boolean = this is ModuleInstallException && this.errorType in types

/**
 * Returns a [Boolean] indicating whether this [Throwable]
 * has a specific [AnalyseErrorType].
 *
 * @param types The [AnalyseErrorType] to check for.
 * @return `true` if the [AnalyseErrorType] is found, `false` otherwise.
 */
fun Throwable.hasErrorType(vararg types: AnalyseErrorType): Boolean = this is AnalyseException && this.errorType in types

/**
 * Returns a [Boolean] indicating whether this [Throwable]
 * has a specific [PrivilegedErrorType].
 *
 * @param types The [PrivilegedErrorType] to check for.
 * @return `true` if the [PrivilegedErrorType] is found, `false` otherwise.
 */
fun Throwable.hasErrorType(vararg types: PrivilegedErrorType): Boolean = this is PrivilegedException && this.errorType in types

/**
 * Returns whether the installation failed because no authorizer could be reached.
 *
 * The authorizer may become available later, so the same installation can be retried.
 */
fun Throwable.isAuthorizerUnavailable(): Boolean = hasErrorType(
    PrivilegedErrorType.APP_PROCESS_NOT_WORK,
    PrivilegedErrorType.DHIZUKU_DEAD_SERVICE,
    PrivilegedErrorType.DHIZUKU_NOT_WORK,
    PrivilegedErrorType.ROOT_NOT_WORK,
    PrivilegedErrorType.SHIZUKU_NOT_WORK,
) || hasErrorType(InstallErrorType.ALL_AUTHORIZERS_FAILED)

/**
 * Returns whether installing the same package again may succeed without changing any option.
 *
 * Besides an unavailable authorizer, the system may refuse an install only once,
 * for example when its own confirmation prompt was missed.
 */
fun Throwable.isInstallRetryable(): Boolean = isAuthorizerUnavailable() || hasErrorType(InstallErrorType.USER_RESTRICTED)
