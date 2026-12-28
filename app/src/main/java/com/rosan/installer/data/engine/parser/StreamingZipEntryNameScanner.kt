// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.PushbackInputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater

/**
 * Lists ZIP entry names from a nested APK stream without inflating payloads when
 * the local header already records the compressed size.
 *
 * Nested APKs inside APKM/XAPK/APKS containers are often themselves compressed, so
 * preview cannot seek the inner central directory. Walking local headers and
 * skipping `compressedSize` bytes avoids inflating every inner file just to read
 * the next name. Data-descriptor entries (general-purpose bit 3) omit that size,
 * so those payloads are inflated only far enough to find the descriptor.
 *
 * The scan either reaches the central directory or throws, so callers never
 * mistake a partial list for the complete one.
 */
internal fun scanStreamingZipEntryNames(input: InputStream): List<Pair<String, Boolean>> {
    val stream = PushbackInputStream(input, PUSHBACK_BUFFER_SIZE)
    val entries = mutableListOf<Pair<String, Boolean>>()
    var entryCount = 0
    var metadataBytes = 0L

    while (true) {
        val signatureBytes = stream.readFully(SIGNATURE_SIZE)
        when (val signature = signatureBytes.readUnsignedIntLittleEndian(0)) {
            LOCAL_FILE_HEADER_SIGNATURE -> {
                if (++entryCount > MAX_ENTRY_COUNT) {
                    throw IOException("ZIP local-header count exceeds $MAX_ENTRY_COUNT")
                }
                val entry = readLocalEntry(stream)
                metadataBytes += LOCAL_FILE_HEADER_SIZE + entry.nameLength + entry.extraLength
                if (metadataBytes > MAX_METADATA_BYTES) {
                    throw IOException("ZIP local-header metadata exceeds $MAX_METADATA_BYTES bytes")
                }
                // Build tools fill alignment gaps with unnamed entries.
                if (entry.name.isNotEmpty()) {
                    entries += entry.name to entry.name.endsWith("/")
                }
                skipEntryPayload(stream, entry)
            }

            CENTRAL_DIRECTORY_SIGNATURE,
            END_OF_CENTRAL_DIRECTORY_SIGNATURE,
            ZIP64_END_OF_CENTRAL_DIRECTORY_SIGNATURE,
            ZIP64_END_OF_CENTRAL_DIRECTORY_LOCATOR_SIGNATURE,
            -> return entries

            else -> {
                if (entryCount == 0) {
                    throw IOException("Unexpected ZIP signature 0x${signature.toString(16)}")
                }
                stream.unread(signatureBytes)
                if (signatureBytes[0] == 0.toByte()) {
                    stream.skipZeroPadding()
                } else {
                    stream.skipApkSigningBlock()
                }
            }
        }
    }
}

private fun readLocalEntry(stream: PushbackInputStream): StreamingLocalEntry {
    val header = stream.readFully(LOCAL_HEADER_REMAINING_SIZE)
    val flags = header.readUnsignedShortLittleEndian(2)
    val compressionMethod = header.readUnsignedShortLittleEndian(4)
    var compressedSize = header.readUnsignedIntLittleEndian(14)
    var uncompressedSize = header.readUnsignedIntLittleEndian(18)
    val nameLength = header.readUnsignedShortLittleEndian(22)
    val extraLength = header.readUnsignedShortLittleEndian(24)

    if (flags and ENCRYPTED_FLAG != 0) {
        throw IOException("Encrypted ZIP entry is unsupported")
    }

    val nameBytes = stream.readFully(nameLength)
    val extraBytes = if (extraLength > 0) stream.readFully(extraLength) else ByteArray(0)
    val nameCharset = if (flags and UTF8_FLAG != 0) StandardCharsets.UTF_8 else CP437
    val name = String(nameBytes, nameCharset)
    if ('\u0000' in name) {
        throw IOException("ZIP entry name contains a NUL byte")
    }

    if (compressedSize == UINT32_MAX || uncompressedSize == UINT32_MAX) {
        val zip64Sizes = extraBytes.readZip64Sizes(
            needsUncompressedSize = uncompressedSize == UINT32_MAX,
            needsCompressedSize = compressedSize == UINT32_MAX,
        )
        if (uncompressedSize == UINT32_MAX) uncompressedSize = zip64Sizes.uncompressedSize
        if (compressedSize == UINT32_MAX) compressedSize = zip64Sizes.compressedSize
    }

    val dataDescriptor = flags and DATA_DESCRIPTOR_FLAG != 0
    // Bit 3 writers usually store zeros here; a non-zero size can still be trusted for skipping.
    val compressedSizeAvailable = compressedSize != 0L || (!dataDescriptor && uncompressedSize == 0L)
    return StreamingLocalEntry(
        name = name,
        nameLength = nameLength,
        extraLength = extraLength,
        compressionMethod = compressionMethod,
        compressedSize = compressedSize,
        uncompressedSize = uncompressedSize,
        compressedSizeAvailable = compressedSizeAvailable,
        dataDescriptor = dataDescriptor,
    )
}

