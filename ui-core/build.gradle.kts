plugins {
    alias(libs.plugins.installerx.compose.library)
    alias(libs.plugins.installerx.publication)
}

installerxPublication {
    description.set("Shared colors, icons, effects, and primitives for InstallerX UI families")
}

android {
    namespace = "com.rosan.installer.ui.core"
}

dependencies {
    api(platform(libs.androidx.compose.bom))
    api(libs.compose.foundation)
    api(libs.compose.materialIcons)
    api(libs.compose.ui)
    // ColorScheme is the color contract shared by every UI family.
    api(libs.compose.material3)
    api(libs.miuix.blur)

    implementation(libs.androidx.annotation)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.materialKolor)
    implementation(libs.miuix.material)

    testImplementation(libs.kotlin.test.junit)
}
