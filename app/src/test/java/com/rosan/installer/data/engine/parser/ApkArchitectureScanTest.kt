// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import com.rosan.installer.core.device.model.Architecture
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ApkArchitectureScanTest {
    private lateinit var tempDirectory: File
    private lateinit var provider: UnifiedZipFileProvider

    @BeforeTest
    fun setUp() {
        tempDirectory = Files.createTempDirectory("apk-arch-scan").toFile()
        provider = UnifiedZipFileProvider(CommonsZipFileProvider(), SeekableZipReader())
    }

    @AfterTest
    fun tearDown() {
        tempDirectory.deleteRecursively()
    }

    @Test
    fun `empty ABI directories and non-library files are not native code`() {
        val file = File(tempDirectory, "empty-lib.apk")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/"))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("lib/armeabi-v7a/placeholder.txt"))
            zip.write("not a library".toByteArray())
            zip.closeEntry()
        }

        provider.open(file).use { archive ->
            assertEquals(emptySet(), analyseApkArchitectures(archive.entries))
        }
    }

    @Test
    fun `shared libraries under lib ABI folders register their architecture`() {
        val file = File(tempDirectory, "native.apk")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/"))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/libfoo.so"))
            zip.write(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("lib/x86_64/libfoo.so"))
            zip.write(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
            zip.closeEntry()
        }

        provider.open(file).use { archive ->
            assertEquals(
                setOf(Architecture.ARM64, Architecture.X86_64),
                analyseApkArchitectures(archive.entries),
            )
        }
    }

    @Test
    fun `nested APK streams report native libraries without a temp file`() {
        val nested = File(tempDirectory, "feature.apk")
        ZipOutputStream(nested.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("lib/armeabi-v7a/libfoo.so"))
            zip.write(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
            zip.closeEntry()
        }

        nested.inputStream().use { input ->
            assertEquals(setOf(Architecture.ARM), analyseApkArchitectures(input))
        }
    }
}
