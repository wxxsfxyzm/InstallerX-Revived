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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StreamingZipArchitectureScanTest {
    private lateinit var tempDirectory: File
    private lateinit var provider: UnifiedZipFileProvider
    private lateinit var parser: ApkParser

    @BeforeTest
    fun setUp() {
        tempDirectory = Files.createTempDirectory("streaming-zip-arch").toFile()
        provider = UnifiedZipFileProvider(CommonsZipFileProvider(), SeekableZipReader())
        val formatter = CertificateFormatter()
        val stampReader = ApkSourceStampReader(CommonsZipFileProvider(), formatter)
        parser = ApkParser(
            ReflectionProviderImpl(),
            PendingApkSignatureAnalyzer(
                formatter,
                LightweightApkSignatureReader(formatter, stampReader),
                stampReader,
            ),
            provider,
            XposedModuleParser(),
        )
    }

    @AfterTest
    fun tearDown() {
        tempDirectory.deleteRecursively()
    }

    @Test
    fun `known local header sizes skip payloads without inflating them`() {
        // The dex payload is not valid deflate data. Inflating it would fail, so a
        // successful ABI scan proves the compressed size was used to skip the entry.
        val apk = zipWithKnownSizes(
            TestZipEntry(
                name = "classes.dex",
                payload = ByteArray(64) { 0x5A },
                compressionMethod = ZipEntry.DEFLATED,
                uncompressedSize = 128,
            ),
            TestZipEntry(
                name = "lib/arm64-v8a/libfoo.so",
                payload = ELF_MAGIC,
                compressionMethod = ZipEntry.STORED,
            ),
            TestZipEntry(
                name = "lib/x86_64/libbar.so",
                payload = ELF_MAGIC,
                compressionMethod = ZipEntry.STORED,
            ),
        )

        assertEquals(
            listOf(
                "classes.dex" to false,
                "lib/arm64-v8a/libfoo.so" to false,
                "lib/x86_64/libbar.so" to false,
            ),
            scanStreamingZipEntryNames(apk.inputStream()),
        )
        assertEquals(
            setOf(Architecture.ARM64, Architecture.X86_64),
            analyseApkArchitectures(apk.inputStream()),
        )
    }

    @Test
    fun `ZIP64 extra field sizes skip payloads without inflating them`() {
        val extra = ByteArrayOutputStream().apply {
            writeShortLittleEndian(ZIP64_EXTRA_FIELD_ID)
            writeShortLittleEndian(Long.SIZE_BYTES * 2)
            writeLongLittleEndian(128)
            writeLongLittleEndian(64)
        }.toByteArray()
        val apk = zipWithKnownSizes(
            TestZipEntry(
                name = "classes.dex",
                payload = ByteArray(64) { 0x5A },
                compressionMethod = ZipEntry.DEFLATED,
                uncompressedSize = UINT32_MAX,
                compressedSize = UINT32_MAX,
                extra = extra,
                versionNeeded = 45,
            ),
            TestZipEntry(
                name = "lib/armeabi-v7a/libfoo.so",
                payload = ELF_MAGIC,
                compressionMethod = ZipEntry.STORED,
            ),
        )

        assertEquals(
            setOf(Architecture.ARM),
            analyseApkArchitectures(apk.inputStream()),
        )
    }

    @Test
    fun `data descriptor entries fall back to inflating until the descriptor`() {
        val apk = ByteArrayOutputStream().use { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("classes.dex"))
                zip.write(ByteArray(4 * 1024) { 7 })
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("lib/armeabi-v7a/libfoo.so"))
                zip.write(ELF_MAGIC)
                zip.closeEntry()
            }
            bytes.toByteArray()
        }

        assertTrue(apk.hasDataDescriptorLocalHeader(), "ZipOutputStream should emit bit 3 descriptors")
        assertEquals(
            listOf("classes.dex" to false, "lib/armeabi-v7a/libfoo.so" to false),
            scanStreamingZipEntryNames(apk.inputStream()),
        )
        assertEquals(setOf(Architecture.ARM), analyseApkArchitectures(apk.inputStream()))
    }

    @Test
    fun `compressed feature splits use the same local header skip path`() {
        val featureApk = zipWithKnownSizes(
            TestZipEntry(
                name = "classes.dex",
                payload = ByteArray(96) { 0x11 },
                compressionMethod = ZipEntry.DEFLATED,
                uncompressedSize = 192,
            ),
            TestZipEntry(
                name = "lib/x86_64/libfeature.so",
                payload = ELF_MAGIC,
                compressionMethod = ZipEntry.STORED,
            ),
        )
        val container = File(tempDirectory, "feature-skip.apks")
        ZipOutputStream(container.outputStream()).use { zip ->
            zip.writeDeflated("feature.apk", featureApk)
        }

        val cache = File(tempDirectory, "cache").apply { mkdirs() }
        val extra = AnalyseExtraEntity(cache.path, dataType = DataType.APKS, checkAppSignature = false)
        val source = DataEntity.FileEntity(container.absolutePath)
        provider.open(container).use { archive ->
            val feature = requireNotNull(archive.getEntry("feature.apk"))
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

    @Test
    fun `compressed nested base APKs skip inner payloads using local header sizes`() {
        val nested = zipWithKnownSizes(
            TestZipEntry(
                name = "AndroidManifest.xml",
                payload = "manifest".toByteArray(),
                compressionMethod = ZipEntry.STORED,
            ),
            TestZipEntry(
                name = "classes.dex",
                payload = ByteArray(80) { 0x22 },
                compressionMethod = ZipEntry.DEFLATED,
                uncompressedSize = 160,
            ),
            TestZipEntry(
                name = "lib/arm64-v8a/libfoo.so",
                payload = ELF_MAGIC,
                compressionMethod = ZipEntry.STORED,
            ),
        )
        val container = File(tempDirectory, "base-skip.apkm")
        ZipOutputStream(container.outputStream()).use { zip ->
            zip.writeDeflated("base.apk", nested)
        }

        val cache = File(tempDirectory, "cache-base").apply { mkdirs() }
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
    fun `zero padding between entries does not end the scan`() {
        val apk = ByteArrayOutputStream().apply {
            write(localEntry(DEX_ENTRY))
            write(ByteArray(4096))
            write(localEntry(ARM64_ENTRY))
            writeIntLittleEndian(CENTRAL_DIRECTORY_SIGNATURE)
        }.toByteArray()

        assertEquals(setOf(Architecture.ARM64), analyseApkArchitectures(apk.inputStream()))
    }

    @Test
    fun `unnamed padding entries are skipped`() {
        val apk = zipWithKnownSizes(
            DEX_ENTRY,
            TestZipEntry(
                name = "",
                payload = ByteArray(0),
                compressionMethod = ZipEntry.STORED,
                extra = ByteArray(300),
            ),
            ARM64_ENTRY,
        )

        assertEquals(
            listOf("classes.dex" to false, "lib/arm64-v8a/libfoo.so" to false),
            scanStreamingZipEntryNames(apk.inputStream()),
        )
    }

    @Test
    fun `data descriptor layouts are detected regardless of the needed version`() {
        for (versionNeeded in listOf(20, 45)) {
            for (signed in listOf(true, false)) {
                for (zip64 in listOf(true, false)) {
                    val apk = ByteArrayOutputStream().apply {
                        write(deflatedEntryWithDescriptor(versionNeeded, signed, zip64))
                        write(localEntry(ARM64_ENTRY))
                        writeIntLittleEndian(CENTRAL_DIRECTORY_SIGNATURE)
                    }.toByteArray()

                    assertEquals(
                        setOf(Architecture.ARM64),
                        analyseApkArchitectures(apk.inputStream()),
                        "version=$versionNeeded signed=$signed zip64=$zip64",
                    )
                }
            }
        }
    }

    @Test
    fun `aligned APK Signing Block is skipped`() {
        val apk = ByteArrayOutputStream().apply {
            write(localEntry(ARM64_ENTRY))
            write(ByteArray(4096 - size()))
            write(signingBlock("APK Sig Block 42"))
            writeIntLittleEndian(CENTRAL_DIRECTORY_SIGNATURE)
        }.toByteArray()

        assertEquals(setOf(Architecture.ARM64), analyseApkArchitectures(apk.inputStream()))
    }

    @Test
    fun `incomplete scans throw instead of returning a partial list`() {
        val entry = localEntry(DEX_ENTRY)
        val truncated = entry
        val unknownData = entry + "not a signing block, just some unknown data".toByteArray()
        val wrongMagic = entry + signingBlock("APK Sig Block 00")

        for (apk in listOf(truncated, unknownData, wrongMagic)) {
            assertFailsWith<IOException> { scanStreamingZipEntryNames(apk.inputStream()) }
        }
    }

    private fun signingBlock(magic: String): ByteArray = ByteArrayOutputStream().apply {
        // Signers pad the whole block to 4096 bytes.
        val content = ByteArray(4096 - 2 * Long.SIZE_BYTES - magic.length) { 0x33 }
        val blockSize = content.size + Long.SIZE_BYTES + magic.length.toLong()
        writeLongLittleEndian(blockSize)
        write(content)
        writeLongLittleEndian(blockSize)
        write(magic.toByteArray())
    }.toByteArray()

    private fun deflatedEntryWithDescriptor(versionNeeded: Int, signed: Boolean, zip64: Boolean): ByteArray {
        val content = ByteArray(4 * 1024) { 7 }
        val payload = ByteArrayOutputStream().also { bytes ->
            DeflaterOutputStream(bytes, Deflater(Deflater.DEFAULT_COMPRESSION, true)).use { it.write(content) }
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(
                localEntry(
                    TestZipEntry(
                        name = "classes.dex",
                        payload = payload,
                        compressionMethod = ZipEntry.DEFLATED,
                        uncompressedSize = 0,
                        compressedSize = 0,
                        versionNeeded = versionNeeded,
                        flags = UTF8_FLAG or DATA_DESCRIPTOR_FLAG,
                    ),
                ),
            )
            if (signed) writeIntLittleEndian(DATA_DESCRIPTOR_SIGNATURE)
            writeIntLittleEndian(CRC32().apply { update(content) }.value)
            listOf(payload.size.toLong(), content.size.toLong()).forEach {
                if (zip64) writeLongLittleEndian(it) else writeIntLittleEndian(it)
            }
        }.toByteArray()
    }

    private fun zipWithKnownSizes(vararg entries: TestZipEntry): ByteArray {
        val output = ByteArrayOutputStream()
        entries.forEach { output.write(localEntry(it)) }
        output.writeIntLittleEndian(CENTRAL_DIRECTORY_SIGNATURE)
        return output.toByteArray()
    }

    private fun localEntry(entry: TestZipEntry): ByteArray {
        val output = ByteArrayOutputStream()
        val nameBytes = entry.name.toByteArray(StandardCharsets.UTF_8)
        val compressedSize = entry.compressedSize ?: entry.payload.size.toLong()
        val uncompressedSize = entry.uncompressedSize ?: entry.payload.size.toLong()
        val crc = CRC32().apply { update(entry.payload) }.value
        output.writeIntLittleEndian(LOCAL_FILE_HEADER_SIGNATURE)
        output.writeShortLittleEndian(entry.versionNeeded)
        output.writeShortLittleEndian(entry.flags)
        output.writeShortLittleEndian(entry.compressionMethod)
        output.writeShortLittleEndian(0)
        output.writeShortLittleEndian(0)
        output.writeIntLittleEndian(crc)
        output.writeIntLittleEndian(compressedSize)
        output.writeIntLittleEndian(uncompressedSize)
        output.writeShortLittleEndian(nameBytes.size)
        output.writeShortLittleEndian(entry.extra.size)
        output.write(nameBytes)
        output.write(entry.extra)
        output.write(entry.payload)
        return output.toByteArray()
    }

    private fun ByteArray.hasDataDescriptorLocalHeader(): Boolean {
        if (size < 8) return false
        val flags = (this[6].toInt() and 0xFF) or ((this[7].toInt() and 0xFF) shl 8)
        return flags and DATA_DESCRIPTOR_FLAG != 0
    }

    private fun ZipOutputStream.writeDeflated(name: String, data: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(data)
        closeEntry()
    }

    private fun ByteArrayOutputStream.writeShortLittleEndian(value: Int) {
        repeat(Short.SIZE_BYTES) { index -> write(value ushr (index * Byte.SIZE_BITS)) }
    }

    private fun ByteArrayOutputStream.writeIntLittleEndian(value: Long) {
        repeat(Int.SIZE_BYTES) { index -> write((value ushr (index * Byte.SIZE_BITS)).toInt()) }
    }

    private fun ByteArrayOutputStream.writeLongLittleEndian(value: Long) {
        repeat(Long.SIZE_BYTES) { index -> write((value ushr (index * Byte.SIZE_BITS)).toInt()) }
    }

    private data class TestZipEntry(
        val name: String,
        val payload: ByteArray,
        val compressionMethod: Int,
        val uncompressedSize: Long? = null,
        val compressedSize: Long? = null,
        val extra: ByteArray = ByteArray(0),
        val versionNeeded: Int = 20,
        val flags: Int = UTF8_FLAG,
    )

    private companion object {
        val ELF_MAGIC = byteArrayOf(0x7f, 0x45, 0x4c, 0x46)
        val DEX_ENTRY = TestZipEntry("classes.dex", ByteArray(64) { 0x5A }, ZipEntry.STORED)
        val ARM64_ENTRY = TestZipEntry("lib/arm64-v8a/libfoo.so", ELF_MAGIC, ZipEntry.STORED)
        const val LOCAL_FILE_HEADER_SIGNATURE = 0x04034B50L
        const val CENTRAL_DIRECTORY_SIGNATURE = 0x02014B50L
        const val DATA_DESCRIPTOR_SIGNATURE = 0x08074B50L
        const val UTF8_FLAG = 1 shl 11
        const val DATA_DESCRIPTOR_FLAG = 1 shl 3
        const val ZIP64_EXTRA_FIELD_ID = 0x0001
        const val UINT32_MAX = 0xFFFF_FFFFL
    }
}
