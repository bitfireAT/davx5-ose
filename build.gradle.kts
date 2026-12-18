/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */


plugins {
    // These lines make sure that the plugins are applied in the same version to all subprojects.
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.androidx.room) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.power.assert) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.mikepenz.aboutLibraries.android) apply false
}