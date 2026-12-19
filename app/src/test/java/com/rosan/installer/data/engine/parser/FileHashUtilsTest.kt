// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import com.rosan.installer.domain.engine.model.source.DataEntity
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class FileHashUtilsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun compressedEntryAndStandaloneApkHashTheSameBytes() {
        val apk = folder.newFile("base.apk").apply { writeText("abc") }
        val bundle = folder.newFile("bundle.apks")
        ZipOutputStream(bundle.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(apk.name))
            zip.write(apk.readBytes())
        }
        val archive = DataEntity.FileEntity(bundle.path)
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(expected, apk.calculateSHA256())
        assertEquals(expected, DataEntity.FileEntity(apk.path).calculateLocalSHA256())
        assertEquals(expected, DataEntity.ZipFileEntity(apk.name, archive).calculateLocalSHA256())
        assertNull(DataEntity.ZipFileEntity("missing.apk", archive).calculateLocalSHA256())
    }

    @Test
    fun unavailableSourcesReturnNull() {
        val missing = folder.root.resolve("missing.apk")
        assertNull(missing.calculateSHA256())
        assertNull(DataEntity.FileEntity(missing.path).calculateLocalSHA256())
        val unreadable = object : DataEntity.FileEntity("unreadable.apk") {
            override fun getInputStream(): InputStream = throw IOException("Access denied")
        }
        assertNull(unreadable.calculateLocalSHA256())
    }

    @Test
    fun blockedDescriptorsAreNeverOpenedEvenThroughArchives() {
        var opened = false
        fun unexpectedAccess(): Nothing {
            opened = true
            error("Unexpected descriptor access")
        }

        for (network in listOf(true, false)) {
            val descriptor = DataEntity.FileDescriptorEntity(
                path = "bundle.apks",
                startOffset = 0,
                length = 3,
                channelFactory = { unexpectedAccess() },
                descriptorFactory = { unexpectedAccess() },
                isNetworkSource = network,
                preInstallIdentityAnalysis = network,
            )
            assertNull(descriptor.calculateLocalSHA256())
            assertNull(DataEntity.ZipFileEntity("base.apk", descriptor).calculateLocalSHA256())
            assertNull(DataEntity.ZipInputStreamEntity("base.apk", descriptor).calculateLocalSHA256())
            assertNull(DataEntity.SeekableZipEntryEntity("base.apk", descriptor, 0, 3, 3, ZipEntry.STORED, 0).calculateLocalSHA256())
            assertFalse(opened)
        }
    }
}
