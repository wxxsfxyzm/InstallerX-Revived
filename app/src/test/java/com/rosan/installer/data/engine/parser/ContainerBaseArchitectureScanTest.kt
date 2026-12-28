// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.core.reflection.ReflectionProviderImpl
import com.rosan.installer.data.engine.parser.strategy.ApkmStrategy
import com.rosan.installer.data.engine.parser.strategy.XApkStrategy
import com.rosan.installer.data.engine.signature.ApkSourceStampReader
import com.rosan.installer.data.engine.signature.CertificateFormatter
import com.rosan.installer.data.engine.signature.LightweightApkSignatureReader
import com.rosan.installer.data.engine.signature.PendingApkSignatureAnalyzer
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.settings.model.config.ConfigModel
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class ContainerBaseArchitectureScanTest {
    private lateinit var tempDirectory: File
    private lateinit var provider: UnifiedZipFileProvider
    private lateinit var parser: ApkParser
    private lateinit var signatures: PendingApkSignatureAnalyzer

    @BeforeTest
    fun setUp() {
        tempDirectory = Files.createTempDirectory("container-arch-scan").toFile()
        provider = UnifiedZipFileProvider(CommonsZipFileProvider(), SeekableZipReader())
        val formatter = CertificateFormatter()
        val stampReader = ApkSourceStampReader(CommonsZipFileProvider(), formatter)
        signatures = PendingApkSignatureAnalyzer(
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
    fun `stored nested APK architecture scan does not write a temp copy`() {
        val nested = nestedApk("lib/arm64-v8a/libfoo.so", payloadBytes = 256 * 1024)
        val container = File(tempDirectory, "stored.apkm")
        ZipOutputStream(container.outputStream()).use { zip ->
            zip.writeStoredOrDeflated("base.apk", nested, ZipEntry.STORED)
        }
        val cache = File(tempDirectory, "cache-stored").apply { mkdirs() }
        val extra = AnalyseExtraEntity(cache.path, dataType = DataType.APKM, checkAppSignature = false)
        val source = DataEntity.FileEntity(container.absolutePath)
        provider.open(container).use { archive ->
            val entry = requireNotNull(archive.getEntry("base.apk"))
            assertEquals(
                setOf(Architecture.ARM64),
                parser.analyseArchiveEntryArchitectures(archive, entry, source, extra),
            )
        }
        assertTrue(cache.listFiles().isNullOrEmpty())
    }

    @Test
    fun `compressed nested APK architecture scan does not write a temp copy`() {
        val nested = nestedApk("lib/arm64-v8a/libfoo.so", payloadBytes = 256 * 1024)
        val container = File(tempDirectory, "bundle.apkm")
        ZipOutputStream(container.outputStream()).use { zip ->
            zip.writeStoredOrDeflated("base.apk", nested, ZipEntry.DEFLATED)
        }
        val cache = File(tempDirectory, "cache").apply { mkdirs() }
        val extra = AnalyseExtraEntity(cache.path, dataType = DataType.APKM, checkAppSignature = false)
        val source = DataEntity.FileEntity(container.absolutePath)
        provider.open(container).use { archive ->
            val entry = requireNotNull(archive.getEntry("base.apk"))
            assertEquals(
                setOf(Architecture.ARM64),
                parser.analyseArchiveEntryArchitectures(archive, entry, source, extra),
            )
        }
        assertTrue(cache.listFiles().isNullOrEmpty())
    }

    @Test
    fun `APKM preview uses container metadata and still reports base architectures`() = runBlocking {
        verifyContainer(DataType.APKM)
    }

    @Test
    fun `XAPK preview uses container metadata and still reports base architectures`() = runBlocking {
        verifyContainer(DataType.XAPK)
    }

    @Test
    fun `disabled architecture scan leaves container base architectures unknown`() = runBlocking {
        verifyContainer(DataType.APKM, scanArchitectures = false)
        verifyContainer(DataType.XAPK, scanArchitectures = false)
    }

    private suspend fun verifyContainer(type: DataType, scanArchitectures: Boolean = true) {
        val nested = nestedApk("lib/armeabi-v7a/libfoo.so", payloadBytes = 64 * 1024)
        val file = File(tempDirectory, if (type == DataType.XAPK) "app.xapk" else "app.apkm")
        val metadata = if (type == DataType.XAPK) {
            """{"package_name":"pkg","version_code":1,"name":"JSON label","split_apks":[{"file":"base.apk","id":"base"}]}"""
        } else {
            """{"pname":"pkg","versioncode":"1","app_name":"JSON label","release_version":null,"apk_title":null,"release_title":null}"""
        }
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(if (type == DataType.XAPK) "manifest.json" else "info.json"))
            zip.write(metadata.toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("icon.png"))
            zip.write(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47))
            zip.closeEntry()
            zip.writeStoredOrDeflated("base.apk", nested, ZipEntry.DEFLATED)
        }

        val cache = File(tempDirectory, "cache-${type.name}").apply { mkdirs() }
        val extra = AnalyseExtraEntity(
            cache.path,
            dataType = type,
            checkAppSignature = false,
            scanNestedArchitectures = scanArchitectures,
        )
        val source = DataEntity.FileEntity(file.absolutePath, networkLoadAppIcon = false)
        val strategy = if (type == DataType.XAPK) {
            XApkStrategy(Json.Default, parser, signatures)
        } else {
            ApkmStrategy(json = Json.Default, pendingApkSignatureAnalyzer = signatures, apkParser = parser)
        }
        provider.open(source).use { archive ->
            val base = assertIs<AppEntity.BaseEntity>(strategy.analyze(ConfigModel.default, source, archive, extra).single())
            assertEquals("JSON label", base.label)
            assertEquals(if (scanArchitectures) setOf(Architecture.ARM) else emptySet(), base.architectures)
            assertEquals(if (scanArchitectures) Architecture.ARM else null, base.arch)
        }
        assertTrue(cache.listFiles().isNullOrEmpty())
    }

    private fun nestedApk(nativeLib: String, payloadBytes: Int): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write("manifest".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(nativeLib))
            zip.write(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
            zip.closeEntry()
            zip.writeStoredOrDeflated("classes.dex", ByteArray(payloadBytes) { 1 }, ZipEntry.STORED)
        }
        return bytes.toByteArray()
    }

    private fun ZipOutputStream.writeStoredOrDeflated(name: String, data: ByteArray, compression: Int) {
        val entry = ZipEntry(name).apply {
            method = compression
            if (compression == ZipEntry.STORED) {
                size = data.size.toLong()
                compressedSize = size
                crc = CRC32().apply { update(data) }.value
            }
        }
        putNextEntry(entry)
        write(data)
        closeEntry()
    }
}
