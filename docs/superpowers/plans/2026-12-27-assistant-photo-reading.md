# Assistant Photo Reading Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In the Assistant tab, the person attaches one photo (camera or gallery). The AI reads it and either proposes one task/event card per dated item or summarizes it in plain words.

**Architecture:** The phone shrinks the photo to JPEG and sends it as base64 on the existing `POST /assistant/ask`. The server passes it as an image part to a provider that can see images (Gemini, or Claude when its key is set) together with the existing assistant prompt plus photo rules. The reply uses the existing reply + actions shape, so cards, Edit, Apply all and the reminders created on Apply are all reused.

**Tech Stack:** Node/Express/Zod/vitest (backend); Kotlin, Compose, Hilt, Retrofit, kotlinx.serialization, JUnit (Android).

**Spec:** `docs/superpowers/specs/2026-12-27-assistant-photo-reading-design.md`

## Global Constraints

- The image is never logged, stored or re-sent in history. History text for a photo turn is `"[Photo] <their text>"`, or `"[Photo]"` when there's no text.
- Accepted mime types: `image/jpeg`, `image/png`, `image/webp`. Decoded size must be 2 MB or less (2 * 1024 * 1024 bytes).
- JSON body limit is 4 MB on `/api/v1/assistant/ask` only. Every other route stays at 1 MB.
- Action limit: 15 per reply with a photo, 5 without.
- `<calendar>` covers 35 days with a photo, 14 without.
- Reply language follows the person's message. With no message, English.
- Error text when no image-capable provider works: `Couldn't read the photo right now. Try again in a minute.`
- Phone shrink: long edge 1600px, JPEG quality 80. If the result is over 1.5 MB, re-encode at 1200px.
- No CAMERA or storage permission. Gallery uses `PickVisualMedia(ImageOnly)`. Camera uses `TakePicture` with a FileProvider URI under `cacheDir/photos/`.
- No database changes. AI keys stay server-side.
- Don't commit. The user commits and pushes themselves.

## Review Focus

1. **Photo sent while Gemini is rate-limited and Claude has no key:** clear 502 with the photo error text, never a Groq call that ignores the image. Test in Task 1 (`visionChain` excludes groq) and Task 2 (empty vision chain throws `AiExtractionError` with the photo text).
2. **Photo with no typed message:** the server accepts it, and the phone enables Send with only a photo. Test in Task 3 (image-only body passes validation).
3. **Large phone photo (12 MP, about 4 MB):** shrunk below 1.5 MB before sending, so it isn't rejected with 413. Test in Task 4 (`scaledSize` math).
4. **Retry after a failed photo request:** the same photo is re-sent, not just the text. Test in Task 5 (failed message keeps `retryPhoto`).
5. **Photo rotated by EXIF (portrait camera shot):** the AI gets an upright image. Covered in Task 4 code: apply `ExifInterface` orientation before scaling. Checked by hand on the emulator.

---

### Task 1: Providers accept an image, and a vision-only chain

**Files:**
- Modify: `backend/src/services/aiProviders.ts`
- Modify: `backend/src/services/aiExtractor.ts` (add `visionChain`)
- Test: `backend/tests/aiProviders.test.ts` (new)

**Interfaces:**
- Produces: `export interface ProviderImage { mimeType: 'image/jpeg' | 'image/png' | 'image/webp'; data: string /* base64 */ }`
- Produces: `ProviderRequest.image?: ProviderImage`
- Produces: `export function supportsImages(p: ProviderName): boolean` (gemini and anthropic return true; groq returns false)
- Produces: `export function visionChain(): ProviderName[]` in aiExtractor.ts. It returns `providerChain()` filtered by `supportsImages`, then appends `'anthropic'` when `hasKey('anthropic')` and it isn't already in the list.

- [ ] **Step 1: Write failing tests.**
  - `supportsImages('groq') === false`, while `supportsImages('gemini')` and `supportsImages('anthropic')` are true.
  - With `fetch` stubbed via `vi.stubGlobal`, `callProvider('gemini', {system, user, schema, image: {mimeType:'image/jpeg', data:'QUJD'}})` posts `contents[0].parts` whose first entry is `{ inlineData: { mimeType: 'image/jpeg', data: 'QUJD' } }` and whose last entry is `{ text: user }`.
  - Without `image`, `parts` is exactly `[{ text: user }]`.
- [ ] **Step 2: Run** `cd backend && npx vitest run tests/aiProviders.test.ts`. Expected: FAIL (`supportsImages` not exported).
- [ ] **Step 3: Implement.**
  - Gemini: put the inlineData part before the text part.
  - Anthropic: use content `[ { type:'image', source:{ type:'base64', media_type, data } }, { type:'text', text:user } ]` when there's an image.
  - Groq: throw `new ProviderError('no image support', 'unavailable')` if an image is passed. This is a defensive check; the chain should never send one.
  - Add `visionChain`.
- [ ] **Step 4: Run** the same command, then `npx vitest run`. Expected: all PASS.

