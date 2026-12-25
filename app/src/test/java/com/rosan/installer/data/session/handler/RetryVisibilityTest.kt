// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.session.handler

import com.rosan.installer.domain.engine.exception.InstallException
import com.rosan.installer.domain.engine.model.error.InstallErrorType
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class RetryVisibilityTest {
    private val unavailable = PrivilegedException(PrivilegedErrorType.SHIZUKU_NOT_WORK)

    private suspend fun TestScope.failAfter(isRetry: Boolean, millis: Long, error: Exception): Long {
        val start = currentTime
        assertFailsWith<Exception> {
            keepRetryVisible(isRetry, testTimeSource) {
                delay(millis)
                throw error
            }
        }
        return currentTime - start
    }

    @Test
    fun `immediate authorizer failure on a retry is held`() = runTest {
        assertEquals(500, failAfter(isRetry = true, millis = 8, error = unavailable))
    }

    @Test
    fun `slow retry is not delayed further`() = runTest {
        assertEquals(800, failAfter(isRetry = true, millis = 800, error = unavailable))
    }

    @Test
    fun `first attempts and other failures are reported at once`() = runTest {
        assertEquals(8, failAfter(isRetry = false, millis = 8, error = unavailable))
        val other = InstallException(InstallErrorType.INVALID_APK, "")
        assertEquals(8, failAfter(isRetry = true, millis = 8, error = other))
    }

    @Test
    fun `successful retry is not delayed`() = runTest {
        keepRetryVisible(isRetry = true, timeSource = testTimeSource) { delay(8) }
        assertEquals(8, currentTime)
    }
}
