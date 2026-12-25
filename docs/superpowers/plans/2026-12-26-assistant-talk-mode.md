# Assistant Talk Mode Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let people speak to the Assistant, hear its reply read aloud, and keep talking, while changes still need a tap on Apply.

**Architecture:** A pure state machine (`TalkMachine`) decides what happens on each event and returns commands; it is unit-tested. Thin Android wrappers drive `SpeechRecognizer` and `TextToSpeech`. A `TalkController` held by `AssistantScreen` feeds events to the machine and runs its commands; sending reuses the existing `onAsk` path, so the server is unchanged.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Android `SpeechRecognizer` / `TextToSpeech`, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-26-assistant-talk-mode-design.md`

## Global Constraints

- Language `en-IN` for recognition (`RecognizerIntent.EXTRA_LANGUAGE`) and speech (`Locale("en", "IN")`, falling back to `Locale.ENGLISH` if unsupported).
- On-device Android APIs only; no new dependencies, no server changes, no audio saved.
- Nothing is applied by voice: action cards keep their Apply / Dismiss taps.
- Silence limit about 8 seconds (`SILENCE_MS = 8_000`).
- Mic hidden when `SpeechRecognizer.isRecognitionAvailable(context)` is false; disabled whenever Send is disabled (AI paused, signed out, thinking).
- Listening and speaking stop whenever the Assistant tab is not the visible page or the app goes to the background.
- Owner commits and pushes: every "Commit" step means stop with changes uncommitted.
- Build/verify from `android/` with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` and `~/.gradle/wrapper/dists/gradle-8.13-bin/5xuhj0ry160q40clulazy9h7d/gradle-8.13/bin/gradle`. Lint baseline: 0 errors, 52 warnings, 2 hints.

## Review Focus

- Swiping to another tab while it is listening or speaking: both must stop (the pager keeps the Assistant composed, so disposal alone is not enough).
- Talking while the AI is paused, or a question `ask()` silently ignores: talk mode must not hang waiting for a reply that never comes.
- A typed question while talk mode is off: its reply must not be read aloud.
- Microphone permission refused, or "Don't ask again": typing still works and the notice explains how to allow it.
- Text-to-speech engine missing or still starting: the reply shows as text and talk mode continues without crashing.

---

### Task 1: Talk state machine

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/feature/assistant/voice/TalkMachine.kt`
- Test: `android/app/src/test/java/com/dailymind/app/feature/assistant/voice/TalkMachineTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface TalkState { data object Off; data class Listening(val partial: String = ""); data object Waiting; data class Speaking(val messageId: String, val listenAfter: Boolean) }`
  - `sealed interface TalkEvent { MicTapped; data class Partial(val text: String); data class Final(val text: String); NoSpeech; data class RecognizerError(val message: String); data class ReplyArrived(val messageId: String, val text: String, val hasActions: Boolean, val isError: Boolean); SpeechDone; data class MuteTapped(val messageId: String); StopTapped; ScreenLeft; data object CannotSend }` (objects as `data object`)
  - `sealed interface TalkCommand { StartListening; StopListening; data class Send(val text: String); data class Speak(val messageId: String, val text: String); StopSpeaking; data class ShowNotice(val text: String) }`
  - `object TalkMachine { fun reduce(state: TalkState, event: TalkEvent): Pair<TalkState, List<TalkCommand>> }`

- [ ] **Step 1: Write the failing tests** (`TalkMachineTest`, each asserting the exact `Pair`):
  - `mic starts listening from off` — `Off + MicTapped` → `Listening("") to [StartListening]`.
  - `partial text updates the bar` — `Listening("") + Partial("move the")` → `Listening("move the") to []`.
  - `final text is sent` — `Listening("x") + Final("what's due tomorrow")` → `Waiting to [StopListening, Send("what's due tomorrow")]`; `Final("  ")` → `Off to [StopListening]`.
  - `silence ends listening` — `Listening("") + NoSpeech` → `Off to [StopListening]`.
  - `recognizer error ends listening with a notice` — `+ RecognizerError("Couldn't hear that. Try again.")` → `Off to [StopListening, ShowNotice("Couldn't hear that. Try again.")]`.
  - `a reply without actions is read and then it listens again` — `Waiting + ReplyArrived("m1","Two things…",false,false)` → `Speaking("m1", true) to [Speak("m1","Two things…")]`; then `+ SpeechDone` → `Listening("") to [StartListening]`.
  - `a reply with actions is read and then it stops` — `ReplyArrived(..., hasActions = true, ...)` → `Speaking("m1", false)`; `+ SpeechDone` → `Off to []`.
  - `an error reply is read and then it stops` — `isError = true` → `Speaking("m1", false)`.
  - `mute stops reading that reply` — `Speaking("m1", true) + MuteTapped("m1")` → `Off to [StopSpeaking]`; `MuteTapped("m2")` → unchanged, `[]`.
  - `mic while speaking interrupts and listens` — `Speaking("m1", false) + MicTapped` → `Listening("") to [StopSpeaking, StartListening]`.
  - `mic while listening stops` — `Listening("a") + MicTapped` → `Off to [StopListening]`.
  - `stop and leaving the screen end everything` — from each of `Listening`, `Waiting`, `Speaking`, both `StopTapped` and `ScreenLeft` → `Off to [StopListening, StopSpeaking]`.
  - `cannot send returns to off` — `Waiting + CannotSend` → `Off to []`.
  - `replies are not read when talk mode is off` — `Off + ReplyArrived(...)` → `Off to []`; `Off + SpeechDone`, `Off + Partial("x")` → `Off to []`.
  - `mic is ignored while waiting` — `Waiting + MicTapped` → `Waiting to []`.
- [ ] **Step 2: Run to verify failure.** `gradle -q testDebugUnitTest --tests '*TalkMachineTest*'` → FAIL, unresolved `TalkMachine`.
- [ ] **Step 3: Implement `TalkMachine.reduce`** as a `when` over `(state, event)`; every pair not listed above returns `state to emptyList()`.
- [ ] **Step 4: Run to verify pass.** Same command → all PASS.
- [ ] **Step 5: Commit** (stop uncommitted).

### Task 2: Speech wrappers and manifest

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/feature/assistant/voice/SpeechIo.kt`
- Modify: `android/app/src/main/AndroidManifest.xml` (permissions block lines 4-18; existing `<queries>`)

