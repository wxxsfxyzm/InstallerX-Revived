plugins {
    alias(libs.plugins.installerx.compose.library)
    alias(libs.plugins.installerx.publication)
}

installerxPublication {
    description.set("COUI theme bridge from InstallerX")
}

android {
    namespace = "com.rosan.installer.ui.coui"
}

dependencies {
    api(projects.uiColor)
    api(libs.coui.core)
}
