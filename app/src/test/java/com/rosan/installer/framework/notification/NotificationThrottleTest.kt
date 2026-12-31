// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification

import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationThrottleTest {
    private val islandStyles = listOf(NotificationStyle.MI_ISLAND)

    @Test
    fun `module output needs a changed line after 500 ms`() {
        val first = ProgressEntity.InstallingModule(listOf("extracting"))
        val next = ProgressEntity.InstallingModule(listOf("extracting", "installing"))
        for (style in islandStyles) {
            val throttle = NotificationThrottle()
            throttle.record(ProgressEntity.InstallAnalysing, 1000)
            assertFalse(throttle.shouldNotify(first, style, 1500), style.name)
            assertTrue(throttle.shouldNotify(first, style, 1501), style.name)

            throttle.record(first, 1501)
            assertFalse(throttle.shouldNotify(first, style, 2002), style.name)
            assertTrue(throttle.shouldNotify(next, style, 2002), style.name)
        }
    }

    @Test
    fun `islands show the next package immediately`() {
        val throttle = NotificationThrottle()
        val first = ProgressEntity.Installing(total = 2)
        throttle.record(first, 1000)
        for (style in islandStyles) {
            assertFalse(throttle.shouldNotify(first, style, 1001), style.name)
            assertTrue(throttle.shouldNotify(first.copy(current = 2), style, 1001), style.name)
        }
    }

    @Test
    fun `a pending notification can follow byte updates but cannot replace a new package or result`() {
        val pending = ProgressEntity.Installing(total = 2, appLabel = "First", writeProgress = 0.1f)
        assertTrue(pending.matchesNotificationStage(pending.copy(writeProgress = 0.2f)))
        assertFalse(pending.matchesNotificationStage(pending.copy(current = 2)))
        assertFalse(pending.matchesNotificationStage(pending.copy(appLabel = "Next")))
        assertFalse(pending.matchesNotificationStage(pending.copy(total = 3)))
        assertFalse(pending.matchesNotificationStage(ProgressEntity.InstallSuccess))
        assertFalse(pending.matchesNotificationStage(ProgressEntity.Finish))
    }

    @Test
    fun `islands show stage transitions and results immediately without repeating a prompt`() {
        val stages = listOf(
            ProgressEntity.InstallResolving,
            ProgressEntity.InstallAnalysing,
            ProgressEntity.InstallAnalysedSuccess,
            ProgressEntity.InstallWaitingUnknownSource,
            ProgressEntity.InstallFailed,
            ProgressEntity.InstallSuccess,
            ProgressEntity.InstallCompleted(emptyList()),
        )
        for (style in islandStyles) {
            val throttle = NotificationThrottle()
            for (stage in stages) {
                assertTrue(throttle.shouldNotify(stage, style, 1000), "$style $stage")
                throttle.record(stage, 1000)
                assertFalse(throttle.shouldNotify(stage, style, 1001), "$style $stage")
            }
            assertFalse(throttle.shouldNotify(stages.last(), style, 1600), style.name)
            throttle.clear()
            assertTrue(throttle.shouldNotify(stages.last(), style, 1601), style.name)
        }
    }

    @Test
    fun `islands throttle byte progress until the interval and threshold are reached`() {
        val installing = ProgressEntity.Installing(writeProgress = 0f)
        for (style in islandStyles) {
            val throttle = NotificationThrottle()
            throttle.record(installing, 1000)
            assertFalse(throttle.shouldNotify(installing.copy(writeProgress = 0.03f), style, 1499), style.name)
            assertFalse(throttle.shouldNotify(installing.copy(writeProgress = 0.029f), style, 1500), style.name)
            assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.03f), style, 1500), style.name)

            throttle.record(installing.copy(writeProgress = 0.98f), 1500)
            assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.99f), style, 2000), style.name)
            assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.97f), style, 2000), style.name)
        }
    }

    @Test
    fun `only live activity animates installation without byte progress`() {
        val throttle = NotificationThrottle()
        val installing = ProgressEntity.Installing()
        throttle.record(installing, 1000)

        for (style in islandStyles + NotificationStyle.STANDARD) {
            assertFalse(throttle.shouldNotify(installing, style, 1501), style.name)
        }
        assertFalse(throttle.shouldNotify(installing, NotificationStyle.LIVE_ACTIVITY, 1499))
        assertTrue(throttle.shouldNotify(installing, NotificationStyle.LIVE_ACTIVITY, 1500))
    }
}
