// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.engine.parser.strategy

import com.rosan.installer.data.engine.parser.ApkParser
import com.rosan.installer.data.engine.parser.UnifiedZipFile
import com.rosan.installer.data.engine.parser.parseSplitMetadata
import com.rosan.installer.data.engine.signature.PendingApkSignatureAnalyzer
import com.rosan.installer.domain.engine.model.AnalyseExtraEntity
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.settings.model.config.ConfigModel
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import timber.log.Timber

class ApksStrategy(private val apkParser: ApkParser, private val pendingApkSignatureAnalyzer: PendingApkSignatureAnalyzer) : AnalysisStrategy {
    override suspend fun analyze(
        config: ConfigModel,
        data: DataEntity,
        zipFile: UnifiedZipFile?,
        extra: AnalyseExtraEntity,
    ): List<AppEntity> = coroutineScope {
        require(data is DataEntity.FileEntity) { "APKS requires a FileEntity" }
        val archive = requireNotNull(zipFile) { "APKS requires a unified ZIP file" }

        Timber.d("ApksStrategy: Starting analysis for source: ${data.source}")
        val entries = archive.entries
        Timber.d("ApksStrategy: Container contains ${entries.size} entries.")

        // 1. Identify Base and Splits
        // Use 'File(entry.name).name' to handle nested directories (e.g., "splits/base-master.apk")
        val baseEntry = entries.find { entry -> entry.name.isBaseApkName() }

        if (baseEntry == null) {
            Timber.e(
                "ApksStrategy: CRITICAL - Base APK not found. Checked for 'base.apk' or 'base-master.apk' in all directories.",
            )
            // Log available entries to help debugging if this still fails
            entries.take(10).forEach { Timber.d("ApksStrategy: Available entry: ${it.name}") }
            return@coroutineScope emptyList()
        }

        Timber.d("ApksStrategy: Base APK identified: ${baseEntry.name}")
        val checkSignatures = extra.checkAppSignature

        // 2. Parse Base APK (Heavy operation - needs Icon/Label)
        val baseDeferred = async {
            Timber.d("ApksStrategy: Parsing base entry full details...")
            apkParser.parseArchiveEntryFull(archive, baseEntry, data, extra)
        }

        // 3. Process Splits (Lightweight operation)
        val splitEntities = entries
            .filter { entry ->
                val fileName = File(entry.name).name

                // Condition 1: Must end with .apk
                // Condition 2: Must not be the base entry itself
                // Condition 3: Filter out files starting with "base-master" (e.g., base-master_2.apk)
                //              We assume only the exact "base-master.apk" (handled as baseEntry) is valid.
                val isValidSplit = entry.name.endsWith(".apk", true) &&
                    entry.name != baseEntry.name &&
                    !fileName.startsWith("base-master", true)

                if (!isValidSplit && entry.name.endsWith(".apk", true) && entry.name != baseEntry.name) {
                    Timber.d("ApksStrategy: Skipping invalid split file: ${entry.name}")
                }

                isValidSplit
            }
            .map { entry ->
                // Extract filename without extension, handling paths like "splits/base-xx.apk"
                val rawName = File(entry.name).nameWithoutExtension
                val splitName = rawName.removePrefix("split_")

                Timber.d("ApksStrategy: Found split: ${entry.name} -> Name: $splitName")
                entry to splitName
            }

        Timber.d("ApksStrategy: Waiting for base APK parsing to complete...")
        val baseResult = baseDeferred.await().firstOrNull() as? AppEntity.BaseEntity

        if (baseResult == null) {
            Timber.e("ApksStrategy: Base APK parsing returned null or invalid type.")
            return@coroutineScope emptyList()
        }

        Timber.d("ApksStrategy: Base parsed. Package: ${baseResult.packageName}, Version: ${baseResult.versionName}")

        val finalBase = baseResult.copy(sourceType = extra.dataType)

        val splits = splitEntities.map { (entry, name) ->
            val metadata = name.parseSplitMetadata()
            val entryData = archive.toDataEntity(entry, data, deferLocalHeader = true)

            // Selection can still change in the install UI, so scan feature
            // splits once here. Config splits skip the scan, and the nested
            // APK is read as a stream instead of extracted to a temp file.
            val (parsedArchitectures, architecturesParsed) = apkParser.scanSplitArchitecturesIfNeeded(
                metadata,
                archive,
                entry,
                data,
                extra,
            )
            AppEntity.SplitEntity(
                packageName = finalBase.packageName,
                data = entryData,
                splitName = name,
                targetSdk = finalBase.targetSdk,
                minSdk = finalBase.minSdk,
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
        }

        Timber.d("ApksStrategy: Analysis finished. Returning 1 base + ${splits.size} splits.")
        listOf(finalBase) + splits
    }

    private fun String.isBaseApkName(): Boolean {
        val fileName = File(this).name
        return fileName.equals("base.apk", ignoreCase = true) ||
            fileName.equals("base-master.apk", ignoreCase = true)
    }
}
