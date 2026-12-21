/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

pluginManagement {
    includeBuild("build-logic")         // provide convention plugin for submodules

    repositories {              // used for resolving plugins
        google()                // Android plugins
        gradlePluginPortal()    // most plugins, including AboutLibraries
    }
}

dependencyResolutionManagement {
    // Repositories declared in settings.gradle(.kts) override those declared in a project.
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS

    repositories {              // used for resolving dependencies
        mavenCentral()          // most Java stuff
        google()                // Android libs

        maven("https://jitpack.io")     // AppIntro, dav4jvm, synctools
    }
}

// use remote build cache, if configured
val buildCacheUrl = System.getenv("GRADLE_BUILDCACHE_URL")
if (!buildCacheUrl.isNullOrEmpty()) {
    buildCache {
        remote<HttpBuildCache> {
            url = uri(buildCacheUrl)
            credentials {
                username = System.getenv("GRADLE_BUILDCACHE_USERNAME")
                password = System.getenv("GRADLE_BUILDCACHE_PASSWORD")
            }
            isPush = true        // read/write
            isUseExpectContinue = true   // let server reject too large entries before upload
        }
    }
}

include(":app-ose")
include(":core")
include(":synctools")

include(":features:experimental-settings:api")
include(":features:experimental-settings:shared")
include(":features:experimental-settings:ui")

include(":features:feature-flags:api")

include(":features:feature-flags:template:always-on")
include(":features:feature-flags:template:api")
include(":features:feature-flags:template:complex")
include(":features:feature-flags:template:experimental")

include(":features:feature-flags:migrate-legacy-accounts:api")
include(":features:feature-flags:migrate-legacy-accounts:always-on")

include(":features:feature-flags:new-account-system:api")
include(":features:feature-flags:new-account-system:experimental")

include(":features:preconfigured-settings:api")
include(":features:preconfigured-settings:shared")
include(":features:preconfigured-settings:ui")
include(":features:preconfigured-settings:external-scanner")

// Uncomment for debugging / working in the subprojects.
// Make sure that you have checked out the desired branch in the respective subproject!
/*includeBuild("../cert4android") {
    dependencySubstitution {
        substitute(module("com.github.bitfireat:cert4android")).using(project(":lib"))
    }
}*/
/*includeBuild("../dav4jvm") {
    dependencySubstitution {
        substitute(module("com.github.bitfireAT:dav4jvm")).using(project(":"))
    }
}*/
