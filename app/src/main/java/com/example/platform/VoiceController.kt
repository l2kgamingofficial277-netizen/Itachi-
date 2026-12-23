package com.example.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class VoiceUiState(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val rmsLevel: Float = 0f,
    val partialText: String = "",
    val lastTranscript: String = "",
    val ttsReady: Boolean = false,
    val recognizerAvailable: Boolean = false,
    val statusMessage: String = ""
)

class VoiceController(private val context: Context) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var currentLanguage: AppLanguage = AppLanguage.BN
    private var speechRate: Float = 1.0f
    private var onFinalTranscript: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(
        VoiceUiState(
            recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    applyTtsLanguage(currentLanguage)
                    tts?.setSpeechRate(speechRate)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(speaking = false, statusMessage = "TTS playback error.")
                        }
                    })
                    _state.value = _state.value.copy(ttsReady = true)
                } else {
                    _state.value = _state.value.copy(ttsReady = false, statusMessage = "TTS engine unavailable on this device.")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TTS init failed", e)
        }
    }

    fun setLanguage(language: AppLanguage) {
        currentLanguage = language
        applyTtsLanguage(language)
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.6f, 1.8f)
        tts?.setSpeechRate(speechRate)
    }

    private fun applyTtsLanguage(language: AppLanguage) {
        val engine = tts ?: return
        val res = engine.setLanguage(language.locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = _state.value.copy(
                statusMessage = "${language.label} TTS voice pack not installed; using device fallback."
            )
        }
    }

    fun startListening(language: AppLanguage, onResult: (String) -> Unit) {
        // Barge-in: interrupt active speech immediately before listening.
        stopSpeaking()
        currentLanguage = language
        onFinalTranscript = onResult

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                listening = false,
                recognizerAvailable = false,
                statusMessage = "Speech recognition service unavailable. Use text input or install Google Speech Services."
            )
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(listening = true, partialText = "", statusMessage = "")
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _state.value = _state.value.copy(rmsLevel = normalized)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
                    }
                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network error during speech recognition. Check offline packs."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Could not understand speech. Try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            else -> "Voice recognition stopped (code $error)."
                        }
                        _state.value = _state.value.copy(listening = false, rmsLevel = 0f, statusMessage = msg)
                    }
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        _state.value = _state.value.copy(
                            listening = false,
                            rmsLevel = 0f,
                            partialText = "",
                            lastTranscript = text
                        )
                        if (text.isNotBlank()) onFinalTranscript?.invoke(text)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (partial.isNotBlank()) {
                            _state.value = _state.value.copy(partialText = partial)
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "startListening failed", e)
            _state.value = _state.value.copy(listening = false, statusMessage = e.localizedMessage ?: "Voice failed.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(listening = false, rmsLevel = 0f)
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        val engine = tts ?: return
        applyTtsLanguage(currentLanguage)
        engine.setSpeechRate(speechRate)
        engine.speak(text.take(3000), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        _state.value = _state.value.copy(speaking = true)
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(speaking = false)
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
    }

    fun release() {
        stopAll()
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "VoiceController"
    }
}
