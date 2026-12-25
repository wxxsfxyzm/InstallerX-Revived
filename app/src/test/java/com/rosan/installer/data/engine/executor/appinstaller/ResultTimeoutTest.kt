// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.executor.appinstaller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ResultTimeoutTest {
    @Test
    fun `missing result is not reported as a cancellation`() = runTest {
        assertNull(receiveWithin(5.minutes, Channel<String>()))
    }

    @Test
    fun `result in time is returned`() = runTest {
        val channel = Channel<String>(Channel.BUFFERED)
        channel.send("done")
        assertEquals("done", receiveWithin(5.minutes, channel))
    }

    @Test
    fun `user cancellation still cancels the wait`() = runTest {
        var completed = false
        val job = launch {
            receiveWithin(5.minutes, Channel<String>())
            completed = true
        }
        runCurrent()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertTrue(!completed)
    }
}