### Task 2: Assistant handles a photo (prompt, action limit, calendar)

**Files:**
- Modify: `backend/src/services/assistant/context.ts` (`resolveActions` limit parameter)
- Modify: `backend/src/services/assistant/assistant.ts`
- Test: `backend/tests/assistant.test.ts`

**Interfaces:**
- Consumes: `ProviderImage`, `visionChain` (Task 1)
- Produces: `resolveActions(raw, refs, tz, maxActions = 5)`
- Produces: `buildUserPrompt(itemsText, history, message, timezone, now, hasPhoto = false)`. With a photo, the calendar has 35 days and the last line reads `The person sent a photo` plus `with this message: <message>` when there's a message.
- Produces: `askAssistant({ ..., image?: ProviderImage })`. It uses `visionChain()` when there's an image and passes `maxActions` 15. With an empty vision chain it throws `AiExtractionError('Couldn't read the photo right now. Try again in a minute.')`, and it throws the same error when every provider failed with a retryable error.
- Produces: `PHOTO_RULES` string, appended to `SYSTEM_PROMPT` only for photo requests. The rules from the spec's Prompt bullet go in verbatim in meaning, including "At most 15 actions" for photos.

- [ ] **Step 1: Write failing tests.**
  - `resolveActions(twenty, refs, TZ, 15)` returns 15 items.
  - The existing cap test still gives 5.
  - `buildUserPrompt('', [], '', TZ, now, true)` contains the line for the 35th day and `The person sent a photo`.
  - `buildUserPrompt('', [], 'hi', TZ, now)` has 14 day lines.
- [ ] **Step 2: Run** `npx vitest run tests/assistant.test.ts`. Expected: FAIL.
- [ ] **Step 3: Implement** the signatures above. `upcomingDays(now, tz, days)` takes the count.
- [ ] **Step 4: Run** `npx vitest run`. Expected: all PASS.

### Task 3: Route accepts `image`, with a 4 MB body limit on this route only

**Files:**
- Modify: `backend/src/modules/assistant/assistant.routes.ts`
- Modify: `backend/src/app.ts` (mount `express.json({ limit: '4mb' })` for `${API_PREFIX}/assistant/ask` before the global 1 MB parser; the global parser skips bodies that are already parsed)
- Test: `backend/tests/api.test.ts`

**Interfaces:**
- Consumes: `askAssistant({ image })` (Task 2)
- Produces: body schema `message: string trim, 0..6000` (default `''`), `image?: { mimeType: enum(3), data: base64 string }`. A refine rejects requests with no message and no image (message "Ask something"). The decoded byte length of `data` must be ≤ 2 MB, otherwise 400 `Photo is too large`.

- [ ] **Step 1: Write failing tests** (supertest, authed as user A, `isAiEnabled` mocked true where needed).
  - `{}` returns 400.
  - `{ image: { mimeType: 'image/gif', data: 'QUJD' } }` returns 400.
  - An image whose decoded size is 2 MB + 1 byte returns 400.
  - A 3 MB JSON body to `/api/v1/assistant/ask` does not return 413.
  - A 3 MB JSON body to `/api/v1/tasks` returns 413.
  - A valid image-only body passes validation, so the status isn't 400. Mock `askAssistant` to resolve `{ reply: 'ok', actions: [] }` and expect 200.
- [ ] **Step 2: Run** `npx vitest run tests/api.test.ts`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `npx vitest run && npx tsc --noEmit`. Expected: PASS, no type errors.

### Task 4: Android photo encoding and request types

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/core/assistant/PhotoEncoder.kt`
- Modify: `android/app/src/main/java/com/dailymind/app/core/network/ApiDto.kt`
- Test: `android/app/src/test/java/com/dailymind/app/core/assistant/PhotoEncoderTest.kt`

**Interfaces:**
- Produces: `@Serializable data class AssistantImageDto(val mimeType: String, val data: String)`. `AssistantAskRequest` gains `val image: AssistantImageDto? = null`.
- Produces: `data class EncodedPhoto(val jpeg: ByteArray)` with `fun toDto(): AssistantImageDto` (mime `image/jpeg`, Base64 NO_WRAP via `java.util.Base64`).
- Produces: `fun scaledSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int>`. It is pure: aspect is kept, it never upscales, and each side is at least 1.
- Produces: `fun photoTurnText(text: String): String`, which returns `"[Photo] $text"`, or `"[Photo]"` when text is blank.
- Produces: `@Singleton class PhotoEncoder @Inject constructor(@ApplicationContext context)` with `suspend fun encode(uri: Uri): EncodedPhoto` (on Dispatchers.IO). It decodes with inSampleSize, applies the ExifInterface rotation, scales to 1600 (1200 if the JPEG is over 1.5 MB), and uses quality 80.
- Uses `androidx.exifinterface:exifinterface`. Add it to the version catalog if it's missing.

