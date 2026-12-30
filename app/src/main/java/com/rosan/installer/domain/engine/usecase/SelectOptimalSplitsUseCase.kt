// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.domain.engine.model.install.SessionMode
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.model.source.FilterType
import com.rosan.installer.domain.session.model.SelectInstallEntity
import com.rosan.installer.util.convertLegacyLanguageCode
import timber.log.Timber

/**
 * A Domain UseCase responsible for determining the optimal set of APK splits/bases to install
 * based on user configuration and device hardware/language preferences.
 */
class SelectOptimalSplitsUseCase {

    operator fun invoke(
        splitChooseAll: Boolean,
        apkChooseAll: Boolean,
        entities: List<AppEntity>,
        sessionType: DataType,
        sessionMode: SessionMode, // Added to correctly identify single-app contexts
    ): List<SelectInstallEntity> {
        // Demote batch session types to single-app types if only one app package is present.
        // This prevents incorrect selection logic where the only app gets deselected.
        val effectiveSessionType = if (sessionMode == SessionMode.Single &&
            (
                sessionType == DataType.MULTI_APK_ZIP ||
                    sessionType == DataType.MULTI_APK ||
                    sessionType == DataType.MIXED_MODULE_APK ||
                    sessionType == DataType.MIXED_MODULE_ZIP
                )
        ) {
            val hasSplits = entities.any { it is AppEntity.SplitEntity }
            if (hasSplits) DataType.APKS else DataType.APK
        } else {
            sessionType
        }

        Timber.d(
            "SelectionStrategy: Starting selection for ${entities.size} entities. Original Type: $sessionType, Effective Type: $effectiveSessionType, SessionMode: $sessionMode",
        )

        // Use the authoritative session mode passed from the repository instead of guessing by container type
        val isBatchMode = sessionMode == SessionMode.Batch

        // Extract bases early to determine the effective choice logic
        val bases = entities.filterIsInstance<AppEntity.BaseEntity>()

        val isMixedModule = effectiveSessionType == DataType.MIXED_MODULE_APK || effectiveSessionType == DataType.MIXED_MODULE_ZIP

        val recommended = findRecommendedEntities(entities, bases, splitChooseAll)

        // Packages of a batch start unselected unless the profile selects all of them. A single app is always
        // selected, and so is the best version when a package comes in several.
        val selectPackage = when {
            isMixedModule -> apkChooseAll
            bases.isEmpty() || bases.size > 1 -> true
            else -> !isBatchMode || apkChooseAll
        }

        return entities.map { entity ->
            val isRecommended = entity in recommended
            SelectInstallEntity(
                app = entity,
                selected = if (entity is AppEntity.ModuleEntity) !isMixedModule else selectPackage && isRecommended,
                recommended = isRecommended,
            )
        }
    }

    /** The files to install for a package: one base, and the splits that suit this device. */
    private fun findRecommendedEntities(
        entities: List<AppEntity>,
        bases: List<AppEntity.BaseEntity>,
        splitChooseAll: Boolean,
    ): Set<AppEntity> {
        // Several bases are alternative versions, and it is unknown which of them the splits belong to.
        if (bases.size > 1) return setOfNotNull(findBestBase(bases))
        // A lone split is what the user asked for, even if it does not suit the device.
        if (entities.size == 1) return entities.toSet()

        val splits = entities.filterIsInstance<AppEntity.SplitEntity>()
        val selectedSplits = if (splitChooseAll) splits.toSet() else selectOptimalSplits(splits)
        return entities.filterTo(mutableSetOf()) { it !is AppEntity.SplitEntity || it in selectedSplits }
    }

    private fun selectOptimalSplits(splits: List<AppEntity.SplitEntity>): Set<AppEntity.SplitEntity> {
        if (splits.isEmpty()) return emptySet()

        val availableAbis = splits.filter { it.filterType == FilterType.ABI }.mapNotNull { it.configValue }.toSet()
        val deviceAbis = DeviceConfig.supportedArchitectures.map { it.arch }
        val targetAbi = findBestDeviceMatch(availableAbis, deviceAbis)

        val availableDensities = splits.filter { it.filterType == FilterType.DENSITY }.mapNotNull { it.configValue }.toSet()
        val deviceDensities = DeviceConfig.supportedDensities.map { it.key }
        val targetDensity = findBestDeviceMatch(availableDensities, deviceDensities)

        val availableLangs = splits.filter { it.filterType == FilterType.LANGUAGE }.mapNotNull { it.configValue }.toSet()
        val targetLangs = findBestLanguageMatches(availableLangs)

        return splits.filter { split ->
            when (split.filterType) {
                FilterType.NONE -> true
                FilterType.ABI -> split.configValue == targetAbi
                FilterType.DENSITY -> split.configValue == targetDensity
                FilterType.LANGUAGE -> split.configValue in targetLangs
            }
        }.toSet()
    }

    private fun findBestDeviceMatch(candidates: Set<String>, devicePreferences: List<String>): String? = devicePreferences.firstOrNull {
        it in candidates
    }

    private fun findBestLanguageMatches(candidates: Set<String>): Set<String> {
        if (candidates.isEmpty()) return emptySet()
        val deviceLangs = DeviceConfig.supportedLocales.map { it.convertLegacyLanguageCode() }
        val selected = mutableSetOf<String>()

        val exactMatches = candidates.filter { lang -> deviceLangs.contains(lang) }
        selected.addAll(exactMatches)

        if (selected.isEmpty()) {
            val primaryBase = deviceLangs.firstOrNull()?.substringBefore('-')
            if (primaryBase != null) {
                candidates.firstOrNull { it.startsWith(primaryBase) }?.let { selected.add(it) }
            }
        }
        return selected
    }

    private fun findBestBase(bases: List<AppEntity.BaseEntity>): AppEntity.BaseEntity? {
        if (bases.isEmpty()) return null
        if (bases.size == 1) return bases.first()

        val deviceAbis by lazy { DeviceConfig.supportedArchitectures.map { it.arch } }
        val sorted = bases.sortedWith(
            compareBy<AppEntity.BaseEntity> { base ->
                val abiIndex = base.arch?.let { deviceAbis.indexOf(it.arch) } ?: -1
                if (abiIndex == -1) Int.MAX_VALUE else abiIndex
            }
                .thenByDescending { it.versionCode }
                .thenByDescending { it.versionName },
        )
        return sorted.firstOrNull()
    }
}
