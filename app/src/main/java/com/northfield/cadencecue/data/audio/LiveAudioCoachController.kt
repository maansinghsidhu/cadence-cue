package com.northfield.cadencecue.data.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.northfield.cadencecue.domain.LiveCadenceSnapshot
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

enum class RehearsalSource {
    IDLE,
    LIVE_MICROPHONE,
    SCRIPT_SIMULATION,
}

class LiveAudioCoachController(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _snapshot = MutableStateFlow(LiveCadenceSnapshot())
    val snapshot: StateFlow<LiveCadenceSnapshot> = _snapshot.asStateFlow()

    private val _source = MutableStateFlow(RehearsalSource.IDLE)
    val source: StateFlow<RehearsalSource> = _source.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private var engine: MermelsteinCadenceEngine? = null
    private var activeSpeech: SpeechSegment? = null
    private var audioJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val committedChunks = mutableListOf<String>()

    @SuppressLint("MissingPermission")
    fun startLiveMicrophone(
        speech: SpeechSegment,
        customWatchlist: List<String>,
        onPermissionOrHardwareFallback: () -> Unit,
    ) {
        stopInternal()
        val cadenceEngine = MermelsteinCadenceEngine(
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            customWatchlist = customWatchlist,
        )
        engine = cadenceEngine
        activeSpeech = speech
        _isPaused.value = false
        committedChunks.clear()

        val minBuf = AudioRecord.getMinBufferSize(
            MermelsteinCadenceEngine.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            onPermissionOrHardwareFallback()
            return
        }

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MermelsteinCadenceEngine.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, MermelsteinCadenceEngine.FRAME_SAMPLES * 8),
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            onPermissionOrHardwareFallback()
            return
        }

        _source.value = RehearsalSource.LIVE_MICROPHONE
        startOnDeviceRecognizer()

        audioJob = scope.launch(Dispatchers.Default) {
            val frame = ShortArray(MermelsteinCadenceEngine.FRAME_SAMPLES)
            try {
                recorder.startRecording()
                while (isActive) {
                    if (_isPaused.value) {
                        delay(50L)
                        continue
                    }
                    val read = recorder.read(frame, 0, frame.size)
                    if (read > 0) {
                        val snap = cadenceEngine.processPcmFrame(frame, read)
                        if (snap.elapsedMs % 200L == 0L) {
                            _snapshot.value = snap
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
        }
    }

    fun startScriptSimulation(
        speech: SpeechSegment,
        customWatchlist: List<String>,
        onCompleted: (TakeSummary) -> Unit,
    ) {
        stopInternal()
        val cadenceEngine = MermelsteinCadenceEngine(
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            customWatchlist = customWatchlist,
        )
        engine = cadenceEngine
        activeSpeech = speech
        _isPaused.value = false
        _source.value = RehearsalSource.SCRIPT_SIMULATION

        val stream = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = speech.scriptBody,
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            durationSeconds = 25,
        )

        audioJob = scope.launch(Dispatchers.Default) {
            for ((index, step) in stream.withIndex()) {
                if (!isActive) return@launch
                while (_isPaused.value && isActive) {
                    delay(50L)
                }
                var snap = cadenceEngine.processEnvelopeFrame(
                    energyDb = step.energyDb,
                    zcr = step.zcr,
                )
                step.transcriptSoFar?.let { partial ->
                    snap = cadenceEngine.ingestTranscriptUpdate(partial)
                }
                if (index == 0 || index % 10 == 0 || index == stream.lastIndex) {
                    _snapshot.value = snap
                }
                delay(MermelsteinCadenceEngine.FRAME_MS)
            }
            val finished = cadenceEngine.buildTakeSummary(
                takeId = "take_${UUID.randomUUID().toString().take(8)}",
                speech = speech,
                recordedAtEpochMs = System.currentTimeMillis(),
                fallbackScriptTranscript = speech.scriptBody,
            )
            _source.value = RehearsalSource.IDLE
            withContext(Dispatchers.Main) {
                onCompleted(finished)
            }
        }
    }

    fun togglePause() {
        if (_source.value != RehearsalSource.IDLE) {
            _isPaused.value = !_isPaused.value
        }
    }

    fun finishTake(): TakeSummary? {
        val currentEngine = engine ?: return null
        val speech = activeSpeech ?: return null
        stopInternal()
        return currentEngine.buildTakeSummary(
            takeId = "take_${UUID.randomUUID().toString().take(8)}",
            speech = speech,
            recordedAtEpochMs = System.currentTimeMillis(),
            fallbackScriptTranscript = speech.scriptBody,
        )
    }

    fun cancelTake() {
        stopInternal()
        _snapshot.value = LiveCadenceSnapshot()
    }

    private fun stopInternal() {
        audioJob?.cancel()
        audioJob = null
        _source.value = RehearsalSource.IDLE
        _isPaused.value = false
        scope.launch(Dispatchers.Main.immediate) {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
    }

    private fun startOnDeviceRecognizer() {
        scope.launch(Dispatchers.Main.immediate) {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) return@launch
            val recognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrNull() ?: return@launch
            speechRecognizer = recognizer

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            }

            recognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit

                    override fun onError(error: Int) {
                        if (_source.value == RehearsalSource.LIVE_MICROPHONE) {
                            runCatching { recognizer.startListening(intent) }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val segment = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (segment.isNotBlank()) {
                            committedChunks.add(segment)
                            val joined = committedChunks.joinToString(" ")
                            engine?.ingestTranscriptUpdate(joined)?.let { _snapshot.value = it }
                        }
                        if (_source.value == RehearsalSource.LIVE_MICROPHONE) {
                            runCatching { recognizer.startListening(intent) }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            val combined = (committedChunks + partial).joinToString(" ")
                            engine?.ingestTranscriptUpdate(combined)?.let { _snapshot.value = it }
                        }
                    }
                },
            )
            runCatching { recognizer.startListening(intent) }
        }
    }
}
