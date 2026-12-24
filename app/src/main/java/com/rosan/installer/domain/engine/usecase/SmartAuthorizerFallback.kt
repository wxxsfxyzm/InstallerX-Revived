// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.privileged.exception.PrivilegedException
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.ConfigModel
import com.rosan.installer.domain.settings.model.preferences.SmartAuthorizerCandidate
import com.rosan.installer.domain.settings.model.preferences.SmartAuthorizerPreferences
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import com.rosan.installer.domain.settings.repository.StringSetting
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Reads the Lab smart authorization settings shared by installation and uninstallation.
 */
class GetSmartAuthorizerCandidatesUseCase(
    private val appSettingsRepo: AppSettingsRepository,
    private val capabilityProvider: DeviceCapabilityProvider,
) {
    /**
     * Returns the authorizers to try in order, or an empty list when smart authorization is off.
     */
    suspend operator fun invoke(config: ConfigModel): List<Authorizer> {
        if (!appSettingsRepo.getBoolean(BooleanSetting.TryMultipleAuthorizersOnInstall, false).first()) {
            return emptyList()
        }
        val fallbacks = SmartAuthorizerPreferences.decode(
            value = appSettingsRepo.getString(StringSetting.SmartAuthorizerCandidates).first(),
            isSessionInstallSupported = capabilityProvider.isSessionInstallSupported,
        )
        return smartAuthorizerCandidates(config, fallbacks)
    }
}

/** The selected authorizer goes first, followed by the enabled fallback list. */
internal fun smartAuthorizerCandidates(
    config: ConfigModel,
    fallbacks: List<SmartAuthorizerCandidate>,
): List<Authorizer> = buildList {
    if (config.authorizer != Authorizer.Global) add(config.authorizer)
    addAll(fallbacks.filter { it.enabled }.map { it.authorizer })
}.filter { authorizer ->
    authorizer != Authorizer.Global &&
        (authorizer != Authorizer.Customize || config.customizeAuthorizer.isNotBlank())
}.distinct()

/**
 * Runs [attempt] with each candidate until one is available.
 *
 * Only [PrivilegedException] moves on to the next candidate. Any other failure, such as the
 * system rejecting the operation, is thrown as is. With no candidates, [config] is used directly.
 */
internal suspend fun <T> withAuthorizerFallback(
    config: ConfigModel,
    candidates: List<Authorizer>,
    attempt: suspend (ConfigModel) -> T,
): T {
    if (candidates.isEmpty()) return attempt(config)

    var lastFailure: PrivilegedException? = null
    for (authorizer in candidates) {
        try {
            return attempt(config.copy(authorizer = authorizer))
        } catch (e: PrivilegedException) {
            lastFailure?.let(e::addSuppressed)
            lastFailure = e
            Timber.w(e, "Authorizer $authorizer unavailable, trying next candidate.")
        }
    }
    throw checkNotNull(lastFailure)
}
