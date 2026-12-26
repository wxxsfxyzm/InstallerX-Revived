// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.provider

import android.content.pm.PackageInfo
import android.os.Build
import kotlin.test.Test
import kotlin.test.assertEquals

class ImplicitRequestedPermissionsTest {
    @Test
    fun `implicit permission flags are ignored below API 34`() {
        val packageInfo = packageInfoWithImplicitVibrate()
        assertEquals(emptyList(), packageInfo.implicitRequestedPermissions(sdkInt = 33))
        assertEquals(emptyList(), packageInfo.implicitRequestedPermissions(sdkInt = 0))
    }

    @Test
    fun `implicit permission flags are read on API 34 and later`() {
        val packageInfo = packageInfoWithImplicitVibrate()
        assertEquals(
            listOf("android.permission.VIBRATE"),
            packageInfo.implicitRequestedPermissions(sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals(
            listOf("android.permission.VIBRATE"),
            packageInfo.implicitRequestedPermissions(sdkInt = 36),
        )
    }

    private fun packageInfoWithImplicitVibrate() = PackageInfo().apply {
        requestedPermissions = arrayOf(
            "android.permission.VIBRATE",
            "android.permission.INTERNET",
        )
        requestedPermissionsFlags = intArrayOf(
            PackageInfo.REQUESTED_PERMISSION_IMPLICIT,
            0,
        )
    }
}
