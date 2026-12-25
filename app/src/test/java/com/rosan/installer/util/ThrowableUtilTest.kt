// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.util

import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThrowableUtilTest {
    @Test
    fun `shizuku not work error is recognised for the retry button`() {
        val shizukuError = PrivilegedException(
            PrivilegedErrorType.SHIZUKU_NOT_WORK,
            "Shizuku service is not running (ping failed).",
        )
        assertTrue(shizukuError.hasErrorType(PrivilegedErrorType.SHIZUKU_NOT_WORK))
        assertFalse(shizukuError.hasErrorType(PrivilegedErrorType.DHIZUKU_NOT_WORK))
        assertFalse(Throwable("boom").hasErrorType(PrivilegedErrorType.SHIZUKU_NOT_WORK))
    }
}
