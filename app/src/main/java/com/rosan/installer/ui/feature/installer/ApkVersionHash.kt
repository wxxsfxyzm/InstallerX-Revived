// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.data.engine.parser.calculateLocalSHA256
import com.rosan.installer.data.engine.parser.calculateSHA256
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class ApkVersionHashes(private val incoming: String?, private val installed: String?) {
    val isIdentical: Boolean = incoming != null && incoming == installed

    fun incomingVersion(text: String): String = text.withHash(incoming)

    fun installedVersion(text: String): String = text.withHash(installed)

    private fun String.withHash(hash: String?): String = "$this [${hash.orEmpty().take(8)}]"
}

@Composable
internal fun rememberApkVersionHashes(app: AppEntity.BaseEntity, installedPath: String? = null): ApkVersionHashes {
    val source = app.data
    // Recreate the state itself on selection changes so the previous digest never flashes.
    val incoming = key(source) {
        produceState<String?>(null) {
            value = withContext(Dispatchers.IO) { source.calculateLocalSHA256() }
        }.value
    }
    val installed = installedPath?.let { path ->
        key(path) {
            produceState<String?>(null) {
                value = withContext(Dispatchers.IO) { File(path).calculateSHA256() }
            }.value
        }
    }
    return ApkVersionHashes(incoming, installed)
}

@Composable
internal fun AppEntity.BaseEntity.versionWithHash(): String = rememberApkVersionHashes(this).incomingVersion(
    stringResource(R.string.installer_version, versionName, versionCode),
)
