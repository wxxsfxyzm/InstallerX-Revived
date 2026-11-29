// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.framework.privileged.core.execution.authorization

import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.framework.privileged.core.infrastructure.process.AppProcessTerminal
import com.rosan.installer.framework.privileged.core.infrastructure.process.SHELL_ROOT
import com.rosan.installer.framework.privileged.core.infrastructure.process.ShellCommand

/**
 * Helper to generate the special auth command (e.g. "su 1000") for Root mode.
 * This ensures different methods reuse the same 'su 1000' service process.
 */
fun getSpecialAuth(
    authorizer: Authorizer,
    rootCommand: String = "",
    specialAuth: AppProcessTerminal? = null,
): (() -> AppProcessTerminal?)? = if (authorizer == Authorizer.Root) {
    { specialAuth ?: resolveRootTerminal(rootCommand, system = true) }
} else {
    null
}

fun resolveRootTerminal(rootCommand: String, system: Boolean = false): AppProcessTerminal {
    val command = rootCommand.trim().ifEmpty { SHELL_ROOT }
    if (command == SHELL_ROOT) {
        return if (system) AppProcessTerminal.RootSystem else AppProcessTerminal.Root
    }
    val resolved = if (system) "$command 1000" else command
    return AppProcessTerminal.Customize(ShellCommand.parse(resolved))
}
