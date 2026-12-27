package com.northfield.cadencecue.ui

import android.net.Uri
import com.northfield.cadencecue.CadenceCueApplication
import com.northfield.cadencecue.data.export.PdfScorecardExporter
import com.northfield.cadencecue.data.local.toEntity
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.TakeSummary
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CadenceExportController(
    private val app: CadenceCueApplication,
    private val scope: CoroutineScope,
    private val auxState: MutableStateFlow<StudioAuxState>,
    private val stateProvider: () -> CadenceUiState,
) {
    private val dao = app.database.takeDao()
    private val speechDao = app.database.speechDao()
    private val aiCoach = app.aiCoach

    fun runAiCritique(take: TakeSummary, onDone: (Result<Unit>) -> Unit = {}) {
        scope.launch {
            auxState.update { it.copy(isGeneratingAi = true) }
            val result = runCatching {
                val scriptBody = stateProvider().speeches
                    .firstOrNull { it.id == take.speechId }
                    ?.scriptBody
                    ?: take.transcript
                val critique = aiCoach.critiqueTake(take, scriptBody)
                val updated = take.copy(aiCritique = critique)
                withContext(Dispatchers.IO) {
                    dao.upsertTake(updated.toEntity())
                }
            }
            auxState.update { it.copy(isGeneratingAi = false) }
            onDone(result)
        }
    }

    suspend fun generatePdfScorecard(take: TakeSummary): File =
        PdfScorecardExporter.exportTakeScorecardPdf(app, take)

    fun exportScriptsJson(): String =
        ExportSanitizer.encodeScriptsJson(stateProvider().speeches, System.currentTimeMillis())

    fun importScriptsFromUri(uri: Uri, onResult: (Result<Int>) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val res = runCatching {
                val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("File unavailable")
                val imported = ExportSanitizer.decodeScriptsJson(bytes).getOrThrow()
                speechDao.upsertSpeeches(imported.map { it.toEntity() })
                imported.size
            }
            withContext(Dispatchers.Main) { onResult(res) }
        }
    }
}