**Interfaces:**
- Consumes: `TalkEvent` (Task 1).
- Produces:
  - `class SpeechInput(context: Context, onEvent: (TalkEvent) -> Unit) { fun start(); fun stop(); fun release() }` — `start()` creates the intent with `EXTRA_LANGUAGE = "en-IN"`, `EXTRA_PARTIAL_RESULTS = true`, `LANGUAGE_MODEL_FREE_FORM`; emits `Partial`, `Final` (best result), `NoSpeech` for `ERROR_NO_MATCH` / `ERROR_SPEECH_TIMEOUT`, `RecognizerError("Microphone is off for DailyMind.")` for `ERROR_INSUFFICIENT_PERMISSIONS`, `RecognizerError("Couldn't hear that. Try again.")` otherwise. It also posts `NoSpeech` if no partial arrives within `SILENCE_MS` of `start()`.
  - `class SpeechOutput(context: Context, onDone: () -> Unit) { fun speak(id: String, text: String); fun stop(); fun release() }` — `TextToSpeech` with `en-IN` (fallback `Locale.ENGLISH`), `UtteranceProgressListener.onDone/onError` → `onDone()` on the main thread; if the engine failed or isn't ready, `speak` calls `onDone()` immediately.
  - `fun isSpeechInputAvailable(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context)`
  - `const val SILENCE_MS = 8_000L`
- [ ] **Step 1: Add `<uses-permission android:name="android.permission.RECORD_AUDIO" />`** and, inside `<queries>`, intents for `android.speech.RecognitionService` and `android.intent.action.TTS_SERVICE`.
- [ ] **Step 2: Implement `SpeechIo.kt`** per the interfaces; all `SpeechRecognizer` calls on the main thread.
- [ ] **Step 3: Build.** `gradle -q assembleDebug` → exit 0.
- [ ] **Step 4: Commit** (stop uncommitted).

### Task 3: Talk mode on the Assistant screen

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/feature/assistant/voice/TalkController.kt`
- Modify: `android/app/src/main/java/com/dailymind/app/feature/assistant/AssistantScreen.kt` (`AssistantScreen` params ~99, `InputBar` ~380, message bubble)
- Modify: `android/app/src/main/java/com/dailymind/app/navigation/DailyMindNav.kt` (`AssistantScreen(` call ~406)

**Interfaces:**
- Consumes: `TalkMachine`, `TalkState`, `TalkEvent`, `TalkCommand` (Task 1); `SpeechInput`, `SpeechOutput`, `isSpeechInputAvailable` (Task 2); `ChatMessage` (`id`, `fromUser`, `text`, `actions`, `isError`).
- Produces:
  - `class TalkController(makeInput: ((TalkEvent) -> Unit) -> SpeechInput, makeOutput: (() -> Unit) -> SpeechOutput, private val send: (String) -> Boolean)` (the output's `onDone` dispatches `SpeechDone`) ` { val state: TalkState (Compose state); val notice: String?; fun dispatch(event: TalkEvent); fun clearNotice(); fun release() }` — runs `TalkMachine.reduce` and executes commands; `Send` calls `send(text)` and dispatches `CannotSend` when it returns false.
  - `@Composable fun rememberTalkController(canSend: () -> Boolean, onAsk: (String) -> Unit): TalkController?` — null when speech input is unavailable; releases on dispose; dispatches `ScreenLeft` on lifecycle `ON_STOP`.
  - `AssistantScreen(..., isActive: Boolean, ...)`; Nav passes `isActive = pagerState.currentPage == TopLevelDestination.ASSISTANT.ordinal`.
- [ ] **Step 1: Implement `TalkController` and `rememberTalkController`.**
- [ ] **Step 2: Wire the screen.**
  - Mic `IconButton` (`Lucide.Mic`, label "Talk") before Send in `InputBar`; enabled exactly when Send is; tapping requests `RECORD_AUDIO` via `rememberLauncherForActivityResult(RequestPermission())` first when not granted.
  - When refused: notice row above the composer, "Microphone is off for DailyMind. Allow it in Settings to talk." with an "Open settings" `TextButton` (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for the package) and a close icon.
  - When `state is Listening`: a bar above the composer with a pulsing-free dot in `primary`, "Listening…" or the partial text (1 line, ellipsis), and a "Stop" `TextButton` → `StopTapped`. A `liveRegion = Polite` on the text.
  - `LaunchedEffect(messages.lastOrNull()?.id)`: when the controller is `Waiting` and the last message is not from the user → `ReplyArrived(id, text, actions.isNotEmpty(), isError)`.
  - The bubble whose id equals `(state as? Speaking)?.messageId` shows a `Lucide.VolumeX` `IconButton` labelled "Stop reading" → `MuteTapped(id)`.
  - `LaunchedEffect(isActive)`: when false → `ScreenLeft`.
  - `canSend` = `signedIn && !aiPaused && !isThinking`.
- [ ] **Step 3: Verify.** `gradle -q assembleDebug testDebugUnitTest lintDebug` → build OK, all tests pass, lint last line `0 errors, 52 warnings, 2 hints`.
- [ ] **Step 4: Commit** (stop uncommitted).
