package com.dailymind.app.feature.assistant.voice

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Runs talk mode: feeds speech and screen events to [TalkMachine] and carries out what it
 * decides. [send] asks the Assistant and returns false when the question can't be sent.
 */
class TalkController(
    makeInput: ((TalkEvent) -> Unit) -> SpeechInput,
    private val makeOutput: (() -> Unit) -> SpeechOutput,
    private val send: (String) -> Boolean,
    private val onMicOff: () -> Unit
) {
    var state: TalkState by mutableStateOf(TalkState.Off)
        private set

    /** A short message for the person, such as a recogniser error; null when there is none. */
    var notice: String? by mutableStateOf(null)
        private set

    private val input = makeInput(::dispatch)
    // Text-to-speech starts on first use, not when the app opens.
    private var output: SpeechOutput? = null

    private fun output(): SpeechOutput =
        output ?: makeOutput { dispatch(TalkEvent.SpeechDone) }.also { output = it }

    fun dispatch(event: TalkEvent) {
        val (next, commands) = TalkMachine.reduce(state, event)
        state = next
        commands.forEach(::run)
    }

    fun clearNotice() {
        notice = null
    }

    fun release() {
        dispatch(TalkEvent.ScreenLeft)
        input.release()
        output?.release()
        output = null
    }

    private fun run(command: TalkCommand) {
        when (command) {
            TalkCommand.StartListening -> {
                notice = null
                output() // warm up text-to-speech while the person speaks
                input.start()
            }
            TalkCommand.StopListening -> input.stop()
            is TalkCommand.Send -> if (!send(command.text)) dispatch(TalkEvent.CannotSend)
            is TalkCommand.Speak -> output().speak(command.messageId, command.text)
            TalkCommand.StopSpeaking -> output?.stop()
            is TalkCommand.ShowNotice -> notice = command.text
            TalkCommand.ShowMicOff -> onMicOff()
        }
    }
}

/**
 * Talk mode for the Assistant screen, or null when the phone has no speech recognition. Stops
 * when the app goes to the background and lets go of the speech services when it leaves.
 */
@Composable
fun rememberTalkController(
    canSend: () -> Boolean,
    onAsk: (String) -> Unit,
    onMicOff: () -> Unit
): TalkController? {
    val context = LocalContext.current
    if (remember(context) { !isSpeechInputAvailable(context) }) return null
    val currentCanSend by rememberUpdatedState(canSend)
    val currentAsk by rememberUpdatedState(onAsk)
    val currentMicOff by rememberUpdatedState(onMicOff)
    val controller = remember(context) {
        TalkController(
            makeInput = { onEvent -> SpeechInput(context, onEvent) },
            makeOutput = { onDone -> SpeechOutput(context, onDone) },
            send = { text -> currentCanSend().also { ok -> if (ok) currentAsk(text) } },
            onMicOff = { currentMicOff() }
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.dispatch(TalkEvent.ScreenLeft)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }
    return controller
}
