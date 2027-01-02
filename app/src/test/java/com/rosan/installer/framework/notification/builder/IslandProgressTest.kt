// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification.builder

import com.rosan.installer.domain.session.model.ProgressEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IslandProgressTest {
    @Test
    fun `unknown preparation progress differs from zero`() {
        assertNull(ProgressEntity.InstallPreparing(-1f).islandPercent())
        assertEquals(0, ProgressEntity.InstallPreparing(0f).islandPercent())
    }

    @Test
    fun `batch progress includes completed packages through installation`() {
        val second = ProgressEntity.Installing(current = 2, total = 4)
        assertEquals(25, second.islandPercent())
        assertEquals(37, second.copy(writeProgress = 0.5f).islandPercent())
        assertEquals(100, second.copy(current = 4, writeProgress = 1f).islandPercent())
    }
}
