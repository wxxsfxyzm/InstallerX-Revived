// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.settings.repository

import android.os.Build
import androidx.datastore.preferences.core.Preferences
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.data.settings.local.datastore.AppDataStore
import com.rosan.installer.data.settings.mapper.resolveUiFamily
import com.rosan.installer.data.settings.mapper.toLegacyUseMiuix
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.settings.model.app.NamedPackage
import com.rosan.installer.domain.settings.model.app.SharedUid
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.BiometricAuthMode
import com.rosan.installer.domain.settings.model.config.NetworkSourceMode
import com.rosan.installer.domain.settings.model.preferences.AppPreferences
import com.rosan.installer.domain.settings.model.preferences.GithubUpdateChannel
import com.rosan.installer.domain.settings.model.preferences.HttpProfile
import com.rosan.installer.domain.settings.model.preferences.NetworkAppNameSource
import com.rosan.installer.domain.settings.model.preferences.PredictiveBackAnimation
import com.rosan.installer.domain.settings.model.preferences.PredictiveBackExitDirection
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.domain.settings.model.preferences.SmartAuthorizerPreferences
import com.rosan.installer.domain.settings.model.preferences.theme.CouiOptions
import com.rosan.installer.domain.settings.model.preferences.theme.MiuixOptions
import com.rosan.installer.domain.settings.model.preferences.theme.PaletteStyle
import com.rosan.installer.domain.settings.model.preferences.theme.ThemeColorSpec
import com.rosan.installer.domain.settings.model.preferences.theme.ThemeMode
import com.rosan.installer.domain.settings.model.preferences.theme.UiFamily
import com.rosan.installer.domain.settings.repository.AppSettingsRepository
import com.rosan.installer.domain.settings.repository.BooleanSetting
import com.rosan.installer.domain.settings.repository.IntSetting
import com.rosan.installer.domain.settings.repository.NamedPackageListSetting
import com.rosan.installer.domain.settings.repository.SharedUidListSetting
import com.rosan.installer.domain.settings.repository.StringSetting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

