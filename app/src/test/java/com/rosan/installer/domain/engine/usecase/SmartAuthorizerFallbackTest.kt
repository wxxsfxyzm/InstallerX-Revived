// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.exception.UninstallException
import com.rosan.installer.domain.engine.model.error.UninstallErrorType
import com.rosan.installer.domain.engine.provider.InstalledAppInfoProvider
import com.rosan.installer.domain.engine.repository.AppInstallerRepository
import com.rosan.installer.domain.history.model.OperationHistoryModel
import com.rosan.installer.domain.history.repository.OperationHistoryRepository
import com.rosan.installer.domain.history.usecase.RecordOperationHistoryUseCase
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.privileged.model.PrivilegedErrorType
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.preferences.SmartAuthorizerCandidate
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

class SmartAuthorizerFallbackTest {
    private val shizuku = ConfigModel.default.copy(authorizer = Authorizer.Shizuku, customizeAuthorizer = "")

    @Test
    fun `selected authorizer goes first and enabled fallbacks follow without duplicates`() {
        val fallbacks = listOf(
            SmartAuthorizerCandidate(Authorizer.Root, enabled = true),
            SmartAuthorizerCandidate(Authorizer.Shizuku, enabled = true),
            SmartAuthorizerCandidate(Authorizer.None, enabled = false),
            SmartAuthorizerCandidate(Authorizer.Dhizuku, enabled = true),
        )

        assertEquals(
            listOf(Authorizer.Shizuku, Authorizer.Root, Authorizer.Dhizuku),
            smartAuthorizerCandidates(shizuku, fallbacks),
        )
    }

    @Test
    fun `custom command without text is never a candidate`() {
        val fallbacks = listOf(SmartAuthorizerCandidate(Authorizer.Dhizuku, enabled = true))
        val config = ConfigModel.default.copy(authorizer = Authorizer.Customize, customizeAuthorizer = " ")

        assertEquals(listOf(Authorizer.Dhizuku), smartAuthorizerCandidates(config, fallbacks))
    }

    @Test
    fun `no candidates runs the given config once`() = runTest {
        val attempts = mutableListOf<Authorizer>()

        withAuthorizerFallback(shizuku, emptyList()) { attempts += it.authorizer }

        assertEquals(listOf(Authorizer.Shizuku), attempts)
    }

    @Test
    fun `only an unavailable authorizer moves on to the next candidate`() = runTest {
        val attempts = mutableListOf<Authorizer>()
        val rejected = restricted()

        val thrown = assertFailsWith<UninstallException> {
            withAuthorizerFallback(shizuku, listOf(Authorizer.Shizuku, Authorizer.Root, Authorizer.Dhizuku)) {
                attempts += it.authorizer
                when (it.authorizer) {
                    Authorizer.Shizuku -> throw unavailable(PrivilegedErrorType.SHIZUKU_NOT_WORK)
                    else -> throw rejected
                }
            }
        }

        assertSame(rejected, thrown)
        assertEquals(listOf(Authorizer.Shizuku, Authorizer.Root), attempts)
    }

    @Test
    fun `last unavailable authorizer is reported when every candidate fails`() = runTest {
        val first = unavailable(PrivilegedErrorType.SHIZUKU_NOT_WORK)
        val last = unavailable(PrivilegedErrorType.DHIZUKU_NOT_WORK)

        val thrown = assertFailsWith<PrivilegedException> {
            withAuthorizerFallback(shizuku, listOf(Authorizer.Shizuku, Authorizer.Dhizuku)) {
                throw if (it.authorizer == Authorizer.Shizuku) first else last
            }
        }

        assertSame(last, thrown)
        assertEquals(listOf<Throwable>(first), thrown.suppressed.toList())
    }

    @Test
    fun `uninstall falls back when smart authorization is on and records the authorizer used`() = runTest {
        val attempts = mutableListOf<Authorizer>()
        val history = mutableListOf<OperationHistoryModel>()
        val useCase = uninstallUseCase(smartAuthorization = true, history = history) { config ->
            attempts += config.authorizer
            if (config.authorizer != Authorizer.Dhizuku) throw unavailable(PrivilegedErrorType.SHIZUKU_NOT_WORK)
        }

        useCase(shizuku, "example.app", userId = 0)

        // The fallback list defaults to Root, Shizuku, Dhizuku.
        assertEquals(listOf(Authorizer.Shizuku, Authorizer.Root, Authorizer.Dhizuku), attempts)
        assertEquals(Authorizer.Dhizuku, history.single().authorizer)
    }

    @Test
    fun `uninstall rejected by the system is not retried with another authorizer`() = runTest {
        val attempts = mutableListOf<Authorizer>()
        val history = mutableListOf<OperationHistoryModel>()
        val useCase = uninstallUseCase(smartAuthorization = true, history = history) { config ->
            attempts += config.authorizer
            throw restricted()
        }

        assertFailsWith<UninstallException> { useCase(shizuku, "example.app", userId = 0) }

        assertEquals(listOf(Authorizer.Shizuku), attempts)
        assertEquals(Authorizer.Shizuku, history.single().authorizer)
    }

    @Test
    fun `uninstall keeps the selected authorizer when smart authorization is off`() = runTest {
        val attempts = mutableListOf<Authorizer>()
        val useCase = uninstallUseCase(smartAuthorization = false, history = mutableListOf()) { config ->
            attempts += config.authorizer
            throw unavailable(PrivilegedErrorType.SHIZUKU_NOT_WORK)
        }

        assertFailsWith<PrivilegedException> { useCase(shizuku, "example.app", userId = 0) }

        assertEquals(listOf(Authorizer.Shizuku), attempts)
    }

    private fun uninstallUseCase(
        smartAuthorization: Boolean,
        history: MutableList<OperationHistoryModel>,
        doUninstall: (ConfigModel) -> Unit,
    ) = ProcessUninstallUseCase(
        appInstaller = stub<AppInstallerRepository> { name, args ->
            check(name == "doUninstallWork")
            doUninstall(args[0] as ConfigModel)
        },
        installedAppInfoProvider = stub<InstalledAppInfoProvider> { _, _ -> null },
        recordOperationHistory = RecordOperationHistoryUseCase(
            stub<OperationHistoryRepository> { name, args ->
                check(name == "insert")
                history += args[0] as OperationHistoryModel
            },
        ),
        getSmartAuthorizerCandidates = GetSmartAuthorizerCandidatesUseCase(
            appSettingsRepo = stub<AppSettingsRepository> { name, _ ->
                when (name) {
                    "getBoolean" -> flowOf(smartAuthorization)
                    "getString" -> flowOf("")
                    else -> error("Unexpected settings call: $name")
                }
            },
            capabilityProvider = stub<DeviceCapabilityProvider> { _, _ -> false },
        ),
    )

    private fun unavailable(type: PrivilegedErrorType) = PrivilegedException(type, "unavailable")

    private fun restricted() = UninstallException(UninstallErrorType.USER_RESTRICTED, "restricted")

    private inline fun <reified T> stub(crossinline handler: (String, Array<out Any?>) -> Any?): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, method, args -> handler(method.name, args.orEmpty()) } as T
}
