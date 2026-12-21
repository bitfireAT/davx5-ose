/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    id("davx5.common-buildconfig")
}

android {
    namespace = "com.davx5.feature.featureflags.migratelegacyaccounts.alwayson"
}

dependencies {
    api(project(":features:feature-flags:migrate-legacy-accounts:api"))

    implementation(libs.hilt.android.base)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.hilt.android.compiler)
}
