// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.notification

import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationStyleOptionsTest {
    private val vivoIsland = NotificationSettingsState(currentStyle = NotificationStyle.VIVO_ISLAND, supportsVivoIsland = true)

    @Test
    fun `restoring an unsupported island falls back to standard notifications`() {
        for (style in listOf(NotificationStyle.MI_ISLAND, NotificationStyle.VIVO_ISLAND)) {
            val state = NotificationSettingsState(currentStyle = style)

            assertEquals(listOf(NotificationStyle.STANDARD), state.styleOptions)
            assertEquals(NotificationStyle.STANDARD, state.selectedStyle)
            assertFalse(state.showVivoIslandBypass)
        }
    }

    @Test
    fun `restored islands stay selected when live activity is available`() {
        val miIsland = NotificationSettingsState(currentStyle = NotificationStyle.MI_ISLAND, supportsMiIsland = true)
        for (state in listOf(miIsland, vivoIsland)) {
            val withLiveActivity = state.copy(supportsLiveActivity = true)

            assertEquals(state.currentStyle, state.selectedStyle)
            assertEquals(state.currentStyle, withLiveActivity.selectedStyle)
            assertEquals(
                listOf(NotificationStyle.STANDARD, NotificationStyle.LIVE_ACTIVITY, state.currentStyle),
                withLiveActivity.styleOptions,
            )
        }
    }

    @Test
    fun `only Root and Shizuku enable the bypass for regular apps`() {
        for (authorizer in Authorizer.entries) {
            val state = vivoIsland.copy(authorizer = authorizer)
            val allowed = authorizer == Authorizer.Root || authorizer == Authorizer.Shizuku

            assertEquals(allowed, state.vivoIslandBypassEnabled, authorizer.name)
        }
    }

    @Test
    fun `bypass can be disabled after losing authorization`() {
        val state = vivoIsland.copy(vivoIslandBypassRestriction = true)

        assertTrue(state.showVivoIslandBypass)
        assertTrue(state.vivoIslandBypassEnabled)
    }

    @Test
    fun `system apps can opt into scene registration without a global authorizer`() {
        val state = vivoIsland.copy(isSystemApp = true)

        assertTrue(state.showVivoIslandBypass)
        assertTrue(state.vivoIslandBypassEnabled)
    }
}
