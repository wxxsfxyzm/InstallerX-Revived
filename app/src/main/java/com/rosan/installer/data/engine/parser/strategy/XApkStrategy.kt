// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser.strategy

import android.graphics.drawable.Drawable
import com.rosan.installer.data.engine.parser.ApkParser
import com.rosan.installer.data.engine.parser.UnifiedZipFile
import com.rosan.installer.data.engine.parser.openContainerMetadata
import com.rosan.installer.data.engine.parser.parseSplitMetadata
import com.rosan.installer.data.engine.parser.resolveApkIcon
import com.rosan.installer.data.engine.parser.shouldLoadApkIcon
import com.rosan.installer.data.engine.signature.PendingApkSignatureAnalyzer
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.AppSignatureInfo
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.preferences.NetworkAppNameSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

class XApkStrategy(
    private val json: Json,
    // Inject ApkParser to handle fallback analysis for Base APK
    private val apkParser: ApkParser,
    private val pendingApkSignatureAnalyzer: PendingApkSignatureAnalyzer,
) : AnalysisStrategy {

    @OptIn(ExperimentalSerializationApi::class)
    override suspend fun analyze(
        config: ConfigModel,
        data: DataEntity,
        zipFile: UnifiedZipFile?,
        extra: AnalyseExtraEntity,
    ): List<AppEntity> {
        val archive = requireNotNull(zipFile)
        require(data is DataEntity.FileEntity)
        val checkSignatures = extra.checkAppSignature

        // 1. Parse Manifest
        val manifestEntry = archive.getEntry("manifest.json") ?: return emptyList()
        val manifest = withContext(Dispatchers.IO) {
            archive.openContainerMetadata(manifestEntry)
        }.use {
            json.decodeFromStream<Manifest>(it)
        }

        // 2. Load Icon (if available)
        val icon = resolveApkIcon(
            data = data,
            loadPrimaryIcon = {
                archive.getEntry("icon.png")?.let { entry ->
                    archive.openEntry(entry).use { input -> Drawable.createFromStream(input, entry.name) }
                }
            },
            loadRoundIcon = { null },
        )

        // 3. Map Splits to Entities
        return manifest.splits.flatMap { split ->
            val entryName = split.name
            // Construct the virtual data entity for the entry
            val entry = archive.getEntry(entryName) ?: return@flatMap emptyList()
            val entryData = archive.toDataEntity(entry, data, deferLocalHeader = true)

            val file = File(entryName)
            when (file.extension) {
                "apk" -> {
                    val splitName = if (split.splitName == "base") null else split.splitName

                    val entity = if (!splitName.isNullOrEmpty()) {
                        val metadata = splitName.parseSplitMetadata()

                        val (parsedArchitectures, architecturesParsed) = apkParser.scanSplitArchitecturesIfNeeded(
                            metadata,
                            archive,
                            entry,
                            data,
                            extra,
                        )
                        AppEntity.SplitEntity(
                            packageName = manifest.packageName,
                            data = entryData,
                            splitName = splitName,
                            targetSdk = manifest.targetSdk,
                            minSdk = manifest.minSdk,
                            arch = null,
                            sourceType = extra.dataType,
                            type = metadata.type,
                            filterType = metadata.filterType,
                            configValue = metadata.configValue,
                            signatureInfo = if (checkSignatures) {
                                pendingApkSignatureAnalyzer.analyze(entryData, extra.cacheDirectory, checkSourceStamp = extra.checkSourceStamp)
                            } else {
                                null
                            },
                            parsedArchitectures = parsedArchitectures,
                            architecturesParsed = architecturesParsed,
                        )
                    } else {
                        // Handle Base APK
                        var resolvedLabel = manifest.label
                        var resolvedIcon = icon
                        var signatureInfo: AppSignatureInfo? = null
                        var parsedBase: AppEntity.BaseEntity? = null
                        var parsedPermissions: List<String>? = null
                        var parsedDeclaredDangerous: Set<String> = emptySet()
                        var parsedTargetSdk: String? = null

                        // The JSON label does not replace resources needed for a missing container icon.
                        if (resolvedLabel.isNullOrBlank() || data.networkAppNameSource == NetworkAppNameSource.ApkResources ||
                            (resolvedIcon == null && data.shouldLoadApkIcon())
                        ) {
                            val parsedEntities = apkParser.parseArchiveEntryFull(archive, entry, data, extra)
                            parsedBase = parsedEntities.firstOrNull { it is AppEntity.BaseEntity } as? AppEntity.BaseEntity

                            if (parsedBase != null) {
                                resolvedLabel = parsedBase.label ?: resolvedLabel
                                // Optionally fallback the icon as well if missing from zip root
                                if (resolvedIcon == null) {
                                    resolvedIcon = parsedBase.icon
                                }
                                signatureInfo = parsedBase.signatureInfo
                                parsedPermissions = parsedBase.permissions
                                parsedDeclaredDangerous = parsedBase.declaredDangerousPermissions
                                parsedTargetSdk = parsedBase.targetSdk
                                // XAPK keeps the original entry entity for installation. A temporary
                                // APK created solely for label/icon analysis is no longer needed.
                                val parsedData = parsedBase.data
                                if (parsedData is DataEntity.FileEntity &&
                                    parsedData !is DataEntity.FileDescriptorEntity &&
                                    parsedData.source === entryData
                                ) {
                                    File(parsedData.path).delete()
                                }
                            }
                        }

                        // Container metadata already supplied label/icon. Stream the
                        // nested base APK for native library names instead of parsing
                        // the manifest or copying the APK to a temp file.
                        val (parsedArch, parsedArchitectures) = apkParser.resolveContainerBaseArchitectures(
                            parsedBase,
                            archive,
                            entry,
                            data,
                            extra,
                        )

                        if (parsedPermissions == null) {
                            // Container metadata supplied label/icon, but permission
                            // notices still need the base manifest
                            apkParser.parseArchiveEntryMetadata(archive, entry, data, extra)?.let { metadata ->
                                parsedPermissions = metadata.permissions
                                parsedDeclaredDangerous = metadata.declaredDangerousPermissions
                                parsedTargetSdk = metadata.targetSdk
                            }
                        }

                        if (signatureInfo == null && checkSignatures) {
                            signatureInfo = pendingApkSignatureAnalyzer.analyze(entryData, extra.cacheDirectory, checkSourceStamp = extra.checkSourceStamp)
                        }

                        AppEntity.BaseEntity(
                            packageName = manifest.packageName,
                            sharedUserId = null,
                            data = entryData,
                            versionCode = manifest.versionCode,
                            versionName = manifest.versionName,
                            label = resolvedLabel,
                            icon = resolvedIcon,
                            targetSdk = resolveXapkTargetSdk(manifest.targetSdk, parsedTargetSdk),
                            minSdk = manifest.minSdk,
                            arch = parsedArch,
                            architectures = parsedArchitectures,
                            permissions = parsedPermissions,
                            declaredDangerousPermissions = parsedDeclaredDangerous,
                            sourceType = extra.dataType,
                            signatureHash = signatureInfo?.primarySha256,
                            signatureInfo = signatureInfo,
                        )
                    }
                    listOf(entity)
                }

                "dm" -> {
                    val dmName = file.nameWithoutExtension
                    if (dmName.isNotEmpty()) {
                        listOf(
                            AppEntity.DexMetadataEntity(
                                packageName = manifest.packageName,
                                data = entryData,
                                dmName = dmName,
                                targetSdk = manifest.targetSdk,
                                minSdk = manifest.minSdk,
                                sourceType = extra.dataType,
                            ),
                        )
                    } else {
                        emptyList()
                    }
                }

                else -> emptyList()
            }
        }
    }

    @Serializable
    private data class Manifest(
        @SerialName("package_name") val packageName: String,
        @SerialName("version_code") @Serializable(with = FlexibleXapkVersionCodeSerializer::class) val versionCode: Long,
        // Assign default value null to prevent MissingFieldException when the key is missing in JSON
        @SerialName("version_name") val versionNameStr: String? = null,
        // Assign default value null to fix the crash
        @SerialName("name") val label: String? = null,
        @SerialName("split_apks") val splits: List<Split>,
        @SerialName("min_sdk_version") val minSdk: String? = null,
        @SerialName("target_sdk_version") val targetSdk: String? = null,
    ) {
        val versionName: String = versionNameStr ?: ""

        @Serializable
        data class Split(@SerialName("file") val name: String, @SerialName("id") val splitName: String)
    }
}

private object FlexibleXapkVersionCodeSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleXapkVersionCode", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeLong(value)

    override fun deserialize(decoder: Decoder): Long = try {
        decoder.decodeLong()
    } catch (_: Exception) {
        try {
            decoder.decodeString().toLong()
        } catch (e: Exception) {
            throw SerializationException("Expected string or number for XAPK version_code", e)
        }
    }
}

/** Container JSON target SDK wins; the parsed base manifest is the fallback. */
internal fun resolveXapkTargetSdk(manifestTargetSdk: String?, parsedTargetSdk: String?): String? = manifestTargetSdk?.takeIf { it.isNotBlank() } ?: parsedTargetSdk
