package com.lexiflow.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

sealed interface TtsState {
    data object Initializing : TtsState
    data object Ready : TtsState
    /** The engine works but no installed American English voice was found (or only a network voice). */
    data object MissingVoice : TtsState
    /** No text-to-speech engine on this device, or it failed to start. */
    data object Unavailable : TtsState
}

/**
 * Offline American English pronunciation using Android's built-in TextToSpeech.
 * The app has no INTERNET permission. We also refuse to select any voice that needs a network
 * connection, so speech only ever comes from voice data installed on the device.
 */
class Speaker(context: Context) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<TtsState>(TtsState.Initializing)
    val state: StateFlow<TtsState> = _state
    private var tts: TextToSpeech? = null

    init { start() }

    private fun start() {
        _state.value = TtsState.Initializing
        var created: TextToSpeech? = null
        created = try {
            TextToSpeech(appContext) { status ->
                // Posted so that `created` is guaranteed to be assigned before we use it.
                main.post { onInit(created, status) }
            }
        } catch (e: Exception) {
            _state.value = TtsState.Unavailable
            null
        }
        tts = created
    }

    private fun onInit(engine: TextToSpeech?, status: Int) {
        if (engine == null || engine !== tts) return           // stale callback after restart/shutdown
        if (status != TextToSpeech.SUCCESS) { _state.value = TtsState.Unavailable; return }
        val result = try { engine.setLanguage(Locale.US) } catch (e: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = TtsState.MissingVoice; return
        }
        val voices = try { engine.voices?.toList().orEmpty() } catch (e: Exception) { emptyList() }
        val american = voices.filter { it.locale.language == "en" && it.locale.country == "US" }
        val offline = american.filter {
            !it.isNetworkConnectionRequired &&
                !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        when {
            offline.isNotEmpty() -> {
                try { engine.voice = offline.first() } catch (e: Exception) { /* keep default US voice */ }
                _state.value = TtsState.Ready
            }
            voices.isNotEmpty() -> _state.value = TtsState.MissingVoice   // engine lists voices, none usable offline
            else -> _state.value = TtsState.Ready                          // engine does not list voices; trust setLanguage
        }
    }

    fun speak(text: String, slow: Boolean = false) {
        val engine = tts ?: return
        if (_state.value != TtsState.Ready) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        engine.setSpeechRate(if (slow) 0.6f else 0.9f)
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "lexiflow-" + System.nanoTime())
    }

    fun stop() { tts?.stop() }

    /** Used by the "Check again" button after the user installs a voice in system settings. */
    fun restart() { shutdown(); start() }

    fun shutdown() {
        tts?.let { it.stop(); it.shutdown() }
        tts = null
    }
}
