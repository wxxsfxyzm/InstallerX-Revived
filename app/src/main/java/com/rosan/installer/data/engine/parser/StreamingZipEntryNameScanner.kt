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
 */
internal fun scanStreamingZipEntryNames(input: InputStream): List<Pair<String, Boolean>> {
    val stream = PushbackInputStream(input, PUSHBACK_BUFFER_SIZE)
    val entries = mutableListOf<Pair<String, Boolean>>()
    var metadataBytes = 0L

    while (true) {
        val signatureBytes = stream.readFullyOrNull(SIGNATURE_SIZE) ?: return entries
        when (val signature = signatureBytes.readUnsignedIntLittleEndian(0)) {
            LOCAL_FILE_HEADER_SIGNATURE -> {
                if (entries.size >= MAX_ENTRY_COUNT) {
                    throw IOException("ZIP local-header count exceeds $MAX_ENTRY_COUNT")
                }
                val entry = readLocalEntry(stream)
                metadataBytes += LOCAL_FILE_HEADER_SIZE + entry.nameLength + entry.extraLength
                if (metadataBytes > MAX_METADATA_BYTES) {
                    throw IOException("ZIP local-header metadata exceeds $MAX_METADATA_BYTES bytes")
                }
                entries += entry.name to entry.name.endsWith("/")
                skipEntryPayload(stream, entry)
            }

            CENTRAL_DIRECTORY_SIGNATURE,
            END_OF_CENTRAL_DIRECTORY_SIGNATURE,
            ZIP64_END_OF_CENTRAL_DIRECTORY_SIGNATURE,
            ZIP64_END_OF_CENTRAL_DIRECTORY_LOCATOR_SIGNATURE,
            -> return entries

            else -> {
                // APK Signature Scheme v2+ inserts a signing block after the last payload.
                // Its leading size field is not a ZIP signature, so stop once names are known.
                if (entries.isEmpty()) {
                    throw IOException("Unexpected ZIP signature 0x${signature.toString(16)}")
                }
                return entries
            }
        }
    }
}

private fun readLocalEntry(stream: PushbackInputStream): StreamingLocalEntry {
    val header = stream.readFully(LOCAL_HEADER_REMAINING_SIZE)
    val versionNeeded = header.readUnsignedShortLittleEndian(0)
    val flags = header.readUnsignedShortLittleEndian(2)
    val compressionMethod = header.readUnsignedShortLittleEndian(4)
    var compressedSize = header.readUnsignedIntLittleEndian(14)
    var uncompressedSize = header.readUnsignedIntLittleEndian(18)
    val nameLength = header.readUnsignedShortLittleEndian(22)
    val extraLength = header.readUnsignedShortLittleEndian(24)

    if (flags and ENCRYPTED_FLAG != 0) {
        throw IOException("Encrypted ZIP entry is unsupported")
    }
    if (nameLength == 0) {
        throw IOException("ZIP entry has an empty name")
    }

    val nameBytes = stream.readFully(nameLength)
    val extraBytes = if (extraLength > 0) stream.readFully(extraLength) else ByteArray(0)
    val nameCharset = if (flags and UTF8_FLAG != 0) StandardCharsets.UTF_8 else CP437
    val name = String(nameBytes, nameCharset)
    if ('\u0000' in name) {
        throw IOException("ZIP entry name contains a NUL byte")
    }

    val zip64Descriptor = versionNeeded >= ZIP64_VERSION_NEEDED ||
        compressedSize == UINT32_MAX ||
        uncompressedSize == UINT32_MAX ||
        extraBytes.containsZip64ExtraField()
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
        compressedSizeAvailable = compressedSizeAvailable,
        dataDescriptor = dataDescriptor,
        zip64Descriptor = zip64Descriptor,
    )
}

private fun skipEntryPayload(stream: PushbackInputStream, entry: StreamingLocalEntry) {
    if (entry.compressedSizeAvailable) {
        stream.skipFully(entry.compressedSize)
        if (entry.dataDescriptor) {
            stream.skipDataDescriptor(entry.zip64Descriptor)
        }
        return
    }
    if (!entry.dataDescriptor) {
        throw IOException("ZIP entry compressed size is unavailable: ${entry.name}")
    }
    when (entry.compressionMethod) {
        STORED_METHOD -> throw IOException("Stored ZIP entry is missing a compressed size: ${entry.name}")

        DEFLATED_METHOD -> stream.inflateDeflatedPayload()

        else -> throw IOException(
            "ZIP entry uses unsupported compression ${entry.compressionMethod} without a size: ${entry.name}",
        )
    }
    stream.skipDataDescriptor(entry.zip64Descriptor)
}

private fun PushbackInputStream.inflateDeflatedPayload() {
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
    } finally {
        inflater.end()
    }
}

private fun PushbackInputStream.skipDataDescriptor(zip64: Boolean) {
    val first = readFully(INT_SIZE).readUnsignedIntLittleEndian(0)
    if (first == DATA_DESCRIPTOR_SIGNATURE) {
        skipFully(INT_SIZE.toLong())
    }
    skipFully(if (zip64) 2L * LONG_SIZE else 2L * INT_SIZE)
}

private fun ByteArray.containsZip64ExtraField(): Boolean {
    var offset = 0
    while (offset + EXTRA_FIELD_HEADER_SIZE <= size) {
        val headerId = readUnsignedShortLittleEndian(offset)
        val dataSize = readUnsignedShortLittleEndian(offset + 2)
        val dataEnd = offset + EXTRA_FIELD_HEADER_SIZE + dataSize
        if (dataEnd > size) return false
        if (headerId == ZIP64_EXTRA_FIELD_ID) return true
        offset = dataEnd
    }
    return false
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

private fun InputStream.readFullyOrNull(count: Int): ByteArray? {
    val bytes = ByteArray(count)
    var offset = 0
    while (offset < count) {
        val read = read(bytes, offset, count - offset)
        if (read < 0) {
            if (offset == 0) return null
            throw EOFException("Unexpected end of ZIP stream")
        }
        offset += read
    }
    return bytes
}

private fun InputStream.skipFully(count: Long) {
    var remaining = count
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (remaining > 0L) {
        val skipped = skip(remaining)
        if (skipped > 0L) {
            remaining -= skipped
            continue
        }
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
    val compressedSizeAvailable: Boolean,
    val dataDescriptor: Boolean,
    val zip64Descriptor: Boolean,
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
private const val ZIP64_VERSION_NEEDED = 45
private const val MAX_ENTRY_COUNT = 100_000
private const val MAX_METADATA_BYTES = 64L * 1024L * 1024L
private const val SIGNATURE_SIZE = 4
private const val LOCAL_FILE_HEADER_SIZE = 30
private const val LOCAL_HEADER_REMAINING_SIZE = 26
private const val EXTRA_FIELD_HEADER_SIZE = 4
private const val SHORT_SIZE = 2
private const val INT_SIZE = 4
private const val LONG_SIZE = 8
private const val PUSHBACK_BUFFER_SIZE = 64 * 1024
private val CP437: Charset = runCatching { Charset.forName("Cp437") }
    .getOrDefault(StandardCharsets.ISO_8859_1)
