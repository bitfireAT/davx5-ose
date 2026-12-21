/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package com.davx5.feature.featureflags.migratelegacyaccounts.alwayson

import com.davx5.feature.featureflags.api.FeatureFlag
import com.davx5.feature.featureflags.api.FeatureFlags
import com.davx5.feature.featureflags.api.FeatureName
import com.davx5.feature.featureflags.migratelegacyaccounts.api.MigrateLegacyAccounts

object MigrateLegacyAccountsFeatureFlag : FeatureFlag {
    override val name: FeatureName
        get() = FeatureFlags.MigrateLegacyAccounts

    override val isEnabled: Boolean = true
}
