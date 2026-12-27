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
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class RehearsalAudioCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPcmFrame: (ShortArray, Int) -> Unit,
    private val onTranscriptUpdate: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private var audioJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeRecording = false

    @SuppressLint("MissingPermission")
    fun startLiveCapture(): Boolean {
        if (activeRecording) return true
        val recorder = buildInitializedRecorder() ?: return false
        val started = runCatching {
            recorder.startRecording()
            true
        }.getOrElse {
            recorder.release()
            false
        }
        if (started) {
            activeRecording = true
            startSpeechRecognizerLoop()
            launchAudioReadLoop(recorder)
        }
        return started
    }

    @SuppressLint("MissingPermission")
    private fun buildInitializedRecorder(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            MermelsteinCadenceEngine.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return null
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MermelsteinCadenceEngine.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, MermelsteinCadenceEngine.FRAME_SAMPLES * 4),
            )
        }.getOrNull() ?: return null
        return if (recorder.state == AudioRecord.STATE_INITIALIZED) {
            recorder
        } else {
            recorder.release()
            null
        }
    }

    private fun launchAudioReadLoop(recorder: AudioRecord) {
        audioJob = scope.launch(Dispatchers.IO) {
            val frame = ShortArray(MermelsteinCadenceEngine.FRAME_SAMPLES)
            try {
                while (isActive && activeRecording) {
                    val read = recorder.read(frame, 0, frame.size)
                    if (read > 0) {
                        onPcmFrame(frame.copyOf(read), read)
                    } else {
                        delay(10L)
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
        }
    }

    fun stopCapture() {
        activeRecording = false
        audioJob?.cancel()
        audioJob = null
        scope.launch(Dispatchers.Main) {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
    }

    private fun startSpeechRecognizerLoop() {
        scope.launch(Dispatchers.Main) {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) return@launch
            val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }
                .getOrNull() ?: return@launch
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit

                    override fun onError(error: Int) {
                        if (activeRecording) {
                            scope.launch {
                                delay(350L)
                                withContext(Dispatchers.Main) {
                                    if (activeRecording) launchRecognizerIntent(recognizer)
                                }
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) onTranscriptUpdate(text)
                        if (activeRecording) launchRecognizerIntent(recognizer)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) onTranscriptUpdate(text)
                    }
                },
            )
            launchRecognizerIntent(recognizer)
        }
    }

    private fun launchRecognizerIntent(recognizer: SpeechRecognizer) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        }
        runCatching { recognizer.startListening(intent) }
    }
}