private fun skipEntryPayload(stream: PushbackInputStream, entry: StreamingLocalEntry) {
    if (entry.compressedSizeAvailable) {
        stream.skipFully(entry.compressedSize)
        if (entry.dataDescriptor) {
            // A zero uncompressed size next to bit 3 means the header left it out.
            stream.skipDataDescriptor(entry.compressedSize, entry.uncompressedSize.takeIf { it != 0L })
        }
        return
    }
    if (!entry.dataDescriptor) {
        throw IOException("ZIP entry compressed size is unavailable: ${entry.name}")
    }
    when (entry.compressionMethod) {
        STORED_METHOD -> throw IOException("Stored ZIP entry is missing a compressed size: ${entry.name}")

        DEFLATED_METHOD -> stream.skipDeflatedPayloadAndDescriptor()

        else -> throw IOException(
            "ZIP entry uses unsupported compression ${entry.compressionMethod} without a size: ${entry.name}",
        )
    }
}

private fun PushbackInputStream.skipDeflatedPayloadAndDescriptor() {
    val inflater = Inflater(true)
    val inputBuffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val outputBuffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var lastInputLength = 0
    try {
        while (!inflater.finished()) {
            if (inflater.needsInput()) {
                lastInputLength = read(inputBuffer)
                if (lastInputLength < 0) throw EOFException("Truncated deflated ZIP entry")
                inflater.setInput(inputBuffer, 0, lastInputLength)
            }
            val inflated = inflater.inflate(outputBuffer)
            if (inflated == 0 && inflater.needsDictionary()) {
                throw IOException("Dictionary-based deflate is unsupported")
            }
        }
        val remaining = inflater.remaining
        if (remaining > 0) {
            unread(inputBuffer, lastInputLength - remaining, remaining)
        }
        skipDataDescriptor(inflater.bytesRead, inflater.bytesWritten)
    } finally {
        inflater.end()
    }
}

/**
 * Headers do not reliably say whether a descriptor has a signature or 64-bit
 * sizes, so the layout is identified by the sizes it has to contain.
 */
private fun PushbackInputStream.skipDataDescriptor(compressedSize: Long, uncompressedSize: Long?) {
    val bytes = readFully(MAX_DATA_DESCRIPTOR_SIZE)
    val hasSignature = bytes.readUnsignedIntLittleEndian(0) == DATA_DESCRIPTOR_SIGNATURE
    val sizeOffsets = if (hasSignature) listOf(2 * INT_SIZE, INT_SIZE) else listOf(INT_SIZE)
    for (offset in sizeOffsets) {
        val matches32 = bytes.readUnsignedIntLittleEndian(offset) == compressedSize &&
            (uncompressedSize == null || bytes.readUnsignedIntLittleEndian(offset + INT_SIZE) == uncompressedSize)
        val matches64 = bytes.readSignedLongLittleEndian(offset) == compressedSize &&
            (uncompressedSize == null || bytes.readSignedLongLittleEndian(offset + LONG_SIZE) == uncompressedSize)
        // Without an uncompressed size both can match; four zero bytes then belong to a 64-bit size.
        val end = when {
            matches64 -> offset + 2 * LONG_SIZE
            matches32 -> offset + 2 * INT_SIZE
            else -> continue
        }
        unread(bytes, end, bytes.size - end)
        return
    }
    throw IOException("ZIP data descriptor does not match its entry")
}

