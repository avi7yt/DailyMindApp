package com.dailymind.app.feature.assistant.voice

import com.dailymind.app.feature.assistant.voice.TalkCommand.Send
import com.dailymind.app.feature.assistant.voice.TalkCommand.ShowNotice
import com.dailymind.app.feature.assistant.voice.TalkCommand.Speak
import com.dailymind.app.feature.assistant.voice.TalkCommand.StartListening
import com.dailymind.app.feature.assistant.voice.TalkCommand.StopListening
import com.dailymind.app.feature.assistant.voice.TalkCommand.StopSpeaking
import com.dailymind.app.feature.assistant.voice.TalkState.Listening
import com.dailymind.app.feature.assistant.voice.TalkState.Off
import com.dailymind.app.feature.assistant.voice.TalkState.Speaking
import com.dailymind.app.feature.assistant.voice.TalkState.Waiting
import org.junit.Assert.assertEquals
import org.junit.Test

class TalkMachineTest {
    private fun reduce(state: TalkState, event: TalkEvent) = TalkMachine.reduce(state, event)

    @Test
    fun `mic starts listening from off`() =
        assertEquals(Listening("") to listOf(StartListening), reduce(Off, TalkEvent.MicTapped))

    @Test
    fun `partial text updates the bar`() =
        assertEquals(Listening("move the") to emptyList<TalkCommand>(), reduce(Listening(""), TalkEvent.Partial("move the")))

    @Test
    fun `final text is sent`() {
        assertEquals(
            Waiting to listOf(StopListening, Send("what's due tomorrow")),
            reduce(Listening("x"), TalkEvent.Final("what's due tomorrow"))
        )
        assertEquals(Off to listOf(StopListening), reduce(Listening("x"), TalkEvent.Final("  ")))
    }

    @Test
    fun `silence ends listening`() =
        assertEquals(Off to listOf(StopListening), reduce(Listening(""), TalkEvent.NoSpeech))

    @Test
    fun `recognizer error ends listening with a notice`() = assertEquals(
        Off to listOf(StopListening, ShowNotice("Couldn't hear that. Try again.")),
        reduce(Listening(""), TalkEvent.RecognizerError("Couldn't hear that. Try again."))
    )

    @Test
    fun `a reply without actions is read and then it listens again`() {
        assertEquals(
            Speaking("m1", true) to listOf(Speak("m1", "Two things")),
            reduce(Waiting, TalkEvent.ReplyArrived("m1", "Two things", hasActions = false, isError = false))
        )
        assertEquals(Listening("") to listOf(StartListening), reduce(Speaking("m1", true), TalkEvent.SpeechDone))
    }

    @Test
    fun `a reply with actions is read and then it stops`() {
        assertEquals(
            Speaking("m1", false) to listOf(Speak("m1", "I can move it")),
            reduce(Waiting, TalkEvent.ReplyArrived("m1", "I can move it", hasActions = true, isError = false))
        )
        assertEquals(Off to emptyList<TalkCommand>(), reduce(Speaking("m1", false), TalkEvent.SpeechDone))
    }

    @Test
    fun `an error reply is read and then it stops`() = assertEquals(
        Speaking("m1", false) to listOf(Speak("m1", "Try again")),
        reduce(Waiting, TalkEvent.ReplyArrived("m1", "Try again", hasActions = false, isError = true))
    )

    @Test
    fun `mute stops reading that reply`() {
        assertEquals(Off to listOf(StopSpeaking), reduce(Speaking("m1", true), TalkEvent.MuteTapped("m1")))
        assertEquals(Speaking("m1", true) to emptyList<TalkCommand>(), reduce(Speaking("m1", true), TalkEvent.MuteTapped("m2")))
    }

    @Test
    fun `mic while speaking interrupts and listens`() =
        assertEquals(Listening("") to listOf(StopSpeaking, StartListening), reduce(Speaking("m1", false), TalkEvent.MicTapped))

    @Test
    fun `mic while listening stops`() =
        assertEquals(Off to listOf(StopListening), reduce(Listening("a"), TalkEvent.MicTapped))

    @Test
    fun `stop and leaving the screen end everything`() {
        listOf(Listening("a"), Waiting, Speaking("m1", true)).forEach { state ->
            listOf(TalkEvent.StopTapped, TalkEvent.ScreenLeft).forEach { event ->
                assertEquals(Off to listOf(StopListening, StopSpeaking), reduce(state, event))
            }
        }
    }

    @Test
    fun `cannot send returns to off`() =
        assertEquals(Off to emptyList<TalkCommand>(), reduce(Waiting, TalkEvent.CannotSend))

    @Test
    fun `replies are not read when talk mode is off`() {
        val none = Off to emptyList<TalkCommand>()
        assertEquals(none, reduce(Off, TalkEvent.ReplyArrived("m1", "hi", hasActions = false, isError = false)))
        assertEquals(none, reduce(Off, TalkEvent.SpeechDone))
        assertEquals(none, reduce(Off, TalkEvent.Partial("x")))
    }

    @Test
    fun `mic is ignored while waiting`() =
        assertEquals(Waiting to emptyList<TalkCommand>(), reduce(Waiting, TalkEvent.MicTapped))

    @Test
    fun `losing the microphone permission stops and says so`() =
        assertEquals(Off to listOf(StopListening, TalkCommand.ShowMicOff), reduce(Listening("a"), TalkEvent.MicDenied))

    @Test
    fun `mic label matches what a tap does`() {
        assertEquals("Talk", talkMicLabel(Off))
        assertEquals("Stop talking", talkMicLabel(Listening()))
        assertEquals("Stop talking", talkMicLabel(Waiting))
        assertEquals("Interrupt and speak", talkMicLabel(Speaking("m1", true)))
    }
}
