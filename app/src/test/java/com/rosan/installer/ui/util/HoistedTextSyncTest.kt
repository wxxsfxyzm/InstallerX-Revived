// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HoistedTextSyncTest {
    @Test
    fun `initial field text is not reported`() {
        val sync = HoistedTextSync(initialText = "abc")

        assertFalse(sync.onFieldText("abc"))
        assertNull(sync.onOwnerValue("abc", fieldText = "abc"))
    }

    @Test
    fun `user edits are reported`() {
        val sync = HoistedTextSync(initialText = "")
        sync.onFieldText("")

        assertTrue(sync.onFieldText("a"))
        assertTrue(sync.onFieldText("ab"))
    }

    @Test
    fun `late echo does not overwrite newer input`() {
        val sync = HoistedTextSync(initialText = "")
        sync.onFieldText("")
        sync.onFieldText("a")
        sync.onFieldText("ab")

        assertNull(sync.onOwnerValue("a", fieldText = "ab"))
        assertNull(sync.onOwnerValue("ab", fieldText = "ab"))
    }

    @Test
    fun `conflated echo drops older pending edits`() {
        val sync = HoistedTextSync(initialText = "")
        sync.onFieldText("")
        sync.onFieldText("a")
        sync.onFieldText("ab")

        // The owner only emits the latest value.
        assertNull(sync.onOwnerValue("ab", fieldText = "ab"))
        // An older value arriving afterwards is a real change, not an echo.
        assertEquals("a", sync.onOwnerValue("a", fieldText = "ab"))
    }

    @Test
    fun `external change replaces the text without being reported back`() {
        val sync = HoistedTextSync(initialText = "")
        sync.onFieldText("")
        sync.onFieldText("query")
        sync.onOwnerValue("query", fieldText = "query")

        assertEquals("", sync.onOwnerValue("", fieldText = "query"))
        assertFalse(sync.onFieldText(""))
        assertTrue(sync.onFieldText("q"))
    }

    @Test
    fun `typing right after an external change is still reported`() {
        val sync = HoistedTextSync(initialText = "")
        sync.onFieldText("")
        sync.onOwnerValue("loaded", fieldText = "")

        // The field changed again before the programmatic text was observed.
        assertTrue(sync.onFieldText("loadedx"))
    }

    @Test
    fun `typing back to an earlier text is reported`() {
        val sync = HoistedTextSync(initialText = "a")
        sync.onFieldText("a")
        sync.onFieldText("ab")
        sync.onOwnerValue("ab", fieldText = "ab")

        assertTrue(sync.onFieldText("a"))
    }
}
