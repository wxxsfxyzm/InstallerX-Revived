// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s InstallerX Revived contributors
package com.rosan.installer.di

import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.feature.settings.SettingsSharedViewModel
import com.rosan.installer.ui.feature.settings.config.all.AllViewModel
import com.rosan.installer.ui.feature.settings.config.apply.ApplyViewModel
import com.rosan.installer.ui.feature.settings.config.edit.EditViewModel
import com.rosan.installer.ui.feature.settings.history.HistoryViewModel
import com.rosan.installer.ui.feature.settings.home.HomePageViewModel
import com.rosan.installer.ui.feature.settings.preferred.PreferredViewModel
import com.rosan.installer.ui.feature.settings.preferred.about.AboutViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.InstallerSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.analyzer.AnalyzerSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.authorizer.AuthorizerCustViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.dialog.DialogSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.NotificationSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.lab.LabSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.network.NetworkSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.theme.ThemeSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.uninstaller.UninstallerSettingsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelModule = module {
    viewModelOf(::SettingsSharedViewModel)
    viewModelOf(::HomePageViewModel)
    viewModelOf(::AllViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::PreferredViewModel)
    viewModelOf(::ThemeSettingsViewModel)
    viewModelOf(::InstallerSettingsViewModel)
    viewModelOf(::AuthorizerCustViewModel)
    viewModelOf(::DialogSettingsViewModel)
    viewModelOf(::NotificationSettingsViewModel)
    viewModelOf(::AnalyzerSettingsViewModel)
    viewModelOf(::UninstallerSettingsViewModel)
    viewModelOf(::LabSettingsViewModel)
    viewModelOf(::NetworkSettingsViewModel)
    viewModelOf(::AboutViewModel)

    viewModel { (session: InstallerSessionRepository) ->
        InstallerViewModel(
            session = session,
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    }

    viewModel { (id: Long) ->
        ApplyViewModel(
            id = id,
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    }

    viewModel { (id: Long?) ->
        EditViewModel(
            id = id,
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    }
}