- [ ] **Step 1: Write failing tests.**
  - `scaledSize(4000, 3000, 1600) == 1600 to 1200`
  - `scaledSize(3000, 4000, 1600) == 1200 to 1600`
  - `scaledSize(800, 600, 1600) == 800 to 600`
  - `photoTurnText("") == "[Photo]"`
  - `photoTurnText("dates?") == "[Photo] dates?"`
  - `EncodedPhoto(byteArrayOf(65,66,67)).toDto() == AssistantImageDto("image/jpeg", "QUJD")`
- [ ] **Step 2: Run** `gradle -q testDebugUnitTest --tests '*PhotoEncoderTest'`. Expected: FAIL (compile error).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the same. Expected: PASS.

### Task 5: ViewModel sends a photo, keeps it for retry, and writes it into history as text

**Files:**
- Modify: `android/app/src/main/java/com/dailymind/app/feature/assistant/AssistantViewModel.kt`
- Test: `android/app/src/test/java/com/dailymind/app/feature/assistant/AssistantPhotoTest.kt`

**Interfaces:**
- Consumes: `EncodedPhoto`, `photoTurnText`, `AssistantImageDto` (Task 4)
- Produces: `ChatMessage.photo: EncodedPhoto? = null` (on the user's message) and `ChatMessage.retryPhoto: EncodedPhoto? = null` (on a failed reply).
- Produces: `fun ask(rawText: String, photo: EncodedPhoto? = null)`. It's allowed when the text is blank but there's a photo. The history mapping uses `photoTurnText(m.text)` for user messages that have a photo. `retry` passes `retryPhoto` back.
- Produces: `internal fun historyOf(messages: List<ChatMessage>): List<ChatTurnDto>`, extracted from `ask` so it can be tested.

- [ ] **Step 1: Write failing tests.**
  - `historyOf` on [user message with photo and text "", assistant "Found 3"] gives `[ChatTurnDto("user","[Photo]"), ChatTurnDto("assistant","Found 3")]`.
  - Error messages are excluded.
- [ ] **Step 2: Run** `gradle -q testDebugUnitTest --tests '*AssistantPhotoTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.** In the failure branch set `retryPhoto = photo`. Request: `AssistantAskRequest(text, history, zone, photo?.toDto())`.
- [ ] **Step 4: Run** the full `gradle -q testDebugUnitTest`. Expected: PASS.

### Task 6: Attach button, camera and gallery, thumbnail, photo bubble

**Files:**
- Modify: `android/app/src/main/java/com/dailymind/app/feature/assistant/AssistantScreen.kt` (InputBar, UserBubble, screen state)
- Modify: `android/app/src/main/AndroidManifest.xml` (add a `<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.photos" android:exported="false" android:grantUriPermissions="true">` with meta-data `@xml/photo_paths`)
- Create: `android/app/src/main/res/xml/photo_paths.xml` (`<cache-path name="photos" path="photos/" />`)

**Interfaces:**
- Consumes: `PhotoEncoder.encode`, `AssistantViewModel.ask(text, photo)` (Tasks 4–5)
- InputBar gains `onAttach: (() -> Unit)?`, `attachEnabled: Boolean`, `photo: EncodedPhoto?`, `onRemovePhoto: () -> Unit`.
  - The leading icon is Lucide `ImagePlus` (40dp, CircleShape, contentDescription "Add a photo").
  - Tapping it opens a `DropdownMenu` with "Take photo" (Lucide Camera) and "Choose from gallery" (Lucide Images).
  - The thumbnail is 56dp, shape `MaterialTheme.shapes.large`, with a 24dp X button (contentDescription "Remove photo"), shown above the field.
  - Send shows when the text isn't blank or a photo is attached.
- In the screen:
  - The pending photo is held in `rememberSaveable`-free state, because the bytes can't be saved.
  - The camera file is `File(cacheDir/photos, "capture.jpg")`. It is deleted after encoding or on cancel.
  - Encoding runs in a coroutine. While it runs, the attach button shows a small progress indicator.
  - An encoding failure shows the NoticeBar text "Couldn't open that photo".
- UserBubble gains `photo: EncodedPhoto?`. It shows the decoded `ImageBitmap` (`remember(photo) { BitmapFactory.decodeByteArray(...) }`), max width 220dp, shape large, above the text. It shows no text bubble when the text is blank.
- The attach button is disabled whenever Send is disabled (AI paused, signed out, thinking).

- [ ] **Step 1: Build.** `gradle -q assembleDebug testDebugUnitTest lintDebug`. Expected: build OK, tests pass, lint at the baseline of 0 errors.
- [ ] **Step 2: Check on the emulator** (DMReview, no lock).
  - Assistant tab: the attach icon is visible, the menu opens, the gallery picker opens, and the camera opens the emulator's camera app.
  - After choosing a photo the thumbnail shows and X removes it.
  - Capture the screens to `.impeccable/review/photo-*.png` and look at them.
  - Sending needs a signed-in backend session plus the deployed backend, so the end-to-end send is checked by the user after the Render deploy.
