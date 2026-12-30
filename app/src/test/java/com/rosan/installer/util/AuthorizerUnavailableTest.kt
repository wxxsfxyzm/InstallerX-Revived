// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.util

import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthorizerUnavailableTest {
    @Test
    fun `every unavailable authorizer can be retried`() {
        val retryable = PrivilegedErrorType.entries - PrivilegedErrorType.CUSTOM_AUTHORIZER_EMPTY
        for (type in retryable) {
            assertTrue(PrivilegedException(type).isAuthorizerUnavailable(), type.name)
        }
    }

    @Test
    fun `exhausted smart authorization can be retried`() {
        assertTrue(InstallException(InstallErrorType.ALL_AUTHORIZERS_FAILED, "").isAuthorizerUnavailable())
    }

    @Test
    fun `other failures are not authorizer failures`() {
        assertFalse(PrivilegedException(PrivilegedErrorType.CUSTOM_AUTHORIZER_EMPTY).isAuthorizerUnavailable())
        assertFalse(InstallException(InstallErrorType.INVALID_APK, "").isAuthorizerUnavailable())
        assertFalse(IllegalStateException("other").isAuthorizerUnavailable())
    }

    @Test
    fun `system rejection is retryable but does not mean the authorizer is unavailable`() {
        val rejected = InstallException(InstallErrorType.USER_RESTRICTED, "")
        assertTrue(rejected.isInstallRetryable())
        assertFalse(rejected.isAuthorizerUnavailable())
    }

    @Test
    fun `only transient failures are retryable`() {
        assertTrue(PrivilegedException(PrivilegedErrorType.SHIZUKU_NOT_WORK).isInstallRetryable())
        assertFalse(InstallException(InstallErrorType.UPDATE_INCOMPATIBLE, "").isInstallRetryable())
        assertFalse(InstallException(InstallErrorType.VERSION_DOWNGRADE, "").isInstallRetryable())
    }
}
