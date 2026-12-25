// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.repository

import android.os.DeadObjectException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthorizerConnectionLostTest {
    @Test
    fun `dead binder during a call is a lost connection`() {
        assertTrue(RuntimeException(DeadObjectException()).isAuthorizerConnectionLost())
    }

    @Test
    fun `missing binder and unstarted Dhizuku are lost connections`() {
        assertTrue(IllegalStateException("binder haven't been received").isAuthorizerConnectionLost())
        assertTrue(IllegalStateException("KoinApplication has not been started").isAuthorizerConnectionLost())
    }

    @Test
    fun `unrelated failures are kept`() {
        assertFalse(IllegalStateException("Session is sealed").isAuthorizerConnectionLost())
        assertFalse(SecurityException("binder haven't been received").isAuthorizerConnectionLost())
        assertFalse(RuntimeException(IllegalArgumentException()).isAuthorizerConnectionLost())
    }
}
