package com.northfield.cadencecue

import android.app.Application
import com.northfield.cadencecue.data.ai.CadenceAiCoach
import com.northfield.cadencecue.data.billing.CadenceBillingRepository
import com.northfield.cadencecue.data.cloud.CadenceCloudSyncRepository
import com.northfield.cadencecue.data.local.CadenceDatabase
import com.northfield.cadencecue.data.local.UserPreferencesRepository

class CadenceCueApplication : Application() {
    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(this) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val billing: CadenceBillingRepository by lazy { CadenceBillingRepository(this) }
    val aiCoach: CadenceAiCoach by lazy { CadenceAiCoach(this) }
    val cloudSync: CadenceCloudSyncRepository by lazy { CadenceCloudSyncRepository(this) }
}
