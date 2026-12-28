// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SplitPermissionRulesProviderImplTest {
    @Test
    fun `platform split target sdk treats missing and development values as unlimited`() {
        assertNull(platformSplitTargetSdk(null))
        assertNull(platformSplitTargetSdk(0))
        assertNull(platformSplitTargetSdk(PLATFORM_SPLIT_NO_TARGET_SDK))
        assertNull(platformSplitTargetSdk(Int.MAX_VALUE))
        assertEquals(29, platformSplitTargetSdk(29))
        assertEquals(36, platformSplitTargetSdk(36))
    }
}
