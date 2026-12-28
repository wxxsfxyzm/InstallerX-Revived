// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.domain.engine.model.packageinfo

import android.graphics.drawable.Drawable
import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.model.source.FilterType
import com.rosan.installer.domain.engine.model.source.SplitType

sealed interface AppEntity {
    val packageName: String
    val name: String
    val data: DataEntity
    val targetSdk: String?
    val minSdk: String?
    val arch: Architecture?

    /** Every native ABI found in this file, not only the best one for this device. */
    val architectures: Set<Architecture>
        get() = arch?.takeIf { it != Architecture.NONE && it != Architecture.UNKNOWN }
            ?.let { setOf(it) } ?: emptySet()
    val size: Long
    val sourceType: DataType?

    data class BaseEntity(
        override val packageName: String,
        val sharedUserId: String?,
        override val data: DataEntity,
        val versionCode: Long,
        val versionName: String,
        val label: String?,
        val icon: Drawable?,
        override val name: String = "base.apk",
        override val targetSdk: String?,
        override val minSdk: String?,
        // Only available for oppo apk
        val minOsdkVersion: String? = null,
        val xposedInfo: XposedModuleInfo? = null,
        override val arch: Architecture? = null,
        override val architectures: Set<Architecture> = arch
            ?.takeIf { it != Architecture.NONE && it != Architecture.UNKNOWN }
            ?.let { setOf(it) } ?: emptySet(),
        override val size: Long = data.getSize(),
        override val sourceType: DataType? = null,
        // Get from AndroidManifest.xml; null when the manifest was not parsed completely
        val permissions: List<String>? = null,
        // Dangerous permissions declared by this package itself, which the platform
        // cannot classify before the package is installed
        val declaredDangerousPermissions: Set<String> = emptySet(),
        val signatureHash: String? = null,
        val signatureInfo: AppSignatureInfo? = null,
        val fileHash: String? = null,
        val installLocation: Int? = null,
    ) : AppEntity {
        val isXposedModule: Boolean
            get() = xposedInfo != null
    }

    data class SplitEntity(
        override val packageName: String,
        override val data: DataEntity,
        val splitName: String,
        override val targetSdk: String?,
        override val minSdk: String?,
        override val arch: Architecture?,
        override val size: Long = data.getSize(),
        override val sourceType: DataType? = null,
        // Split Type: Used for UI grouping (determines under which header it's displayed)
        val type: SplitType = SplitType.FEATURE,
        // Filter Type: Used for installation selection strategies (how to filter)
        // The default is NONE, meaning this Split has no special hardware/language constraints
        // and can be installed as long as the user wants it.
        val filterType: FilterType = FilterType.NONE,
        // Extracted config value ("zh", "xhdpi", "arm64-v8a")
        val configValue: String? = null,
        val signatureInfo: AppSignatureInfo? = null,
        // Native ABIs found inside this split file, for feature splits that ship
        // libraries without being an architecture config split
        val parsedArchitectures: Set<Architecture> = emptySet(),
        // False when the split ZIP was not inspected, so an empty ABI set is unknown
        // rather than a native-free package
        val architecturesParsed: Boolean = false,
    ) : AppEntity {
        override val name = "$splitName.apk"

        override val architectures: Set<Architecture>
            get() = buildSet {
                addAll(parsedArchitectures)
                arch?.takeIf { it != Architecture.NONE && it != Architecture.UNKNOWN }?.let { add(it) }
                Architecture.fromArchString(configValue)
                    .takeIf { it != Architecture.UNKNOWN }
                    ?.let { add(it) }
            }
    }

    data class DexMetadataEntity(
        override val packageName: String,
        override val data: DataEntity,
        val dmName: String,
        override val targetSdk: String?,
        override val minSdk: String?,
        override val arch: Architecture? = null,
        override val size: Long = data.getSize(),
        override val sourceType: DataType? = null,
    ) : AppEntity {
        override val name = "base.dm"
    }

    data class ModuleEntity(
        val id: String,
        override val name: String,
        val version: String,
        val versionCode: Long,
        val author: String,
        val description: String,
        override val data: DataEntity,
        val icon: Drawable? = null,
        override val size: Long = data.getSize(),
        override val sourceType: DataType? = null,
    ) : AppEntity {
        override val packageName: String
            get() = id
        override val targetSdk: String? = null
        override val minSdk: String? = null
        override val arch: Architecture? = null
    }
}
