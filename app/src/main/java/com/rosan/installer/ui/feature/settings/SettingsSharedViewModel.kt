// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class SettingsSharedViewModel : ViewModel() {

    val state: StateFlow<SettingsSharedState>
        field = MutableStateFlow(SettingsSharedState())

    fun updateLastMainPageIndex(index: Int) {
        state.update { currentState ->
            currentState.copy(lastMainPageIndex = index)
        }
    }
}
