package com.northfield.cadencecue.data.sync

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.cadencecue.BuildConfig
import com.northfield.cadencecue.data.local.CadenceDao
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import com.northfield.cadencecue.data.local.toDomain
import com.northfield.cadencecue.data.local.toEntity
import com.northfield.cadencecue.domain.ExportSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudAccountState(
    val isFirebaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val displayName: String? = null,
    val email: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val syncStatusCode: String? = null,
)

class CloudSyncRepository(
    private val context: Context,
    private val dao: CadenceDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val _accountState = MutableStateFlow(CloudAccountState())
    val accountState: StateFlow<CloudAccountState> = _accountState.asStateFlow()

    init {
        refreshAccountState()
    }

    fun refreshAccountState() {
        val firebaseReady = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!firebaseReady) {
            _accountState.update { it.copy(isFirebaseConfigured = false, isSignedIn = false) }
            return
        }
        val auth = tenantAuth()
        val user = auth?.currentUser
        _accountState.update {
            it.copy(
                isFirebaseConfigured = true,
                isSignedIn = user != null,
                displayName = user?.displayName,
                email = user?.email,
            )
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> = runCatching {
        val auth = tenantAuth() ?: error("Firebase not configured on this build")
        val clientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        val webClientId = if (clientIdRes != 0) context.getString(clientIdRes) else ""
        require(webClientId.isNotBlank()) { "Google OAuth web client ID unavailable" }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(context)
        val response = credentialManager.getCredential(activity, request)
        val customCred = response.credential as? CustomCredential
            ?: error("Unexpected credential type")
        require(customCred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Not a Google ID token credential"
        }

        val idToken = GoogleIdTokenCredential.createFrom(customCred.data).idToken
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(firebaseCred).await()
        refreshAccountState()
    }

    fun signOut() {
        tenantAuth()?.signOut()
        refreshAccountState()
    }

    suspend fun syncNow(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = tenantAuth() ?: error("Firebase unavailable")
            val user = auth.currentUser ?: error("Sign in required for cloud sync")
            val db = namedFirestore() ?: error("Firestore unavailable")

            _accountState.update { it.copy(isSyncing = true, syncStatusCode = null) }
            try {
                val uid = user.uid
                val speeches = dao.getAllSpeeches().map { it.toDomain() }
                val takes = dao.getAllTakes().map { it.toDomain() }
                val benchmarks = dao.getAllFillerBenchmarks()
                val prefs = prefsRepo.getSnapshot()

                val baseUserDoc = db.collection("users").document(uid)
                for (speech in speeches) {
                    baseUserDoc.collection("records")
                        .document("speeches")
                        .collection("items")
                        .document(speech.id)
                        .set(
                            mapOf(
                                "id" to speech.id,
                                "title" to speech.title,
                                "scriptBody" to speech.scriptBody,
                                "targetMinWpm" to speech.targetMinWpm,
                                "targetMaxWpm" to speech.targetMaxWpm,
                                "timeBudgetSeconds" to speech.timeBudgetSeconds,
                                "cuePreset" to speech.cuePreset.name,
                                "upcomingAtEpochMs" to speech.upcomingAtEpochMs,
                                "updatedAtEpochMs" to speech.updatedAtEpochMs,
                                "isFavorite" to speech.isFavorite,
                            ),
                            SetOptions.merge(),
                        ).await()
                }

                for (take in takes.take(50)) {
                    baseUserDoc.collection("records")
                        .document("rehearsal_takes")
                        .collection("items")
                        .document(take.id)
                        .set(
                            mapOf(
                                "id" to take.id,
                                "speechId" to take.speechId,
                                "speechTitle" to take.speechTitle,
                                "recordedAtEpochMs" to take.recordedAtEpochMs,
                                "durationMs" to take.durationMs,
                                "averageWpm" to take.averageWpm,
                                "peakWpm" to take.peakWpm,
                                "fillerCount" to take.fillerCount,
                                "pauseRatioPercent" to take.pauseRatioPercent,
                                "rhetoricalPauseCount" to take.rhetoricalPauseCount,
                                "transcript" to take.transcript.take(4000),
                            ),
                            SetOptions.merge(),
                        ).await()
                    take.aiCritique?.let { critique ->
                        baseUserDoc.collection("ai_history")
                            .document(take.id)
                            .set(
                                mapOf(
                                    "takeId" to take.id,
                                    "speechTitle" to take.speechTitle,
                                    "pacingScore" to critique.pacingScore,
                                    "overallVerdict" to critique.overallVerdict,
                                    "generatedByCloudAi" to critique.generatedByCloudAi,
                                    "updatedAtEpochMs" to System.currentTimeMillis(),
                                ),
                                SetOptions.merge(),
                            ).await()
                    }
                }

                for (bench in benchmarks) {
                    baseUserDoc.collection("records")
                        .document("filler_benchmarks")
                        .collection("items")
                        .document(bench.phrase)
                        .set(
                            mapOf(
                                "phrase" to bench.phrase,
                                "totalOccurrences" to bench.totalOccurrences,
                                "lastSeenEpochMs" to bench.lastSeenEpochMs,
                                "isCustomWatchlist" to bench.isCustomWatchlist,
                            ),
                            SetOptions.merge(),
                        ).await()
                }

                baseUserDoc.collection("preferences")
                    .document("studio_settings")
                    .set(
                        mapOf(
                            "targetMinWpm" to prefs.targetMinWpm,
                            "targetMaxWpm" to prefs.targetMaxWpm,
                            "customFillerWatchlist" to prefs.customFillerWatchlist,
                            "updatedAtEpochMs" to System.currentTimeMillis(),
                        ),
                        SetOptions.merge(),
                    ).await()

                val snapshotJson = ExportSanitizer.encodeScriptsJson(speeches, System.currentTimeMillis())
                baseUserDoc.collection("backups")
                    .document("latest_scripts")
                    .set(
                        mapOf(
                            "payloadJson" to snapshotJson,
                            "count" to speeches.size,
                            "updatedAtEpochMs" to System.currentTimeMillis(),
                        ),
                    ).await()

                // Pull remote speeches not present locally
                val remoteDocs = baseUserDoc.collection("records")
                    .document("speeches")
                    .collection("items")
                    .get()
                    .await()
                val localIds = speeches.map { it.id }.toSet()
                val mergedCount = remoteDocs.documents.count { doc ->
                    val id = doc.getString("id") ?: doc.id
                    if (id !in localIds) {
                        val title = doc.getString("title") ?: return@count false
                        val body = doc.getString("scriptBody") ?: ""
                        val minWpm = (doc.getLong("targetMinWpm") ?: 125L).toInt()
                        val maxWpm = (doc.getLong("targetMaxWpm") ?: 155L).toInt()
                        val budget = (doc.getLong("timeBudgetSeconds") ?: 120L).toInt()
                        val preset = doc.getString("cuePreset") ?: "KEYNOTE"
                        val upcoming = doc.getLong("upcomingAtEpochMs")
                        val updated = doc.getLong("updatedAtEpochMs") ?: System.currentTimeMillis()
                        val fav = doc.getBoolean("isFavorite") ?: false
                        dao.upsertSpeech(
                            com.northfield.cadencecue.domain.SpeechSegment(
                                id = id,
                                title = title,
                                scriptBody = body,
                                targetMinWpm = minWpm,
                                targetMaxWpm = maxWpm,
                                timeBudgetSeconds = budget,
                                cuePreset = runCatching {
                                    com.northfield.cadencecue.domain.CuePreset.valueOf(preset)
                                }.getOrDefault(com.northfield.cadencecue.domain.CuePreset.KEYNOTE),
                                upcomingAtEpochMs = upcoming,
                                updatedAtEpochMs = updated,
                                isFavorite = fav,
                            ).toEntity(),
                        )
                        true
                    } else {
                        false
                    }
                }

                val now = System.currentTimeMillis()
                prefsRepo.markLastSynced(now)
                _accountState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncEpochMs = now,
                        syncStatusCode = "sync_ok",
                    )
                }
                speeches.size + mergedCount
            } catch (err: Exception) {
                _accountState.update {
                    it.copy(isSyncing = false, syncStatusCode = "sync_failed")
                }
                throw err
            }
        }
    }

    private fun tenantAuth(): FirebaseAuth? = runCatching {
        FirebaseAuth.getInstance().apply {
            tenantId = BuildConfig.FIREBASE_TENANT_ID
        }
    }.getOrNull()

    private fun namedFirestore(): FirebaseFirestore? = runCatching {
        FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            BuildConfig.FIRESTORE_DATABASE_ID,
        )
    }.getOrNull()
}
