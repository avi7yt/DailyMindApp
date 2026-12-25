package com.dailymind.app.feature.assistant.voice

/** Where talk mode is. Changes never happen by voice: action cards still need a tap. */
sealed interface TalkState {
    data object Off : TalkState
    data class Listening(val partial: String = "") : TalkState
    /** A spoken question was sent; waiting for the reply. */
    data object Waiting : TalkState
    /** Reading a reply aloud; [listenAfter] when the reply needs nothing tapped. */
    data class Speaking(val messageId: String, val listenAfter: Boolean) : TalkState
}

sealed interface TalkEvent {
    data object MicTapped : TalkEvent
    data class Partial(val text: String) : TalkEvent
    data class Final(val text: String) : TalkEvent
    data object NoSpeech : TalkEvent
    data class RecognizerError(val message: String) : TalkEvent
    /** The microphone permission was taken away while listening. */
    data object MicDenied : TalkEvent
    data class ReplyArrived(val messageId: String, val text: String, val hasActions: Boolean, val isError: Boolean) : TalkEvent
    data object SpeechDone : TalkEvent
    data class MuteTapped(val messageId: String) : TalkEvent
    data object StopTapped : TalkEvent
    data object ScreenLeft : TalkEvent
    /** The question couldn't be sent (AI paused, still answering, signed out). */
    data object CannotSend : TalkEvent
}

sealed interface TalkCommand {
    data object StartListening : TalkCommand
    data object StopListening : TalkCommand
    data class Send(val text: String) : TalkCommand
    data class Speak(val messageId: String, val text: String) : TalkCommand
    data object StopSpeaking : TalkCommand
    data class ShowNotice(val text: String) : TalkCommand
    /** Explain that the microphone is off and how to allow it. */
    data object ShowMicOff : TalkCommand
}

/** What a tap on the mic button does in [state], for its label. */
fun talkMicLabel(state: TalkState): String = when (state) {
    TalkState.Off -> "Talk"
    is TalkState.Speaking -> "Interrupt and speak"
    else -> "Stop talking"
}

object TalkMachine {

    fun reduce(state: TalkState, event: TalkEvent): Pair<TalkState, List<TalkCommand>> {
        if (event == TalkEvent.StopTapped || event == TalkEvent.ScreenLeft) {
            return if (state == TalkState.Off) state to emptyList()
            else TalkState.Off to listOf(TalkCommand.StopListening, TalkCommand.StopSpeaking)
        }
        return when (state) {
            TalkState.Off -> when (event) {
                TalkEvent.MicTapped -> TalkState.Listening() to listOf(TalkCommand.StartListening)
                else -> state to emptyList()
            }
            is TalkState.Listening -> when (event) {
                is TalkEvent.Partial -> TalkState.Listening(event.text) to emptyList()
                is TalkEvent.Final ->
                    if (event.text.isBlank()) TalkState.Off to listOf(TalkCommand.StopListening)
                    else TalkState.Waiting to listOf(TalkCommand.StopListening, TalkCommand.Send(event.text.trim()))
                TalkEvent.NoSpeech, TalkEvent.MicTapped -> TalkState.Off to listOf(TalkCommand.StopListening)
                is TalkEvent.RecognizerError ->
                    TalkState.Off to listOf(TalkCommand.StopListening, TalkCommand.ShowNotice(event.message))
                TalkEvent.MicDenied -> TalkState.Off to listOf(TalkCommand.StopListening, TalkCommand.ShowMicOff)
                else -> state to emptyList()
            }
            TalkState.Waiting -> when (event) {
                is TalkEvent.ReplyArrived ->
                    TalkState.Speaking(event.messageId, listenAfter = !event.hasActions && !event.isError) to
                        listOf(TalkCommand.Speak(event.messageId, event.text))
                TalkEvent.CannotSend -> TalkState.Off to emptyList()
                else -> state to emptyList()
            }
            is TalkState.Speaking -> when (event) {
                TalkEvent.SpeechDone ->
                    if (state.listenAfter) TalkState.Listening() to listOf(TalkCommand.StartListening)
                    else TalkState.Off to emptyList()
                is TalkEvent.MuteTapped ->
                    if (event.messageId == state.messageId) TalkState.Off to listOf(TalkCommand.StopSpeaking)
                    else state to emptyList()
                TalkEvent.MicTapped -> TalkState.Listening() to listOf(TalkCommand.StopSpeaking, TalkCommand.StartListening)
                else -> state to emptyList()
            }
        }
    }
}
