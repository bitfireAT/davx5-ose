/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.featureflags.migratelegacyaccounts.api

import com.davx5.feature.featureflags.api.FeatureFlags
import com.davx5.feature.featureflags.api.FeatureName

/**
 * Name of the feature flag for showing a button in the accounts check screen to migrate a legacy account
 */
val FeatureFlags.MigrateLegacyAccounts: FeatureName
    get() = FeatureName("migrateLegacyAccounts")
