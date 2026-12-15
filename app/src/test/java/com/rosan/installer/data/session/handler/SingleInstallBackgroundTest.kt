// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.session.handler

import com.rosan.installer.data.session.repository.InstallerSessionRepositoryImpl
import com.rosan.installer.domain.engine.exception.AuthenticationFailedException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SingleInstallBackgroundTest {
    @Test
    fun `backgrounding is deferred until authentication succeeds and runs before install`() = runTest {
        val session = InstallerSessionRepositoryImpl("auth-success") {}
        session.moduleLog = listOf("stale-log")
        val authGate = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()

        val installJob = launch {
            executeSingleInstall(
                session = session,
                triggerAuth = true,
                background = true,
                authenticate = {
                    events += "auth-start"
                    authGate.await()
                    events += "auth-complete"
                },
                performInstall = {
                    events += "install-start:background=${session.background.first()}"
                },
            )
        }

        runCurrent()
        assertEquals(listOf("auth-start"), events)
        assertFalse(session.background.first())
        assertEquals(listOf("stale-log"), session.moduleLog)

        authGate.complete(Unit)
        installJob.join()

        assertTrue(session.background.first())
        assertTrue(session.moduleLog.isEmpty())
        assertEquals(
            listOf("auth-start", "auth-complete", "install-start:background=true"),
            events,
        )
    }

    @Test
    fun `cancelled authentication skips backgrounding and installation without affecting a retry`() = runTest {
        val session = InstallerSessionRepositoryImpl("auth-cancel") {}
        var installInvocations = 0

        assertFailsWith<AuthenticationFailedException> {
            executeSingleInstall(
                session = session,
                triggerAuth = true,
                background = true,
                authenticate = {
                    throw AuthenticationFailedException("Biometric authentication failed or was cancelled.")
                },
                performInstall = {
                    installInvocations++
                },
            )
        }

        assertFalse(session.background.first())
        assertEquals(0, installInvocations)

        // A subsequent foreground retry must not inherit the cancelled background request.
        executeSingleInstall(
            session = session,
            triggerAuth = true,
            background = false,
            authenticate = {},
            performInstall = {
                installInvocations++
            },
        )

        assertFalse(session.background.first())
        assertEquals(1, installInvocations)
    }

    @Test
    fun `foreground install stays in foreground after authentication succeeds`() = runTest {
        val session = InstallerSessionRepositoryImpl("foreground-install") {}
        var authCalled = false
        var installCalled = false

        executeSingleInstall(
            session = session,
            triggerAuth = true,
            background = false,
            authenticate = { authCalled = true },
            performInstall = {
                assertFalse(session.background.first())
                installCalled = true
            },
        )

        assertTrue(authCalled)
        assertTrue(installCalled)
        assertFalse(session.background.first())
    }

    @Test
    fun `skipping auth still backgrounds before install when requested`() = runTest {
        val session = InstallerSessionRepositoryImpl("skip-auth-background") {}
        var authCalled = false
        var backgroundDuringInstall = false

        executeSingleInstall(
            session = session,
            triggerAuth = false,
            background = true,
            authenticate = { authCalled = true },
            performInstall = {
                backgroundDuringInstall = session.background.first()
            },
        )

        assertFalse(authCalled)
        assertTrue(backgroundDuringInstall)
        assertTrue(session.background.first())
    }
}
