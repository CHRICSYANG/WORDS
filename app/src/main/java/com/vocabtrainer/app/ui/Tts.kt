package com.vocabtrainer.app.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

enum class TtsState { INITIALIZING, READY, FAILED }

class TtsSpeaker(context: Context) {

    private var engine: TextToSpeech? = null

    var state by mutableStateOf(TtsState.INITIALIZING)
        private set

    init {
        runCatching {
            engine = TextToSpeech(context.applicationContext) { status ->
                runCatching {
                    val current = engine
                    if (status == TextToSpeech.SUCCESS && current != null) {
                        val result = current.setLanguage(Locale.US)
                        state = if (result == TextToSpeech.LANG_MISSING_DATA ||
                            result == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            TtsState.FAILED
                        } else {
                            TtsState.READY
                        }
                    } else {
                        state = TtsState.FAILED
                    }
                }.onFailure { state = TtsState.FAILED }
            }
        }.onFailure { state = TtsState.FAILED }
    }

    fun speak(text: String) {
        if (state != TtsState.READY) return
        runCatching {
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word-${text.hashCode()}")
        }.onFailure { state = TtsState.FAILED }
    }

    fun shutdown() {
        runCatching {
            engine?.stop()
            engine?.shutdown()
        }
        engine = null
    }
}

@Composable
fun rememberTtsSpeaker(): TtsSpeaker {
    val context = LocalContext.current
    val speaker = remember { TtsSpeaker(context) }
    DisposableEffect(Unit) {
        onDispose { speaker.shutdown() }
    }
    return speaker
}