/** Skips zero bytes used to align the next entry or the APK Signing Block. */
private fun PushbackInputStream.skipZeroPadding() {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val read = read(buffer)
        if (read < 0) throw EOFException("Unexpected end of ZIP stream")
        val paddingEnd = (0 until read).firstOrNull { buffer[it] != 0.toByte() } ?: continue
        unread(buffer, paddingEnd, read - paddingEnd)
        return
    }
}

/** Skips an APK Signing Block, or throws when the data is anything else. */
private fun PushbackInputStream.skipApkSigningBlock() {
    val blockSize = readFully(LONG_SIZE).readSignedLongLittleEndian(0)
    if (blockSize < APK_SIGNING_BLOCK_FOOTER_SIZE) {
        throw IOException("Unexpected data between ZIP entries")
    }
    skipFully(blockSize - APK_SIGNING_BLOCK_FOOTER_SIZE)
    val footer = readFully(APK_SIGNING_BLOCK_FOOTER_SIZE)
    val magic = String(footer, LONG_SIZE, footer.size - LONG_SIZE, StandardCharsets.US_ASCII)
    if (footer.readSignedLongLittleEndian(0) != blockSize || magic != APK_SIGNING_BLOCK_MAGIC) {
        throw IOException("Unexpected data between ZIP entries")
    }
}

private fun ByteArray.readZip64Sizes(
    needsUncompressedSize: Boolean,
    needsCompressedSize: Boolean,
): Zip64Sizes {
    var offset = 0
    while (offset + EXTRA_FIELD_HEADER_SIZE <= size) {
        val headerId = readUnsignedShortLittleEndian(offset)
        val dataSize = readUnsignedShortLittleEndian(offset + 2)
        val dataOffset = offset + EXTRA_FIELD_HEADER_SIZE
        val dataEnd = dataOffset + dataSize
        if (dataEnd > size) {
            throw IOException("Malformed ZIP extra field")
        }
        if (headerId == ZIP64_EXTRA_FIELD_ID) {
            val requiredSize = if (needsUncompressedSize && needsCompressedSize) 2 * LONG_SIZE else LONG_SIZE
            if (dataSize < requiredSize) {
                throw IOException("ZIP64 sizes are missing")
            }
            val uncompressedSize = if (needsUncompressedSize) {
                readSignedLongLittleEndian(dataOffset)
            } else {
                0L
            }
            val compressedSize = when {
                !needsCompressedSize -> 0L
                dataSize >= 2 * LONG_SIZE -> readSignedLongLittleEndian(dataOffset + LONG_SIZE)
                else -> readSignedLongLittleEndian(dataOffset)
            }
            if (uncompressedSize < 0L || compressedSize < 0L) {
                throw IOException("ZIP64 entry size exceeds supported range")
            }
            return Zip64Sizes(uncompressedSize, compressedSize)
        }
        offset = dataEnd
    }
    throw IOException("ZIP64 sizes are missing")
}

private fun InputStream.readFully(count: Int): ByteArray {
    val bytes = ByteArray(count)
    var offset = 0
    while (offset < count) {
        val read = read(bytes, offset, count - offset)
        if (read < 0) throw EOFException("Unexpected end of ZIP stream")
        offset += read
    }
    return bytes
}

