/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    id("davx5.common-buildconfig")
}

android {
    namespace = "com.davx5.feature.preconfiguredsettings.ui"
    resourcePrefix = "preconfigured_settings_"

    buildFeatures {
        compose = true
    }

    sourceSets {
        getByName("main") {
            res.directories += "$rootDir/l10n/translations/features/preconfigured-settings/shared/"
        }
    }
}

dependencies {
    implementation(project(":features:preconfigured-settings:api"))
    implementation(project(":features:preconfigured-settings:shared"))
    implementation(project(":core"))

    coreLibraryDesugaring(libs.android.desugaring)

    implementation(libs.hilt.android.base)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.hilt.android.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activityCompose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.materialIconsExtended)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.ui.toolingPreview)

    implementation(libs.ktor.client.core)
}
