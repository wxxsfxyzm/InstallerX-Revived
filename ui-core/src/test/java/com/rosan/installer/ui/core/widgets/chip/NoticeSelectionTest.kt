// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.core.widgets.chip

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NoticeSelectionTest {
    @Test
    fun `open dialog resolves the latest matching notice`() {
        val stale = NoticeModel("arm64-v8a", "Native libraries: arm64-v8a", Color.Blue)
        val live = stale.copy(
            fullDescription = "Native libraries: arm64-v8a\n\nThe installed app runs with armeabi-v7a.",
        )
        val notices = listOf(
            NoticeModel("SDK", "System SDK lower than app requires", Color.Red),
            live,
        )

        assertEquals(live, notices.resolveLiveNotice(stale))
        assertEquals(
            "Native libraries: arm64-v8a\n\nThe installed app runs with armeabi-v7a.",
            notices.resolveLiveNotice(stale)?.fullDescription,
        )
    }

    @Test
    fun `dialog selection closes when the matching notice disappears`() {
        val selected = NoticeModel("arm64-v8a", "Native libraries: arm64-v8a", Color.Blue)
        assertNull(emptyList<NoticeModel>().resolveLiveNotice(selected))
        assertNull(
            listOf(NoticeModel("SDK", "System SDK lower than app requires", Color.Red))
                .resolveLiveNotice(selected),
        )
        assertNull(listOf(selected).resolveLiveNotice(null))
    }
}
