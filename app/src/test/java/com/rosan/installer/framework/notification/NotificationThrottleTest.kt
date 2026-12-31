// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.framework.notification

import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationThrottleTest {
    private val islandStyle = NotificationStyle.VIVO_ISLAND

    @Test
    fun `module output needs a changed line after 500 ms`() {
        val throttle = NotificationThrottle()
        val first = ProgressEntity.InstallingModule(listOf("extracting"))
        val next = ProgressEntity.InstallingModule(listOf("extracting", "installing"))

        throttle.record(ProgressEntity.InstallAnalysing, 1000)
        assertFalse(throttle.shouldNotify(first, islandStyle, 1500))
        assertTrue(throttle.shouldNotify(first, islandStyle, 1501))

        throttle.record(first, 1501)
        assertFalse(throttle.shouldNotify(first, islandStyle, 2002))
        assertTrue(throttle.shouldNotify(next, islandStyle, 2002))
    }

    @Test
    fun `the next package is shown immediately`() {
        val throttle = NotificationThrottle()
        val first = ProgressEntity.Installing(total = 2)
        throttle.record(first, 1000)

        assertFalse(throttle.shouldNotify(first, islandStyle, 1001))
        assertTrue(throttle.shouldNotify(first.copy(current = 2), islandStyle, 1001))
    }

    @Test
    fun `stage changes are immediate and duplicate results are suppressed`() {
        val throttle = NotificationThrottle()
        val stages = listOf(
            ProgressEntity.InstallResolving,
            ProgressEntity.InstallAnalysing,
            ProgressEntity.InstallAnalysedSuccess,
            ProgressEntity.InstallWaitingUnknownSource,
            ProgressEntity.InstallFailed,
            ProgressEntity.InstallSuccess,
            ProgressEntity.InstallCompleted(emptyList()),
        )
        for (stage in stages) {
            assertTrue(throttle.shouldNotify(stage, islandStyle, 1000), stage.toString())
            throttle.record(stage, 1000)
            assertFalse(throttle.shouldNotify(stage, islandStyle, 1001), stage.toString())
        }
        assertFalse(throttle.shouldNotify(stages.last(), islandStyle, 1600))
        throttle.clear()
        assertTrue(throttle.shouldNotify(stages.last(), islandStyle, 1601))
    }

    @Test
    fun `preparation updates wait for the interval and skip backwards progress`() {
        val throttle = NotificationThrottle()
        val first = ProgressEntity.InstallPreparing(0f)
        val next = ProgressEntity.InstallPreparing(0.03f)

        throttle.record(first, 1000)
        assertFalse(throttle.shouldNotify(next, islandStyle, 1499))
        assertTrue(throttle.shouldNotify(next, islandStyle, 1500))

        throttle.record(next, 1500)
        assertFalse(throttle.shouldNotify(first, islandStyle, 2000))
        assertTrue(throttle.shouldNotify(ProgressEntity.InstallPreparing(-1f), islandStyle, 2000))
    }

    @Test
    fun `byte progress updates wait for the interval and threshold`() {
        val throttle = NotificationThrottle()
        val installing = ProgressEntity.Installing(writeProgress = 0f)

        throttle.record(installing, 1000)
        assertFalse(throttle.shouldNotify(installing.copy(writeProgress = 0.03f), islandStyle, 1499))
        assertFalse(throttle.shouldNotify(installing.copy(writeProgress = 0.029f), islandStyle, 1500))
        assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.03f), islandStyle, 1500))

        throttle.record(installing.copy(writeProgress = 0.98f), 1500)
        assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.99f), islandStyle, 2000))
        assertTrue(throttle.shouldNotify(installing.copy(writeProgress = 0.97f), islandStyle, 2000))
    }

    @Test
    fun `only live activity animates installation without byte progress`() {
        val throttle = NotificationThrottle()
        val installing = ProgressEntity.Installing()
        throttle.record(installing, 1000)

        assertFalse(throttle.shouldNotify(installing, NotificationStyle.LIVE_ACTIVITY, 1499))
        for (style in NotificationStyle.entries) {
            assertEquals(style == NotificationStyle.LIVE_ACTIVITY, throttle.shouldNotify(installing, style, 1500), style.name)
        }
    }
}
