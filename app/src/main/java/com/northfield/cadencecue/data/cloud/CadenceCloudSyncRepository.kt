package com.northfield.cadencecue.data.cloud

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.cadencecue.BuildConfig
import com.northfield.cadencecue.data.local.FillerBenchmarkEntity
import com.northfield.cadencecue.data.local.UserPreferences
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudSyncState(
    val isFirebaseConfigured: Boolean = false,
    val uid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncedItems: Int = 0,
    val errorMessage: String? = null,
)

class CadenceCloudSyncRepository(context: Context) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(readInitialState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    private fun isFirebaseReady(): Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private fun tenantAuthOrNull(): FirebaseAuth? {
        if (!isFirebaseReady()) return null
        return runCatching {
            FirebaseAuth.getInstance().apply {
                setTenantId(BuildConfig.FIREBASE_TENANT_ID)
            }
        }.getOrNull()
    }

    private fun firestoreOrNull(): FirebaseFirestore? {
        if (!isFirebaseReady()) return null
        return runCatching {
            FirebaseFirestore.getInstance(
                FirebaseApp.getInstance(),
                BuildConfig.FIRESTORE_DATABASE_ID,
            )
        }.getOrNull()
    }

    private fun readInitialState(): CloudSyncState {
        val ready = isFirebaseReady()
        val user = if (ready) tenantAuthOrNull()?.currentUser else null
        return CloudSyncState(
            isFirebaseConfigured = ready,
            uid = user?.uid,
            email = user?.email,
            displayName = user?.displayName,
        )
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> = withContext(Dispatchers.IO) {
        val auth = tenantAuthOrNull() ?: return@withContext Result.failure(
            IllegalStateException("Firebase not configured in this build."),
        )
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName,
        )
        val webClientId = if (resId != 0) appContext.getString(resId) else ""
        if (webClientId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Google OAuth client ID missing."))
        }

        runCatching {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val idTokenCred = GoogleIdTokenCredential.createFrom(response.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(idTokenCred.idToken, null)
            val user = auth.signInWithCredential(firebaseCred).await().user
            _state.value = CloudSyncState(
                isFirebaseConfigured = true,
                uid = user?.uid,
                email = user?.email,
                displayName = user?.displayName,
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(errorMessage = err.message)
        }
    }

    fun signOut() {
        tenantAuthOrNull()?.signOut()
        _state.value = CloudSyncState(isFirebaseConfigured = isFirebaseReady())
    }

    suspend fun syncAll(
        speeches: List<SpeechSegment>,
        takes: List<TakeSummary>,
        benchmarks: List<FillerBenchmarkEntity>,
        prefs: UserPreferences,
    ): Result<Int> = withContext(Dispatchers.IO) {
        val auth = tenantAuthOrNull()
        val db = firestoreOrNull()
        val uid = auth?.currentUser?.uid
        if (auth == null || db == null || uid.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in required for cloud sync."))
        }
        _state.value = _state.value.copy(isSyncing = true, errorMessage = null)
        runCatching {
            val userRoot = db.collection("users").document(uid)
            val count = uploadSpeechesAndTakes(userRoot, speeches, takes) +
                uploadBenchmarksAndPrefs(userRoot, benchmarks, prefs)
            _state.value = _state.value.copy(
                isSyncing = false,
                lastSyncedItems = count,
                errorMessage = null,
            )
            count
        }.onFailure { err ->
            _state.value = _state.value.copy(isSyncing = false, errorMessage = err.message)
        }
    }

    private suspend fun uploadSpeechesAndTakes(
        userRoot: com.google.firebase.firestore.DocumentReference,
        speeches: List<SpeechSegment>,
        takes: List<TakeSummary>,
    ): Int {
        var count = 0
        speeches.take(100).forEach { speech ->
            val data = mapOf(
                "id" to speech.id,
                "title" to speech.title,
                "scriptBody" to speech.scriptBody,
                "targetMinWpm" to speech.targetMinWpm,
                "targetMaxWpm" to speech.targetMaxWpm,
                "timeBudgetSeconds" to speech.timeBudgetSeconds,
                "cuePreset" to speech.cuePreset.name,
                "updatedAtEpochMs" to speech.updatedAtEpochMs,
                "isFavorite" to speech.isFavorite,
            )
            userRoot.collection("records").document("speeches")
                .collection("items").document(speech.id)
                .set(data, SetOptions.merge()).await()
            count++
        }
        takes.take(80).forEach { take ->
            val data = mapOf(
                "id" to take.id,
                "speechId" to take.speechId,
                "speechTitle" to take.speechTitle,
                "recordedAtEpochMs" to take.recordedAtEpochMs,
                "durationMs" to take.durationMs,
                "averageWpm" to take.averageWpm,
                "peakWpm" to take.peakWpm,
                "fillerCount" to take.fillerCount,
                "pauseRatioPercent" to take.pauseRatioPercent,
                "transcript" to take.transcript.take(4_000),
            )
            userRoot.collection("records").document("rehearsal_takes")
                .collection("items").document(take.id)
                .set(data, SetOptions.merge()).await()
            count++
        }
        return count
    }

    private suspend fun uploadBenchmarksAndPrefs(
        userRoot: com.google.firebase.firestore.DocumentReference,
        benchmarks: List<FillerBenchmarkEntity>,
        prefs: UserPreferences,
    ): Int {
        var count = 0
        benchmarks.take(50).forEach { item ->
            val safeId = item.phrase.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val data = mapOf(
                "phrase" to item.phrase,
                "totalOccurrences" to item.totalOccurrences,
                "lastSeenEpochMs" to item.lastSeenEpochMs,
                "isCustomWatchlist" to item.isCustomWatchlist,
            )
            userRoot.collection("records").document("filler_benchmarks")
                .collection("items").document(safeId)
                .set(data, SetOptions.merge()).await()
            count++
        }
        userRoot.collection("preferences").document("studio_settings")
            .set(
                mapOf(
                    "targetMinWpm" to prefs.targetMinWpm,
                    "targetMaxWpm" to prefs.targetMaxWpm,
                    "teleprompterFontScale" to prefs.teleprompterFontScale,
                    "upcomingTalkTitle" to prefs.upcomingTalkTitle,
                    "upcomingTalkEpochMs" to prefs.upcomingTalkEpochMs,
                ),
                SetOptions.merge(),
            ).await()
        return count
    }
}
