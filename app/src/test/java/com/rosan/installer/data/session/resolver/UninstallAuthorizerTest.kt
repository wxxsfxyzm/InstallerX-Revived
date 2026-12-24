// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.session.resolver

import com.rosan.installer.domain.engine.model.install.UninstallFlags
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import kotlin.test.Test
import kotlin.test.assertEquals

class UninstallAuthorizerTest {
    private val profile = ConfigModel.default.copy(
        authorizer = Authorizer.Customize,
        customizeAuthorizer = "profile-command",
        uninstallFlags = UninstallFlags.DELETE_KEEP_DATA,
    )

    @Test
    fun `missing or unknown selection preserves the resolved profile command`() {
        for (value in listOf("", "unknown", Authorizer.Global.value)) {
            val selection = Authorizer.fromValueOrDefault(value)
            assertEquals(profile, profile.withUninstallAuthorizer(selection, "unused"))
        }
    }

    @Test
    fun `explicit backends preserve flags and ignore both commands`() {
        for (selection in listOf(Authorizer.None, Authorizer.Root, Authorizer.Shizuku, Authorizer.Dhizuku)) {
            assertEquals(
                profile.copy(authorizer = selection, customizeAuthorizer = ""),
                profile.withUninstallAuthorizer(selection, "unused"),
            )
        }
    }

    @Test
    fun `uninstall command is independent of profile command`() {
        val resolved = profile.withUninstallAuthorizer(Authorizer.Customize, "uninstall-command")
        assertEquals(profile.copy(customizeAuthorizer = "uninstall-command"), resolved)
        assertEquals("profile-command", profile.customizeAuthorizer)
    }
}