class AppSettingsRepositoryImpl(
    private val appDataStore: AppDataStore,
    capabilityProvider: DeviceCapabilityProvider,
    appScope: CoroutineScope,
) : AppSettingsRepository {

    // Replaced brittle combine(listOf(...)) with a safe mapping from the raw Preferences flow.
    override val preferencesFlow: Flow<AppPreferences> = appDataStore.data.map { prefs ->
        // Pre-compute values for Github update channel validation
        val rawGithubUpdateChannel = GithubUpdateChannel.fromValueOrDefault(
            prefs[AppDataStore.GITHUB_UPDATE_CHANNEL] ?: GithubUpdateChannel.OFFICIAL.name,
        )
        val customGithubProxyUrl = prefs[AppDataStore.CUSTOM_GITHUB_PROXY_URL] ?: ""
        val githubUpdateChannel = if (rawGithubUpdateChannel == GithubUpdateChannel.CUSTOM && customGithubProxyUrl.isBlank()) {
            GithubUpdateChannel.OFFICIAL
        } else {
            rawGithubUpdateChannel
        }

        val uiFamily = resolveUiFamily(prefs[AppDataStore.UI_FAMILY], prefs[AppDataStore.UI_USE_MIUIX])

        // Map all preferences explicitly by key. Order no longer matters.
        AppPreferences(
            authorizer = Authorizer.fromValueOrDefault(
                prefs[AppDataStore.AUTHORIZER]
                    ?: if (capabilityProvider.isSystemApp) Authorizer.None.value else Authorizer.Shizuku.value,
            ),
            alwaysUseRootInSystem = prefs[AppDataStore.ALWAYS_USE_ROOT_IN_SYSTEM] ?: false,
            customizeAuthorizer = prefs[AppDataStore.CUSTOMIZE_AUTHORIZER] ?: "",
            hideIdenticalInstallComparisons = prefs[AppDataStore.DIALOG_HIDE_IDENTICAL_COMPARISONS] ?: true,
            showDialogInstallExtendedMenu = prefs[AppDataStore.DIALOG_SHOW_EXTENDED_MENU] ?: false,
            expandDialogTemporarySettingsByDefault = prefs[AppDataStore.DIALOG_EXPAND_TEMPORARY_SETTINGS_BY_DEFAULT] ?: false,
            showSmartSuggestion = prefs[AppDataStore.DIALOG_SHOW_INTELLIGENT_SUGGESTION] ?: true,
            disableNotificationForDialogInstall = prefs[AppDataStore.DIALOG_DISABLE_NOTIFICATION_ON_DISMISS] ?: false,
            showDialogWhenPressingNotification = prefs[AppDataStore.SHOW_DIALOG_WHEN_PRESSING_NOTIFICATION] ?: true,
            closeSessionCountDown = prefs[AppDataStore.CLOSE_SESSION_COUNTDOWN] ?: 3,
            notificationSuccessAutoClearSeconds = prefs[AppDataStore.NOTIFICATION_SUCCESS_AUTO_CLEAR_SECONDS] ?: 0,
            versionCompareInSingleLine = prefs[AppDataStore.DIALOG_VERSION_COMPARE_SINGLE_LINE] ?: false,
            sdkCompareInMultiLine = prefs[AppDataStore.DIALOG_SDK_COMPARE_MULTI_LINE] ?: false,
            showOPPOSpecial = prefs[AppDataStore.DIALOG_SHOW_OPPO_SPECIAL] ?: false,
            checkAppSignature = prefs[AppDataStore.CHECK_APP_SIGNATURE] ?: true,
            checkSourceStamp = prefs[AppDataStore.CHECK_SOURCE_STAMP] ?: true,
            showSignatureInfoOnMatch = prefs[AppDataStore.SHOW_SIGNATURE_INFO_ON_MATCH] ?: false,
            showSignatureDetails = prefs[AppDataStore.SHOW_SIGNATURE_DETAILS] ?: false,
            installerRequireBiometricAuth = BiometricAuthMode.fromValueOrDefault(
                prefs[AppDataStore.INSTALLER_REQUIRE_BIOMETRIC_AUTH] ?: BiometricAuthMode.Disable.value,
            ),
            uninstallerRequireBiometricAuth = prefs[AppDataStore.UNINSTALLER_REQUIRE_BIOMETRIC_AUTH] ?: false,
            showLiveActivity = prefs[AppDataStore.SHOW_LIVE_ACTIVITY] ?: false,
            useMiIsland = prefs[AppDataStore.SHOW_MI_ISLAND] ?: false,
            useMiIslandBypassRestriction = prefs[AppDataStore.SHOW_MI_ISLAND_BYPASS_RESTRICTION] ?: false,
            useMiIslandOuterGlow = prefs[AppDataStore.SHOW_MI_ISLAND_OUTER_GLOW] ?: true,
            useMiIslandBlockingIntervalMs = prefs[AppDataStore.SHOW_MI_ISLAND_BLOCKING_INTERVAL_MS] ?: 100,
            autoSilentInstall = prefs[AppDataStore.DIALOG_AUTO_SILENT_INSTALL] ?: false,
            longClickBackgroundInstall = prefs[AppDataStore.DIALOG_LONG_CLICK_BACKGROUND_INSTALL] ?: true,
            tryMultipleAuthorizersOnInstall = prefs[AppDataStore.TRY_MULTIPLE_AUTHORIZERS_ON_INSTALL] ?: false,
            smartAuthorizerCandidates = SmartAuthorizerPreferences.decode(
                value = prefs[AppDataStore.SMART_AUTHORIZER_CANDIDATES].orEmpty(),
                isSessionInstallSupported = capabilityProvider.isSessionInstallSupported,
            ),
            uiFamily = uiFamily,
            preferSystemIcon = prefs[AppDataStore.PREFER_SYSTEM_ICON_FOR_INSTALL] ?: false,
            showLauncherIcon = prefs[AppDataStore.SHOW_LAUNCHER_ICON] ?: true,
            userSetLSPosedActive = prefs[AppDataStore.USER_SET_LSPOSED_ACTIVE] ?: false,
            detectXposedModule = prefs[AppDataStore.DETECT_XPOSED_MODULE] ?: true,
            quickOpenLSPosed = prefs[AppDataStore.QUICK_OPEN_LSPOSED] ?: true,

            // Lists require synchronous parsing functions from AppDataStore
            managedInstallerPackages = appDataStore.parseNamedPackageList(
                prefs,
                AppDataStore.MANAGED_INSTALLER_PACKAGES_LIST,
                AppDataStore.DEFAULT_MANAGED_INSTALLER_PACKAGES,
            ),
            managedBlacklistPackages = appDataStore.parseNamedPackageList(
                prefs,
                AppDataStore.MANAGED_BLACKLIST_PACKAGES_LIST,
                emptyList(),
            ),
            managedSharedUserIdBlacklist = appDataStore.parseSharedUidList(
                prefs,
                AppDataStore.MANAGED_SHARED_USER_ID_BLACKLIST,
                emptyList(),
            ),
            managedSharedUserIdExemptedPackages = appDataStore.parseNamedPackageList(
                prefs,
                AppDataStore.MANAGED_SHARED_USER_ID_EXEMPTED_PACKAGES_LIST,
                emptyList(),
            ),
            // Uninstaller
            uninstallFlags = prefs[AppDataStore.UNINSTALL_FLAGS] ?: 0,
            // Network
            networkSourceMode = NetworkSourceMode.fromValue(
                prefs[AppDataStore.NETWORK_SOURCE_MODE] ?: NetworkSourceMode.Cache.value,
            ),
            networkSourceModeWarningAcknowledged =
                prefs[AppDataStore.NETWORK_SOURCE_MODE_WARNING_ACKNOWLEDGED] ?: false,
            networkLoadAppIcon = prefs[AppDataStore.NETWORK_LOAD_APP_ICON] ?: false,
            networkAppNameSource = NetworkAppNameSource.fromValue(prefs[AppDataStore.NETWORK_APP_NAME_SOURCE]),
            // Updater
            allowInternetAccess = prefs[AppDataStore.ALLOW_INTERNET_ACCESS] ?: true,
            githubUpdateChannel = githubUpdateChannel,
            customGithubProxyUrl = customGithubProxyUrl,
            // Lab
            labRootEnableModuleFlash = prefs[AppDataStore.LAB_ENABLE_MODULE_FLASH] ?: false,
            labRootShowModuleArt = prefs[AppDataStore.LAB_MODULE_FLASH_SHOW_ART] ?: true,
            labRootMode = RootMode.fromString(prefs[AppDataStore.LAB_ROOT_IMPLEMENTATION] ?: "Default"),
            labHttpProfile = HttpProfile.fromString(prefs[AppDataStore.LAB_HTTP_PROFILE] ?: "Default"),
            labHttpSaveFile = prefs[AppDataStore.LAB_HTTP_SAVE_FILE] ?: false,
            labSetInstallRequester = prefs[AppDataStore.LAB_SET_INSTALL_REQUESTER] ?: false,
            labTapIconToShare = prefs[AppDataStore.LAB_TAP_ICON_TO_SHARE] ?: false,
            labShowFilePath = prefs[AppDataStore.LAB_SHOW_FILE_PATH] ?: false,
            labShowInstallInitiator = prefs[AppDataStore.LAB_SHOW_INSTALL_INITIATOR] ?: false,
            labInstallWithoutUserAction = prefs[AppDataStore.LAB_INSTALL_WITHOUT_USER_ACTION] ?: false,
            labRespectPlatformInstallPolicy =
                AppConfig.isRespectPlatformInstallPolicyAvailable &&
                    (prefs[AppDataStore.LAB_RESPECT_PLATFORM_INSTALL_POLICY] ?: false),
            labShizukuNonAdbInstall = prefs[AppDataStore.LAB_SHIZUKU_NON_ADB_INSTALL] ?: false,
            labEnableAbiOverride = prefs[AppDataStore.LAB_ENABLE_ABI_OVERRIDE] ?: false,
            labTryDifferentArchitecture = prefs[AppDataStore.LAB_TRY_DIFFERENT_ARCHITECTURE] ?: false,
            enableFileLogging = prefs[AppDataStore.ENABLE_FILE_LOGGING] ?: true,
            // UI State
            themeMode = ThemeMode.fromValueOrDefault(prefs[AppDataStore.THEME_MODE] ?: ThemeMode.SYSTEM.name),
            useAmoled = prefs[AppDataStore.THEME_USE_AMOLED] ?: false,
            paletteStyle = PaletteStyle.fromValueOrDefault(
                prefs[AppDataStore.THEME_PALETTE_STYLE] ?: PaletteStyle.TonalSpot.name,
            ),
            colorSpec = ThemeColorSpec.fromValueOrDefault(prefs[AppDataStore.THEME_COLOR_SPEC] ?: ThemeColorSpec.SPEC_2025.name),
            useDynamicColor = prefs[AppDataStore.THEME_USE_DYNAMIC_COLOR] ?: true,
            miuixOptions = MiuixOptions(
                useMonet = prefs[AppDataStore.UI_USE_MIUIX_MONET] ?: false,
                useOs4 = prefs[AppDataStore.UI_USE_MIUIX_OS4] ?: false,
            ),
            couiOptions = CouiOptions(
                useMonet = prefs[AppDataStore.UI_USE_COUI_MONET] ?: false,
                useContourGlow = prefs[AppDataStore.UI_USE_COUI_CONTOUR_GLOW] ?: true,
                dialogBlurRadius = (prefs[AppDataStore.UI_COUI_BLUR_RADIUS] ?: CouiOptions.DEFAULT_BLUR_RADIUS)
                    .coerceIn(CouiOptions.BLUR_RADIUS_RANGE),
                dialogGlassOpacity = (prefs[AppDataStore.UI_COUI_GLASS_OPACITY] ?: CouiOptions.DEFAULT_GLASS_OPACITY)
                    .coerceIn(CouiOptions.GLASS_OPACITY_RANGE),
            ),
            useAppleFloatingBar = prefs[AppDataStore.UI_USE_APPLE_FLOATING_BAR] ?: false,
            seedColorInt = prefs[AppDataStore.THEME_SEED_COLOR] ?: DEFAULT_SEED_COLOR,
            wallpaperSeedColorInt = prefs[AppDataStore.THEME_WALLPAPER_SEED_COLOR] ?: 0,
            useDynColorFollowPkgIcon = prefs[AppDataStore.UI_DYN_COLOR_FOLLOW_PKG_ICON] ?: false,
            useDynColorFollowPkgIconForLiveActivity = prefs[AppDataStore.LIVE_ACTIVITY_DYN_COLOR_FOLLOW_PKG_ICON] ?: false,
            // OS4 always uses blur; retain the stored preference for OS3, COUI, and Material 3.
            useBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (
                    (uiFamily == UiFamily.MIUIX && prefs[AppDataStore.UI_USE_MIUIX_OS4] == true) ||
                        (prefs[AppDataStore.UI_USE_BLUR] ?: true)
                    ),
            predictiveBackAnimation = PredictiveBackAnimation.fromValueOrDefault(
                prefs[AppDataStore.PREDICTIVE_BACK_ANIMATION] ?: PredictiveBackAnimation.MIUIX.value,
            ),
            predictiveBackExitDirection = PredictiveBackExitDirection.fromValueOrDefault(
                prefs[AppDataStore.PREDICTIVE_BACK_EXIT_DIRECTION] ?: PredictiveBackExitDirection.ALWAYS_RIGHT.value,
            ),
        )
    }.shareIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        replay = 1,
    )

    override suspend fun putString(setting: StringSetting, value: String) = appDataStore.putString(stringKey(setting), value)

    override fun getString(setting: StringSetting, default: String): Flow<String> = appDataStore.getString(stringKey(setting), default)

    override suspend fun putInt(setting: IntSetting, value: Int) = appDataStore.putInt(intKey(setting), value)

    override fun getInt(setting: IntSetting, default: Int): Flow<Int> = appDataStore.getInt(intKey(setting), default)

    override suspend fun putBoolean(setting: BooleanSetting, value: Boolean) = appDataStore.putBoolean(booleanKey(setting), value)

    override fun getBoolean(setting: BooleanSetting, default: Boolean): Flow<Boolean> = appDataStore.getBoolean(booleanKey(setting), default).map { value ->
        if (setting == BooleanSetting.LabRespectPlatformInstallPolicy) {
            value && AppConfig.isRespectPlatformInstallPolicyAvailable
        } else {
            value
        }
    }

    override suspend fun putNamedPackageList(setting: NamedPackageListSetting, packages: List<NamedPackage>) = appDataStore.putNamedPackageList(namedPackageListKey(setting), packages)

    override fun getNamedPackageList(setting: NamedPackageListSetting, default: List<NamedPackage>): Flow<List<NamedPackage>> {
        val finalDefault = if (setting == NamedPackageListSetting.ManagedInstallerPackages && default.isEmpty()) {
            AppDataStore.DEFAULT_MANAGED_INSTALLER_PACKAGES
        } else {
            default
        }
        return appDataStore.getNamedPackageList(namedPackageListKey(setting), finalDefault)
    }

    override suspend fun putSharedUidList(setting: SharedUidListSetting, uids: List<SharedUid>) = appDataStore.putSharedUidList(sharedUidListKey(setting), uids)

    override fun getSharedUidList(setting: SharedUidListSetting, default: List<SharedUid>): Flow<List<SharedUid>> = appDataStore.getSharedUidList(sharedUidListKey(setting), default)

    override suspend fun updateUninstallFlags(transform: (Int) -> Int) = appDataStore.updateUninstallFlags(transform)

    override suspend fun putUiFamily(family: UiFamily) = appDataStore.putUiFamily(family.name, family.toLegacyUseMiuix())

    private fun stringKey(setting: StringSetting): Preferences.Key<String> = when (setting) {
        StringSetting.ThemeMode -> AppDataStore.THEME_MODE
        StringSetting.ThemePaletteStyle -> AppDataStore.THEME_PALETTE_STYLE
        StringSetting.ThemeColorSpec -> AppDataStore.THEME_COLOR_SPEC
        StringSetting.Authorizer -> AppDataStore.AUTHORIZER
        StringSetting.CustomizeAuthorizer -> AppDataStore.CUSTOMIZE_AUTHORIZER
        StringSetting.ApplyOrderType -> AppDataStore.APPLY_ORDER_TYPE
        StringSetting.LabRootImplementation -> AppDataStore.LAB_ROOT_IMPLEMENTATION
        StringSetting.LabHttpProfile -> AppDataStore.LAB_HTTP_PROFILE
        StringSetting.NetworkAppNameSource -> AppDataStore.NETWORK_APP_NAME_SOURCE
        StringSetting.NetworkSourceMode -> AppDataStore.NETWORK_SOURCE_MODE
        StringSetting.PredictiveBackAnimation -> AppDataStore.PREDICTIVE_BACK_ANIMATION
        StringSetting.PredictiveBackExitDirection -> AppDataStore.PREDICTIVE_BACK_EXIT_DIRECTION
        StringSetting.GithubUpdateChannel -> AppDataStore.GITHUB_UPDATE_CHANNEL
        StringSetting.CustomGithubProxyUrl -> AppDataStore.CUSTOM_GITHUB_PROXY_URL
        StringSetting.InstallerBiometricAuthMode -> AppDataStore.INSTALLER_REQUIRE_BIOMETRIC_AUTH
        StringSetting.SmartAuthorizerCandidates -> AppDataStore.SMART_AUTHORIZER_CANDIDATES
    }

    private fun intKey(setting: IntSetting): Preferences.Key<Int> = when (setting) {
        IntSetting.ThemeSeedColor -> AppDataStore.THEME_SEED_COLOR
        IntSetting.ThemeWallpaperSeedColor -> AppDataStore.THEME_WALLPAPER_SEED_COLOR
        IntSetting.UiCouiBlurRadius -> AppDataStore.UI_COUI_BLUR_RADIUS
        IntSetting.UiCouiGlassOpacity -> AppDataStore.UI_COUI_GLASS_OPACITY
        IntSetting.ShowMiIslandBlockingInterval -> AppDataStore.SHOW_MI_ISLAND_BLOCKING_INTERVAL_MS
        IntSetting.NotificationSuccessAutoClearSeconds -> AppDataStore.NOTIFICATION_SUCCESS_AUTO_CLEAR_SECONDS
        IntSetting.CloseSessionCountdown -> AppDataStore.CLOSE_SESSION_COUNTDOWN
        IntSetting.UninstallFlags -> AppDataStore.UNINSTALL_FLAGS
    }

    private fun booleanKey(setting: BooleanSetting): Preferences.Key<Boolean> = when (setting) {
        BooleanSetting.AllowInternetAccess -> AppDataStore.ALLOW_INTERNET_ACCESS

        BooleanSetting.NetworkSourceModeWarningAcknowledged ->
            AppDataStore.NETWORK_SOURCE_MODE_WARNING_ACKNOWLEDGED

        BooleanSetting.NetworkLoadAppIcon -> AppDataStore.NETWORK_LOAD_APP_ICON

        BooleanSetting.UiUseBlur -> AppDataStore.UI_USE_BLUR

        BooleanSetting.ThemeUseAmoled -> AppDataStore.THEME_USE_AMOLED

        BooleanSetting.ThemeUseDynamicColor -> AppDataStore.THEME_USE_DYNAMIC_COLOR

        BooleanSetting.UiUseMiuixOs4 -> AppDataStore.UI_USE_MIUIX_OS4

        BooleanSetting.UiUseMiuixMonet -> AppDataStore.UI_USE_MIUIX_MONET

        BooleanSetting.UiUseCouiMonet -> AppDataStore.UI_USE_COUI_MONET

        BooleanSetting.UiUseCouiContourGlow -> AppDataStore.UI_USE_COUI_CONTOUR_GLOW

        BooleanSetting.UiUseAppleFloatingBar -> AppDataStore.UI_USE_APPLE_FLOATING_BAR

        BooleanSetting.UiDynColorFollowPkgIcon -> AppDataStore.UI_DYN_COLOR_FOLLOW_PKG_ICON

        BooleanSetting.LiveActivityDynColorFollowPkgIcon -> AppDataStore.LIVE_ACTIVITY_DYN_COLOR_FOLLOW_PKG_ICON

        BooleanSetting.ShowLiveActivity -> AppDataStore.SHOW_LIVE_ACTIVITY

        BooleanSetting.ShowMiIsland -> AppDataStore.SHOW_MI_ISLAND

        BooleanSetting.ShowMiIslandBypassRestriction -> AppDataStore.SHOW_MI_ISLAND_BYPASS_RESTRICTION

        BooleanSetting.ShowMiIslandOuterGlow -> AppDataStore.SHOW_MI_ISLAND_OUTER_GLOW

        BooleanSetting.AlwaysUseRootInSystem -> AppDataStore.ALWAYS_USE_ROOT_IN_SYSTEM

        BooleanSetting.UninstallerRequireBiometricAuth -> AppDataStore.UNINSTALLER_REQUIRE_BIOMETRIC_AUTH

        BooleanSetting.ShowLauncherIcon -> AppDataStore.SHOW_LAUNCHER_ICON

        BooleanSetting.OperationHistoryEnabled -> AppDataStore.OPERATION_HISTORY_ENABLED

        BooleanSetting.OperationHistoryIndicatorsEnabled -> AppDataStore.OPERATION_HISTORY_INDICATORS_ENABLED

        BooleanSetting.UserSetLSPosedActive -> AppDataStore.USER_SET_LSPOSED_ACTIVE

        BooleanSetting.PreferSystemIconForInstall -> AppDataStore.PREFER_SYSTEM_ICON_FOR_INSTALL

        BooleanSetting.ShowDialogWhenPressingNotification -> AppDataStore.SHOW_DIALOG_WHEN_PRESSING_NOTIFICATION

        BooleanSetting.UserReadScopeTips -> AppDataStore.USER_READ_SCOPE_TIPS

        BooleanSetting.ApplyOrderInReverse -> AppDataStore.APPLY_ORDER_IN_REVERSE

        BooleanSetting.ApplySelectedFirst -> AppDataStore.APPLY_SELECTED_FIRST

        BooleanSetting.ApplyShowSystemApp -> AppDataStore.APPLY_SHOW_SYSTEM_APP

        BooleanSetting.ApplyShowPackageName -> AppDataStore.APPLY_SHOW_PACKAGE_NAME

        BooleanSetting.ApplyShowUnknownScope -> AppDataStore.APPLY_SHOW_UNKNOWN_SCOPE

        BooleanSetting.DialogHideIdenticalComparisons -> AppDataStore.DIALOG_HIDE_IDENTICAL_COMPARISONS

        BooleanSetting.DialogVersionCompareSingleLine -> AppDataStore.DIALOG_VERSION_COMPARE_SINGLE_LINE

        BooleanSetting.DialogSdkCompareMultiLine -> AppDataStore.DIALOG_SDK_COMPARE_MULTI_LINE

        BooleanSetting.DialogShowExtendedMenu -> AppDataStore.DIALOG_SHOW_EXTENDED_MENU

        BooleanSetting.DialogExpandTemporarySettingsByDefault -> AppDataStore.DIALOG_EXPAND_TEMPORARY_SETTINGS_BY_DEFAULT

        BooleanSetting.DialogShowIntelligentSuggestion -> AppDataStore.DIALOG_SHOW_INTELLIGENT_SUGGESTION

        BooleanSetting.DialogDisableNotificationOnDismiss -> AppDataStore.DIALOG_DISABLE_NOTIFICATION_ON_DISMISS

        BooleanSetting.DialogShowOppoSpecial -> AppDataStore.DIALOG_SHOW_OPPO_SPECIAL

        BooleanSetting.CheckAppSignature -> AppDataStore.CHECK_APP_SIGNATURE

        BooleanSetting.CheckSourceStamp -> AppDataStore.CHECK_SOURCE_STAMP

        BooleanSetting.ShowSignatureInfoOnMatch -> AppDataStore.SHOW_SIGNATURE_INFO_ON_MATCH

        BooleanSetting.ShowSignatureDetails -> AppDataStore.SHOW_SIGNATURE_DETAILS

        BooleanSetting.DialogAutoSilentInstall -> AppDataStore.DIALOG_AUTO_SILENT_INSTALL

        BooleanSetting.DialogLongClickBackgroundInstall -> AppDataStore.DIALOG_LONG_CLICK_BACKGROUND_INSTALL

        BooleanSetting.TryMultipleAuthorizersOnInstall -> AppDataStore.TRY_MULTIPLE_AUTHORIZERS_ON_INSTALL

        BooleanSetting.LabEnableModuleFlash -> AppDataStore.LAB_ENABLE_MODULE_FLASH

        BooleanSetting.LabModuleFlashShowArt -> AppDataStore.LAB_MODULE_FLASH_SHOW_ART

        BooleanSetting.LabHttpSaveFile -> AppDataStore.LAB_HTTP_SAVE_FILE

        BooleanSetting.LabSetInstallRequester -> AppDataStore.LAB_SET_INSTALL_REQUESTER

        BooleanSetting.LabTapIconToShare -> AppDataStore.LAB_TAP_ICON_TO_SHARE

        BooleanSetting.LabShowFilePath -> AppDataStore.LAB_SHOW_FILE_PATH

        BooleanSetting.LabShowInstallInitiator -> AppDataStore.LAB_SHOW_INSTALL_INITIATOR

        BooleanSetting.LabInstallWithoutUserAction -> AppDataStore.LAB_INSTALL_WITHOUT_USER_ACTION

        BooleanSetting.LabRespectPlatformInstallPolicy -> AppDataStore.LAB_RESPECT_PLATFORM_INSTALL_POLICY

        BooleanSetting.LabShizukuNonAdbInstall -> AppDataStore.LAB_SHIZUKU_NON_ADB_INSTALL

        BooleanSetting.LabEnableAbiOverride -> AppDataStore.LAB_ENABLE_ABI_OVERRIDE

        BooleanSetting.LabTryDifferentArchitecture -> AppDataStore.LAB_TRY_DIFFERENT_ARCHITECTURE

        BooleanSetting.DetectXposedModule -> AppDataStore.DETECT_XPOSED_MODULE

        BooleanSetting.QuickOpenLSPosed -> AppDataStore.QUICK_OPEN_LSPOSED

        BooleanSetting.EnableFileLogging -> AppDataStore.ENABLE_FILE_LOGGING
    }

    private fun namedPackageListKey(setting: NamedPackageListSetting): Preferences.Key<String> = when (setting) {
        NamedPackageListSetting.ManagedInstallerPackages -> AppDataStore.MANAGED_INSTALLER_PACKAGES_LIST
        NamedPackageListSetting.ManagedBlacklistPackages -> AppDataStore.MANAGED_BLACKLIST_PACKAGES_LIST
        NamedPackageListSetting.ManagedSharedUserIdExemptedPackages -> AppDataStore.MANAGED_SHARED_USER_ID_EXEMPTED_PACKAGES_LIST
    }

    private fun sharedUidListKey(setting: SharedUidListSetting): Preferences.Key<String> = when (setting) {
        SharedUidListSetting.ManagedSharedUserIdBlacklist -> AppDataStore.MANAGED_SHARED_USER_ID_BLACKLIST
    }

    private companion object {
        private const val DEFAULT_SEED_COLOR = 0xFF4A672D.toInt()
    }
}
