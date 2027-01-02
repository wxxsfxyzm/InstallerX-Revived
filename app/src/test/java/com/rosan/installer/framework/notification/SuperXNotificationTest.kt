// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2027 InstallerX Revived contributors
package com.rosan.installer.framework.notification

import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.domain.session.model.ProgressEntity
import com.rosan.installer.framework.notification.builder.islandPercent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class SuperXNotificationTest {
    @Test
    fun `progress and card percentage stay in sync during scene registration`() = runTest {
        val writing = ProgressEntity.Installing(writeProgress = 0.1f)
        val updates = listOf(
            writing.copy(writeProgress = 0.2f) to 20,
            writing.copy(writeProgress = 1f, phase = InstallPhase.INSTALLING) to 100,
        )
        for ((next, percent) in updates) {
            var current = writing
            launch {
                delay(100)
                current = next
            }

            val prepared = prepareSuperXNotification(
                pending = writing,
                currentProgress = { current },
                register = {
                    delay(500)
                    true
                },
                build = { checkNotNull(it.islandPercent()) },
            )

            assertEquals(next to percent, prepared)
        }
    }

    @Test
    fun `a pending card cannot replace a new package or result after registration`() {
        val pending = ProgressEntity.Installing(total = 2, appLabel = "First", writeProgress = 0.1f)
        val replacements = listOf(
            pending.copy(current = 2),
            pending.copy(appLabel = "Next"),
            pending.copy(total = 3),
            ProgressEntity.InstallSuccess,
            ProgressEntity.Finish,
            null,
        )
        for (next in replacements) {
            var current: ProgressEntity? = pending
            val prepared = prepareSuperXNotification(
                pending = pending,
                currentProgress = { current },
                register = {
                    current = next
                    true
                },
                build = { it },
            )
            assertNull(prepared, "Next state: $next")
        }
    }
}
