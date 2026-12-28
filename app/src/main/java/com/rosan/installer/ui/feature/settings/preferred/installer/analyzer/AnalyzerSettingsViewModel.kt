// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.analyzer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import com.rosan.installer.domain.settings.usecase.settings.UpdateSettingUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AnalyzerSettingsViewModel(appSettingsRepo: AppSettingsRepository, private val updateSetting: UpdateSettingUseCase) : ViewModel() {

    val state: StateFlow<AnalyzerSettingsState> = appSettingsRepo.preferencesFlow.map { prefs ->
        AnalyzerSettingsState(
            checkAppSignature = prefs.checkAppSignature,
            checkSourceStamp = prefs.checkSourceStamp,
            showSignatureInfoOnMatch = prefs.showSignatureInfoOnMatch,
            showSignatureDetails = prefs.showSignatureDetails,
            showArchitectureInfo = prefs.showArchitectureInfo,
            scanBundleArchitectures = prefs.scanBundleArchitectures,
            detectXposedModule = prefs.detectXposedModule,
            quickOpenLSPosed = prefs.quickOpenLSPosed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AnalyzerSettingsState(),
    )

    fun dispatch(action: AnalyzerSettingsAction) {
        when (action) {
            is AnalyzerSettingsAction.ChangeCheckAppSignature -> viewModelScope.launch {
                updateSetting(BooleanSetting.CheckAppSignature, action.check)
            }

            is AnalyzerSettingsAction.ChangeCheckSourceStamp -> viewModelScope.launch {
                updateSetting(BooleanSetting.CheckSourceStamp, action.check)
            }

            is AnalyzerSettingsAction.ChangeShowSignatureInfoOnMatch -> viewModelScope.launch {
                updateSetting(BooleanSetting.ShowSignatureInfoOnMatch, action.show)
            }

            is AnalyzerSettingsAction.ChangeShowSignatureDetails -> viewModelScope.launch {
                updateSetting(BooleanSetting.ShowSignatureDetails, action.show)
            }

            is AnalyzerSettingsAction.ChangeShowArchitectureInfo -> viewModelScope.launch {
                updateSetting(BooleanSetting.ShowArchitectureInfo, action.show)
            }

            is AnalyzerSettingsAction.ChangeScanBundleArchitectures -> viewModelScope.launch {
                updateSetting(BooleanSetting.ScanBundleArchitectures, action.scan)
            }

            is AnalyzerSettingsAction.ChangeDetectXposedModule -> viewModelScope.launch {
                updateSetting(BooleanSetting.DetectXposedModule, action.detect)
            }

            is AnalyzerSettingsAction.ChangeQuickOpenLSPosed -> viewModelScope.launch {
                updateSetting(BooleanSetting.QuickOpenLSPosed, action.open)
            }
        }
    }
}
