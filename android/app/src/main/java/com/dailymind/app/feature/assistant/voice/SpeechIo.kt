package com.dailymind.app.feature.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** About how long talk mode waits for the person to start speaking. */
const val SILENCE_MS = 8_000L

private const val LANGUAGE_TAG = "en-IN"

fun isSpeechInputAvailable(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

/**
 * The phone's speech recognition, in Indian English, with live partial text. Reports what it
 * hears as [TalkEvent]s. All calls must be made on the main thread.
 */
class SpeechInput(context: Context, private val onEvent: (TalkEvent) -> Unit) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var heardSomething = false
    private val silenceTimeout = Runnable { if (!heardSomething) finish(TalkEvent.NoSpeech) }

    fun start() {
        stop()
        heardSomething = false
        val r = SpeechRecognizer.createSpeechRecognizer(appContext).also { recognizer = it }
        r.setRecognitionListener(object : RecognitionListener {
            // A destroyed recogniser can still call back; only the current one may end a session.
            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== r) return
                val text = partialResults.bestResult() ?: return
                if (text.isNotBlank()) heardSomething = true
                onEvent(TalkEvent.Partial(text))
            }

            override fun onResults(results: Bundle?) {
                if (recognizer === r) finish(TalkEvent.Final(results.bestResult().orEmpty()))
            }

            override fun onError(error: Int) {
                if (recognizer === r) finish(errorEvent(error))
            }

            override fun onBeginningOfSpeech() {
                if (recognizer === r) heardSomething = true
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_TAG)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        )
        main.postDelayed(silenceTimeout, SILENCE_MS)
    }

    fun stop() {
        main.removeCallbacks(silenceTimeout)
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    fun release() = stop()

    /** Reports the outcome once and lets go of the recogniser. */
    private fun finish(event: TalkEvent) {
        if (recognizer == null) return
        stop()
        onEvent(event)
    }

    private fun errorEvent(error: Int): TalkEvent = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> TalkEvent.NoSpeech
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> TalkEvent.MicDenied
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
            TalkEvent.RecognizerError("Couldn't reach speech recognition. Check your connection and try again.")
        // ERROR_LANGUAGE_NOT_SUPPORTED and ERROR_LANGUAGE_UNAVAILABLE (Android 12+).
        12, 13 -> TalkEvent.RecognizerError(
            "Indian English speech isn't set up on this phone. Add it in your phone's voice input settings."
        )
        else -> TalkEvent.RecognizerError("Couldn't hear that. Try again.")
    }

    private fun Bundle?.bestResult(): String? =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
}

/**
 * The phone's text-to-speech in Indian English (falling back to English). [onDone] runs on the
 * main thread when a reply finishes, fails, or can't be read at all, so talk mode never waits on it.
 */
class SpeechOutput(context: Context, private val onDone: () -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var speakingId: String? = null
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post { ready = status == TextToSpeech.SUCCESS && configure() }
    }

    private fun configure(): Boolean {
        val indian = tts.setLanguage(Locale("en", "IN"))
        if (indian >= TextToSpeech.LANG_AVAILABLE) return attachListener()
        return tts.setLanguage(Locale.ENGLISH) >= TextToSpeech.LANG_AVAILABLE && attachListener()
    }

    private fun attachListener(): Boolean {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = finished(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished(utteranceId)
            override fun onError(utteranceId: String?, errorCode: Int) = finished(utteranceId)
        })
        return true
    }

    private fun finished(utteranceId: String?) {
        main.post {
            if (utteranceId != null && utteranceId == speakingId) {
                speakingId = null
                onDone()
            }
        }
    }

    fun speak(id: String, text: String) {
        if (!ready || text.isBlank()) {
            main.post(onDone)
            return
        }
        speakingId = id
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
            speakingId = null
            main.post(onDone)
        }
    }

    /** Stops reading without reporting it as done. */
    fun stop() {
        speakingId = null
        if (ready) tts.stop()
    }

    fun release() {
        stop()
        tts.shutdown()
    }
}
