/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    id("davx5.common-buildconfig")
}

android {
    namespace = "com.davx5.feature.preconfiguredsettings.ui"
    resourcePrefix = "preconfigured_settings_"

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":features:preconfigured-settings:shared"))
    implementation(project(":core"))

    coreLibraryDesugaring(libs.android.desugaring)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activityCompose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.materialIconsExtended)

    implementation(libs.ktor.client.core)
}
