package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed interface SpeechUiState {
    data object Idle : SpeechUiState
    data class Listening(
        val partialText: String = "",
        val rmsLevel: Float = 0f,
    ) : SpeechUiState
    data class Error(val message: String) : SpeechUiState
}

class OnDeviceSpeechController(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<SpeechUiState>(SpeechUiState.Idle)
    val state: StateFlow<SpeechUiState> = _state.asStateFlow()

    private val _continuousMode = MutableStateFlow(false)
    val continuousMode: StateFlow<Boolean> = _continuousMode.asStateFlow()

    private var activeSessionRunning = false
    private var restartRunnable: Runnable? = null

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun setContinuousMode(enabled: Boolean) {
        _continuousMode.value = enabled
        if (!enabled && !activeSessionRunning) {
            cancelPendingRestart()
        }
    }

    fun startListening() {
        if (!isAvailable) {
            _state.value = SpeechUiState.Error(
                "On-device speech service is unavailable on this device. Type your expense below.",
            )
            return
        }
        activeSessionRunning = true
        startListeningInternal()
    }

    private fun startListeningInternal() {
        cancelPendingRestart()
        destroyRecognizerOnly()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = SpeechUiState.Listening()
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val current = _state.value
                    if (current is SpeechUiState.Listening) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _state.value = current.copy(rmsLevel = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val isSilenceEnd = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (activeSessionRunning && _continuousMode.value && isSilenceEnd) {
                        activeSessionRunning = false
                        _state.value = SpeechUiState.Idle
                        return
                    }
                    activeSessionRunning = false
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Couldn't hear an expense. Try speaking again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again."
                        else -> "Voice recognition unavailable. Try typing below."
                    }
                    _state.value = SpeechUiState.Error(message)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onFinalTranscript(best)
                        if (activeSessionRunning && _continuousMode.value) {
                            _state.value = SpeechUiState.Listening(partialText = "Listening for next item…")
                            scheduleRestart()
                        } else {
                            activeSessionRunning = false
                            _state.value = SpeechUiState.Idle
                        }
                    } else if (activeSessionRunning && _continuousMode.value) {
                        activeSessionRunning = false
                        _state.value = SpeechUiState.Idle
                    } else {
                        activeSessionRunning = false
                        _state.value = SpeechUiState.Error("Couldn't catch that. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull().orEmpty()
                    val current = _state.value
                    if (current is SpeechUiState.Listening && partial.isNotBlank()) {
                        _state.value = current.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2_500L)
        }
        _state.value = SpeechUiState.Listening()
        recognizer.startListening(intent)
    }

    private fun scheduleRestart() {
        cancelPendingRestart()
        val task = Runnable {
            if (activeSessionRunning && _continuousMode.value) {
                startListeningInternal()
            }
        }
        restartRunnable = task
        mainHandler.postDelayed(task, 350L)
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun destroyRecognizerOnly() {
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    fun stopListening() {
        activeSessionRunning = false
        cancelPendingRestart()
        speechRecognizer?.stopListening()
        _state.value = SpeechUiState.Idle
    }

    fun clearError() {
        if (_state.value is SpeechUiState.Error) {
            _state.value = SpeechUiState.Idle
        }
    }

    fun stopAndDestroy() {
        activeSessionRunning = false
        cancelPendingRestart()
        destroyRecognizerOnly()
        if (_state.value is SpeechUiState.Listening) {
            _state.value = SpeechUiState.Idle
        }
    }
}
