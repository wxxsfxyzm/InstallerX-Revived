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
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.preferences.NetworkAppNameSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream

class ApkmStrategy(
    private val json: Json,
    private val pendingApkSignatureAnalyzer: PendingApkSignatureAnalyzer,
    private val apkParser: ApkParser,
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

        // 1. Parse Info
        val infoEntry = archive.getEntry("info.json") ?: return emptyList()
        val manifest = withContext(Dispatchers.IO) {
            archive.openContainerMetadata(infoEntry)
        }.use {
            json.decodeFromStream<Manifest>(it)
        }

        // 2. Load Icon
        val icon = resolveApkIcon(
            data = data,
            loadPrimaryIcon = {
                archive.getEntry("icon.png")?.let { entry ->
                    archive.openEntry(entry).use { input -> Drawable.createFromStream(input, entry.name) }
                }
            },
            loadRoundIcon = { null },
        )

        // 3. Iterate all entries (ApkM usually just lists files flatly)
        return archive.entries.asSequence()
            .filter { !it.isDirectory }
            .flatMap { entry ->
                val entryName = entry.name
                val entryData = archive.toDataEntity(entry, data, deferLocalHeader = true)
                val file = File(entryName)

                when (file.extension) {
                    "apk" -> {
                        val nameWithoutExt = file.nameWithoutExtension
                        val splitName = if (nameWithoutExt == "base") null else nameWithoutExt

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
                                targetSdk = null, // APKM doesn't provide targetSdk in json
                                minSdk = manifest.minApi,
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
                            val fullyParsedBase = if (data.networkAppNameSource == NetworkAppNameSource.ApkResources ||
                                (icon == null && data.shouldLoadApkIcon())
                            ) {
                                apkParser.parseArchiveEntryFull(archive, entry, data, extra)
                                    .filterIsInstance<AppEntity.BaseEntity>().firstOrNull()
                            } else {
                                null
                            }
                            // Container metadata supplied label/icon, but permission
                            // notices still need the base manifest
                            val parsedBase = fullyParsedBase
                                ?: apkParser.parseArchiveEntryMetadata(archive, entry, data, extra)
                            // Container metadata already supplied label/icon. Stream the
                            // nested base APK for native library names instead of parsing
                            // the manifest or copying the APK to a temp file.
                            val (arch, architectures) = apkParser.resolveContainerBaseArchitectures(
                                // The manifest-only parse does not read native libraries
                                fullyParsedBase,
                                archive,
                                entry,
                                data,
                                extra,
                            )
                            val signatureInfo = parsedBase?.signatureInfo ?: if (checkSignatures) {
                                pendingApkSignatureAnalyzer.analyze(entryData, extra.cacheDirectory, checkSourceStamp = extra.checkSourceStamp)
                            } else {
                                null
                            }
                            AppEntity.BaseEntity(
                                packageName = manifest.packageName,
                                sharedUserId = null,
                                data = entryData,
                                versionCode = manifest.versionCode,
                                versionName = manifest.versionName,
                                label = parsedBase?.label ?: manifest.label,
                                icon = icon ?: parsedBase?.icon,
                                targetSdk = parsedBase?.targetSdk,
                                minSdk = manifest.minApi,
                                arch = arch,
                                architectures = architectures,
                                permissions = parsedBase?.permissions,
                                declaredDangerousPermissions = parsedBase?.declaredDangerousPermissions.orEmpty(),
                                sourceType = extra.dataType,
                                signatureHash = signatureInfo?.primarySha256,
                                signatureInfo = signatureInfo,
                            )
                        }
                        sequenceOf(entity)
                    }

                    "dm" -> {
                        val dmName = file.nameWithoutExtension
                        if (dmName.isNotEmpty()) {
                            sequenceOf(
                                AppEntity.DexMetadataEntity(
                                    packageName = manifest.packageName,
                                    data = entryData,
                                    dmName = dmName,
                                    targetSdk = null,
                                    minSdk = manifest.minApi,
                                    sourceType = extra.dataType,
                                ),
                            )
                        } else {
                            emptySequence()
                        }
                    }

                    else -> emptySequence()
                }
            }.toList()
    }

    @Serializable
    private data class Manifest(
        @SerialName("pname") val packageName: String,
        @SerialName("versioncode") private val versionCodeStr: String,
        @SerialName("release_version") val releaseVersion: String?,
        @SerialName("app_name") val appName: String?,
        @SerialName("apk_title") val apkTitle: String?,
        @SerialName("release_title") val releaseTitle: String?,
        @SerialName("min_api") val minApi: String? = null,
    ) {
        val versionCode: Long = versionCodeStr.toLong()
        val versionName: String = releaseVersion ?: ""
        val label: String? = appName ?: apkTitle ?: releaseTitle
    }
}
