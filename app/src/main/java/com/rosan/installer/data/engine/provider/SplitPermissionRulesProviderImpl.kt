// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.provider

import android.content.Context
import android.os.Build
import com.rosan.installer.core.reflection.ReflectionProvider
import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule
import com.rosan.installer.domain.engine.permission.FallbackSplitPermissionRules
import com.rosan.installer.domain.engine.provider.SplitPermissionRulesProvider
import timber.log.Timber

/**
 * Reads split-permission rules from PermissionManager.getSplitPermissions()
 * on Android 10+, using the project's reflection helpers because the API is
 * a system API. Falls back to [FallbackSplitPermissionRules] on older
 * platforms or when the hidden API is unavailable.
 */
class SplitPermissionRulesProviderImpl(
    private val context: Context,
    private val reflect: ReflectionProvider,
) : SplitPermissionRulesProvider {
    private val cachedRules: List<SplitPermissionRule> by lazy { loadRules() }

    override fun getRules(): List<SplitPermissionRule> = cachedRules

    private fun loadRules(): List<SplitPermissionRule> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return FallbackSplitPermissionRules.fallbackRules
        return readPlatformRules() ?: FallbackSplitPermissionRules.fallbackRules
    }

    private fun readPlatformRules(): List<SplitPermissionRule>? = try {
        val permissionManagerClass = Class.forName(PERMISSION_MANAGER_CLASS)
        val manager = permissionManager(permissionManagerClass) ?: return null
        val raw = reflect.invokeMethod(manager, "getSplitPermissions", permissionManagerClass) as? List<*>
            ?: return null
        raw.mapNotNull(::toRule).takeIf { it.isNotEmpty() }
    } catch (error: Exception) {
        Timber.w(error, "Unable to read platform split permissions")
        null
    }

    private fun permissionManager(permissionManagerClass: Class<*>): Any? {
        context.getSystemService(permissionManagerClass)?.let { return it }
        return context.getSystemService(PERMISSION_SERVICE_NAME)
    }

    private fun toRule(info: Any?): SplitPermissionRule? {
        if (info == null) return null
        val infoClass = info.javaClass
        val source = reflect.invokeMethod(info, "getSplitPermission", infoClass) as? String
            ?: return null
        val generated = (reflect.invokeMethod(info, "getNewPermissions", infoClass) as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        if (source.isEmpty() || generated.isEmpty()) return null
        val targetSdk = reflect.invokeMethod(info, "getTargetSdk", infoClass) as? Int
        return SplitPermissionRule(
            source = source,
            splitTargetSdk = platformSplitTargetSdk(targetSdk),
            generated = generated,
        )
    }

    private companion object {
        const val PERMISSION_MANAGER_CLASS = "android.permission.PermissionManager"
        const val PERMISSION_SERVICE_NAME = "permission"
    }
}

/** Platform CUR_DEVELOPMENT / missing target means the split always applies. */
internal fun platformSplitTargetSdk(targetSdk: Int?): Int? = targetSdk?.takeIf { it in 1 until PLATFORM_SPLIT_NO_TARGET_SDK }

internal const val PLATFORM_SPLIT_NO_TARGET_SDK = 10_000