private fun InputStream.skipFully(count: Long) {
    var remaining = count
    // InflaterInputStream.skip() goes through a 512-byte buffer, so read into a larger one.
    val buffer = ByteArray(minOf(SKIP_BUFFER_SIZE.toLong(), count).toInt())
    while (remaining > 0L) {
        val read = read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
        if (read < 0) throw EOFException("Unexpected end of ZIP payload")
        remaining -= read
    }
}

private fun ByteArray.readUnsignedShortLittleEndian(offset: Int): Int {
    if (offset < 0 || offset + SHORT_SIZE > size) {
        throw IOException("Truncated ZIP header")
    }
    return (this[offset].toInt() and 0xFF) or
        ((this[offset + 1].toInt() and 0xFF) shl Byte.SIZE_BITS)
}

private fun ByteArray.readUnsignedIntLittleEndian(offset: Int): Long {
    if (offset < 0 || offset + INT_SIZE > size) {
        throw IOException("Truncated ZIP header")
    }
    var result = 0L
    repeat(INT_SIZE) { index ->
        result = result or ((this[offset + index].toLong() and 0xFF) shl (index * Byte.SIZE_BITS))
    }
    return result
}

private fun ByteArray.readSignedLongLittleEndian(offset: Int): Long {
    if (offset < 0 || offset + LONG_SIZE > size) {
        throw IOException("Truncated ZIP64 extra field")
    }
    var result = 0L
    repeat(LONG_SIZE) { index ->
        result = result or ((this[offset + index].toLong() and 0xFF) shl (index * Byte.SIZE_BITS))
    }
    return result
}

private data class StreamingLocalEntry(
    val name: String,
    val nameLength: Int,
    val extraLength: Int,
    val compressionMethod: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val compressedSizeAvailable: Boolean,
    val dataDescriptor: Boolean,
)

private data class Zip64Sizes(val uncompressedSize: Long, val compressedSize: Long)

private const val LOCAL_FILE_HEADER_SIGNATURE = 0x04034B50L
private const val DATA_DESCRIPTOR_SIGNATURE = 0x08074B50L
private const val CENTRAL_DIRECTORY_SIGNATURE = 0x02014B50L
private const val END_OF_CENTRAL_DIRECTORY_SIGNATURE = 0x06054B50L
private const val ZIP64_END_OF_CENTRAL_DIRECTORY_SIGNATURE = 0x06064B50L
private const val ZIP64_END_OF_CENTRAL_DIRECTORY_LOCATOR_SIGNATURE = 0x07064B50L
private const val ZIP64_EXTRA_FIELD_ID = 0x0001
private const val UINT32_MAX = 0xFFFF_FFFFL
private const val ENCRYPTED_FLAG = 1 shl 0
private const val DATA_DESCRIPTOR_FLAG = 1 shl 3
private const val UTF8_FLAG = 1 shl 11
private const val STORED_METHOD = 0
private const val DEFLATED_METHOD = 8
private const val MAX_ENTRY_COUNT = 100_000
private const val MAX_METADATA_BYTES = 64L * 1024L * 1024L
private const val SIGNATURE_SIZE = 4
private const val LOCAL_FILE_HEADER_SIZE = 30
private const val LOCAL_HEADER_REMAINING_SIZE = 26
private const val EXTRA_FIELD_HEADER_SIZE = 4
private const val SHORT_SIZE = 2
private const val INT_SIZE = 4
private const val LONG_SIZE = 8
private const val MAX_DATA_DESCRIPTOR_SIZE = 2 * INT_SIZE + 2 * LONG_SIZE
private const val APK_SIGNING_BLOCK_FOOTER_SIZE = 24
private const val APK_SIGNING_BLOCK_MAGIC = "APK Sig Block 42"
private const val SKIP_BUFFER_SIZE = 64 * 1024
private const val PUSHBACK_BUFFER_SIZE = 64 * 1024
private val CP437: Charset = runCatching { Charset.forName("Cp437") }
    .getOrDefault(StandardCharsets.ISO_8859_1)
