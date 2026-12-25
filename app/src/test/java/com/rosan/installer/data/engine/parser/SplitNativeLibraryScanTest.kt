// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.core.reflection.ReflectionProviderImpl
import com.rosan.installer.data.engine.signature.ApkSourceStampReader
import com.rosan.installer.data.engine.signature.CertificateFormatter
import com.rosan.installer.data.engine.signature.LightweightApkSignatureReader
import com.rosan.installer.data.engine.signature.PendingApkSignatureAnalyzer
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.model.source.SplitType
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SplitNativeLibraryScanTest {
    private lateinit var tempDirectory: File
    private lateinit var provider: UnifiedZipFileProvider
    private lateinit var parser: ApkParser

    @BeforeTest
    fun setUp() {
        tempDirectory = Files.createTempDirectory("split-native-scan").toFile()
        provider = UnifiedZipFileProvider(CommonsZipFileProvider(), SeekableZipReader())
        val formatter = CertificateFormatter()
        val stampReader = ApkSourceStampReader(CommonsZipFileProvider(), formatter)
        val signatures = PendingApkSignatureAnalyzer(
            formatter,
            LightweightApkSignatureReader(formatter, stampReader),
            stampReader,
        )
        parser = ApkParser(ReflectionProviderImpl(), signatures, provider, XposedModuleParser())
    }

    @AfterTest
    fun tearDown() {
        tempDirectory.deleteRecursively()
    }

    @Test
    fun `config splits do not require a native library scan`() {
        assertFalse("config.arm64_v8a".parseSplitMetadata().requiresNativeLibraryScan())
        assertFalse("split_config.armeabi_v7a".parseSplitMetadata().requiresNativeLibraryScan())
        assertFalse("config.xxhdpi".parseSplitMetadata().requiresNativeLibraryScan())
        assertFalse("config.en".parseSplitMetadata().requiresNativeLibraryScan())
        assertTrue("feature".parseSplitMetadata().requiresNativeLibraryScan())
        assertEquals(SplitType.FEATURE, "feature".parseSplitMetadata().type)
    }

    @Test
    fun `config splits skip scanning and feature splits read nested libraries`() {
        val featureApk = nestedApk("lib/x86_64/libfoo.so")
        val container = File(tempDirectory, "bundle.apks")
        ZipOutputStream(container.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("config.arm64_v8a.apk"))
            zip.write(nestedApk())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("config.xxhdpi.apk"))
            zip.write(nestedApk())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("feature.apk"))
            zip.write(featureApk)
            zip.closeEntry()
        }

        val cache = File(tempDirectory, "cache").apply { mkdirs() }
        val extra = AnalyseExtraEntity(cache.path, dataType = DataType.APKS, checkAppSignature = false)
        val source = DataEntity.FileEntity(container.absolutePath)
        provider.open(container).use { archive ->
            val abi = archive.getEntry("config.arm64_v8a.apk")!!
            val density = archive.getEntry("config.xxhdpi.apk")!!
            val feature = archive.getEntry("feature.apk")!!

            assertEquals(
                emptySet<Architecture>() to true,
                parser.scanSplitArchitecturesIfNeeded(
                    "config.arm64_v8a".parseSplitMetadata(),
                    archive,
                    abi,
                    source,
                    extra,
                ),
            )
            assertEquals(
                emptySet<Architecture>() to true,
                parser.scanSplitArchitecturesIfNeeded(
                    "config.xxhdpi".parseSplitMetadata(),
                    archive,
                    density,
                    source,
                    extra,
                ),
            )
            assertEquals(
                setOf(Architecture.X86_64) to true,
                parser.scanSplitArchitecturesIfNeeded(
                    "feature".parseSplitMetadata(),
                    archive,
                    feature,
                    source,
                    extra,
                ),
            )
        }
        assertTrue(cache.listFiles().isNullOrEmpty())
    }

    private fun nestedApk(nativeLib: String? = null): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            if (nativeLib != null) {
                zip.putNextEntry(ZipEntry(nativeLib))
                zip.write(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
                zip.closeEntry()
            } else {
                zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zip.write("manifest".toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }
}
