package com.northfield.cadencecue

import android.app.Application
import com.northfield.cadencecue.data.CadenceRepository
import com.northfield.cadencecue.data.ai.FirebaseAiCoachService
import com.northfield.cadencecue.data.billing.EntitlementRepository
import com.northfield.cadencecue.data.local.CadenceDatabase
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import com.northfield.cadencecue.data.sync.CloudSyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CadenceCueApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val cadenceRepository: CadenceRepository by lazy {
        CadenceRepository(this, database.cadenceDao(), preferencesRepository)
    }
    val entitlementRepository: EntitlementRepository by lazy {
        EntitlementRepository(this, preferencesRepository, applicationScope)
    }
    val aiCoachService: FirebaseAiCoachService by lazy { FirebaseAiCoachService(this) }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        CloudSyncRepository(this, database.cadenceDao(), preferencesRepository)
    }
}
