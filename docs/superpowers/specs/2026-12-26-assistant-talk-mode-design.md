# Assistant: talk mode (voice)

Approved by the owner on 2026-12-26.

## Intent

Let people talk to the Assistant instead of typing, and hear the answer, while changes stay behind a tap. It should feel like talking to an assistant without ever changing tasks or events on a misheard word.

## Approaches considered

- **A. Mic button for dictation:** speech becomes editable text; replies stay text. Reliable, not hands-free.
- **B. Talk mode:** speak, it sends on its own, reads the reply aloud, listens again; changes still need Apply. **Picked.**
- **C. Fully hands-free:** say "yes" to apply, optional wake phrase. Needs background listening (battery, a distrusted permission) and a misheard "yes" can change data. Rejected.

## Design

- **Mic button** beside Send in the composer. First tap asks for the microphone permission (RECORD_AUDIO). If refused, a short message explains how to allow it in system settings; typing keeps working.
- **Listening:** a bar above the composer shows "Listening…" with the live partial transcript and a Stop button. When the person pauses, the final text is sent as a normal question, the same as typed text.
- **Reply:** shown as text as today and read aloud. A speaker button on a spoken reply mutes it; Stop or the mic interrupts speech.
- **Keep listening:** after the reply has been read, it listens again. It stops when the reply carries action cards (the person taps Apply / Dismiss themselves), after about 8 seconds of silence, on Stop, or when the app leaves the screen.
- **Language:** recognition and speech use Indian English (`en-IN`).
- **On-device only:** Android `SpeechRecognizer` and `TextToSpeech`; no new server work, no cost, AI keys stay server-side. When speech recognition isn't available on the phone, the mic is hidden.
- **Disabled** when AI is paused or the person is signed out, like Send.

## Non-goals

Voice confirmation of changes, wake phrase, background listening, a Hindi voice, saving audio.

## Anti-goals

Any change applied without a tap; listening when the screen isn't showing; audio leaving the phone except through the system recognizer the person's phone already uses.

## Left to the builder

Exact copy beyond the above, the bar's layout, how the 8-second silence is measured, and tests for the talk-mode state machine.
