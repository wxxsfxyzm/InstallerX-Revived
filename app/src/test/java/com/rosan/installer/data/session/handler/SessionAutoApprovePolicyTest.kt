// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.session.handler

import com.rosan.installer.domain.session.model.ConfirmationRequestType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionAutoApprovePolicyTest {
    @Test
    fun `unknown caller is approved through the installer recorded in the session`() {
        assertTrue(autoApproves(isCallerVerified = false, installerPackageName = "com.example.store"))
    }

    @Test
    fun `unknown caller without a recorded installer needs a user decision`() {
        assertFalse(autoApproves(isCallerVerified = false, installerPackageName = null))
        assertFalse(autoApproves(isCallerVerified = false, installerPackageName = ""))
    }

    @Test
    fun `pre-approval is approved only for a verified caller`() {
        assertFalse(autoApproves(isCallerVerified = false, requestType = ConfirmationRequestType.PRE_APPROVAL))
        assertTrue(autoApproves(isCallerVerified = true, requestType = ConfirmationRequestType.PRE_APPROVAL))
    }

    @Test
    fun `verified caller is approved without a recorded installer`() {
        assertTrue(autoApproves(isCallerVerified = true, installerPackageName = null))
    }

    @Test
    fun `disabled profile option or platform policy always needs a user decision`() {
        for (isCallerVerified in listOf(true, false)) {
            assertFalse(autoApproves(isCallerVerified = isCallerVerified, configAutoApproveSession = false))
            assertFalse(autoApproves(isCallerVerified = isCallerVerified, respectPlatformInstallPolicy = true))
        }
    }

    private fun autoApproves(
        isCallerVerified: Boolean,
        requestType: ConfirmationRequestType = ConfirmationRequestType.INSTALL,
        installerPackageName: String? = "com.example.store",
        configAutoApproveSession: Boolean = true,
        respectPlatformInstallPolicy: Boolean = false,
    ): Boolean = shouldAutoApproveSession(
        requestType = requestType,
        isCallerVerified = isCallerVerified,
        installerPackageName = installerPackageName,
        configAutoApproveSession = configAutoApproveSession,
        respectPlatformInstallPolicy = respectPlatformInstallPolicy,
    )
}
