// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.engine.model.install.SessionMode
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.DataType
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectOptimalSplitsUseCaseTest {
    private val selectSplits = SelectOptimalSplitsUseCase()

    @Test
    fun `only one version of a package is selected`() {
        for (chooseAll in listOf(false, true)) {
            for (type in listOf(DataType.MULTI_APK, DataType.MULTI_APK_ZIP)) {
                val result = select(listOf(base(1), base(3), base(2)), type, chooseAll)
                assertEquals(listOf(false, true, false), result.map { it.selected })
                assertEquals(listOf(false, true, false), result.map { it.recommended })
            }
            val mixed = select(listOf(base(1), base(3), module), DataType.MIXED_MODULE_ZIP, chooseAll)
            assertEquals(listOf(false, chooseAll, false), mixed.map { it.selected })
        }
    }

    @Test
    fun `a batch package is selected with its splits or not at all`() {
        for (chooseAll in listOf(false, true)) {
            for (type in listOf(DataType.MULTI_APK, DataType.MIXED_MODULE_ZIP)) {
                val result = select(listOf(base(1), feature), type, chooseAll)
                assertEquals(listOf(chooseAll, chooseAll), result.map { it.selected })
                assertEquals(listOf(true, true), result.map { it.recommended })
            }
        }
    }

    @Test
    fun `a single app and packages without a base stay selected`() {
        assertEquals(listOf(true, true), select(listOf(base(1), feature), DataType.APKS, false, SessionMode.Single).map { it.selected })
        assertEquals(listOf(true), select(listOf(feature), DataType.MULTI_APK, false).map { it.selected })
        assertEquals(listOf(true), select(listOf(module), DataType.MULTI_APK, false).map { it.selected })
    }

    private fun select(entities: List<AppEntity>, type: DataType, chooseAll: Boolean, mode: SessionMode = SessionMode.Batch) = selectSplits(splitChooseAll = true, apkChooseAll = chooseAll, entities = entities, sessionType = type, sessionMode = mode)

    private fun base(version: Long) = AppEntity.BaseEntity(
        packageName = "example", sharedUserId = null, data = DataEntity.FileEntity("$version.apk"),
        versionCode = version, versionName = "$version", label = null, icon = null, name = "$version",
        targetSdk = null, minSdk = null, size = 0,
    )

    private val feature = AppEntity.SplitEntity(
        packageName = "example",
        data = DataEntity.FileEntity("feature.apk"),
        splitName = "feature",
        targetSdk = null,
        minSdk = null,
        arch = null,
        size = 0,
    )

    private val module = AppEntity.ModuleEntity(
        id = "module",
        name = "Module",
        version = "1",
        versionCode = 1,
        author = "",
        description = "",
        data = DataEntity.FileEntity("module.zip"),
        size = 0,
    )
}
