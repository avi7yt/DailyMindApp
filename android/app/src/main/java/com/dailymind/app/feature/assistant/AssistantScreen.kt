package com.dailymind.app.feature.assistant

import android.Manifest
import android.graphics.BitmapFactory
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.content.FileProvider
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.ImageOff
import com.composables.icons.lucide.ImagePlus
import com.composables.icons.lucide.Images
import com.dailymind.app.core.assistant.EncodedPhoto
import com.dailymind.app.core.assistant.keptCapture
import java.io.File
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.MicOff
import com.composables.icons.lucide.VolumeX
import com.composables.icons.lucide.X
import com.dailymind.app.feature.assistant.voice.TalkEvent
import com.dailymind.app.feature.assistant.voice.TalkState
import com.dailymind.app.core.assistant.toEditable
import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.feature.inbox.EditSuggestionSheet
import com.dailymind.app.feature.assistant.voice.rememberTalkController
import com.dailymind.app.feature.assistant.voice.talkMicLabel
import androidx.compose.material3.IconButton
import com.composables.icons.lucide.ClipboardPaste
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.CalendarCheck
import com.composables.icons.lucide.CalendarClock
import com.composables.icons.lucide.CalendarPlus
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CircleCheckBig
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.LogIn
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.SquarePen
import com.composables.icons.lucide.MessagesSquare
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import com.dailymind.app.designsystem.component.DailyMindIconTile
import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

private val SUGGESTIONS = listOf(
    "What's due this week?",
    "Plan my day",
    "Am I free tomorrow afternoon?",
    "Kal ka plan batao"
)

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    onAsk: (String) -> Unit,
    onApply: (messageId: String, actionId: String) -> Unit,
    onApplyAll: (messageId: String) -> Unit,
    onDismiss: (messageId: String, actionId: String) -> Unit,
    onEdit: (messageId: String, actionId: String, edited: ExtractionDto) -> Unit,
    onRetry: (ChatMessage) -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onDraftConsumed: () -> Unit = {},
    /** Sends the composer text together with the attached photo. */
    onSend: (String) -> Unit = onAsk,
    onAttachPhoto: (uri: Uri, tempFile: File?) -> Unit = { _, _ -> },
    onRemovePhoto: () -> Unit = {},
    onPhotoErrorShown: () -> Unit = {},
    /** False while another tab is showing: talk mode stops. */
    isActive: Boolean = true
) {
    var input by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    // Talk mode: speak a question, hear the reply, keep talking. Changes still need a tap.
    val canSend = state.signedIn && !state.aiPaused && !state.isThinking
    var micRefused by rememberSaveable { mutableStateOf(false) }
    // The proposed task or event being edited: (message id, editable copy).
    var editing by remember { mutableStateOf<Pair<String, ExtractionDto>?>(null) }
    val talk = rememberTalkController(canSend = { canSend }, onAsk = onAsk, onMicOff = { micRefused = true })
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micRefused = !granted
        if (granted) talk?.dispatch(TalkEvent.MicTapped)
    }
    val onMic: (() -> Unit)? = talk?.let { controller ->
        {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            when {
                // Waiting for a reply: the mic turns talk mode off.
                controller.state == TalkState.Waiting -> controller.dispatch(TalkEvent.StopTapped)
                granted || controller.state != TalkState.Off -> controller.dispatch(TalkEvent.MicTapped)
                else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    editing?.let { (messageId, editable) ->
        EditSuggestionSheet(
            extraction = editable,
            onDismissRequest = { editing = null },
            onAdd = { edited ->
                onEdit(messageId, editable.id, edited)
                editing = null
            },
            heading = if (editable.kind == "EVENT") "Edit event" else "Edit task",
            confirmLabel = "Save",
            kinds = listOf(SuggestionKind.TASK, SuggestionKind.EVENT),
            showNotes = false
        )
    }
    // A reply to a spoken question is read aloud.
    val lastMessage = state.messages.lastOrNull()
    LaunchedEffect(lastMessage?.id) {
        if (talk != null && talk.state == TalkState.Waiting && lastMessage != null && !lastMessage.fromUser) {
            talk.dispatch(TalkEvent.ReplyArrived(lastMessage.id, lastMessage.text, lastMessage.actions.isNotEmpty(), lastMessage.isError))
        }
    }
    LaunchedEffect(isActive) {
        if (!isActive) talk?.dispatch(TalkEvent.ScreenLeft)
    }
    val speakingId = (talk?.state as? TalkState.Speaking)?.messageId
    // Shared text that couldn't be sent straight away lands in the composer.
    LaunchedEffect(state.draft) {
        state.draft?.let {
            input = it
            onDraftConsumed()
        }
    }
    val listState = rememberLazyListState()
    val send = {
        if (input.isNotBlank() || state.pendingPhoto != null) {
            onSend(input)
            input = ""
        }
    }

    // Photo for the assistant: Android's photo picker and camera screens, so no permissions are needed.
    // Saved across recreation: turning the phone in the camera app restarts this screen.
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onAttachPhoto(it, null) }
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = keptCapture(cameraPath, saved)
        cameraPath = null
        if (file != null) onAttachPhoto(Uri.fromFile(file), file)
    }
    val openCamera = {
        val file = newCameraFile(context)
        cameraPath = file.path
        takePhoto.launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", file))
    }

    // Keep the newest message in view.
    LaunchedEffect(state.messages.size, state.isThinking) {
        val last = state.messages.size + (if (state.isThinking) 1 else 0)
        if (last > 0) listState.animateScrollToItem(last)
    }

    // The screen already sits above the bottom navigation bar, so only lift it by the part of the
    // keyboard that reaches higher than its own bottom edge (plain imePadding() would add both).
    val density = LocalDensity.current
    val keyboardHeight = WindowInsets.ime.getBottom(density)
    var spaceBelowScreen by remember { mutableIntStateOf(0) }
    val keyboardLift = with(density) { (keyboardHeight - spaceBelowScreen).coerceAtLeast(0).toDp() }

    Column(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val windowHeight = coords.findRootCoordinates().size.height
                spaceBelowScreen = (windowHeight - coords.boundsInRoot().bottom).toInt().coerceAtLeast(0)
            }
            .padding(bottom = keyboardLift)
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (state.messages.isEmpty() && !state.isThinking) {
                AssistantIntro(
                    enabled = !state.aiPaused && state.signedIn,
                    onSuggestion = onAsk,
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
                ) {
                    item(key = "clear") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onClear, enabled = !state.isThinking) {
                                Icon(Lucide.SquarePen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New chat")
                            }
                        }
                    }
                    items(state.messages, key = { it.id }) { message ->
                        if (message.fromUser) {
                            UserBubble(message.text, message.photo)
                        } else {
                            AssistantMessage(
                                message = message,
                                isSpeaking = message.id == speakingId,
                                onStopReading = { talk?.dispatch(TalkEvent.MuteTapped(message.id)) },
                                onApply = { actionId -> onApply(message.id, actionId) },
                                onApplyAll = { onApplyAll(message.id) },
                                onDismiss = { actionId -> onDismiss(message.id, actionId) },
                                onEdit = { editable -> editing = message.id to editable },
                                onRetry = { onRetry(message) }
                            )
                        }
                    }
                    if (state.isThinking) {
                        item(key = "thinking") { ThinkingDots() }
                    }
                }
            }
        }

        when {
            !state.signedIn -> NoticeBar("Sign in to use the assistant.", null, null, Lucide.LogIn)
            state.aiPaused -> NoticeBar("AI is paused. The assistant is off until you turn AI back on.", "Settings", onOpenSettings)
            else -> {
                if (micRefused) {
                    NoticeBar(
                        "Microphone is off for DailyMind. Allow it in Settings to talk.",
                        "Open settings",
                        {
                            micRefused = false
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            )
                        },
                        Lucide.MicOff,
                        onDismiss = { micRefused = false }
                    )
                } else if (state.photoError != null) {
                    NoticeBar(state.photoError, "OK", onPhotoErrorShown, Lucide.ImageOff)
                } else {
                    talk?.notice?.let { NoticeBar(it, "OK", talk::clearNotice, Lucide.MicOff) }
                }
                (talk?.state as? TalkState.Listening)?.let { listening ->
                    ListeningBar(listening.partial, onStop = { talk.dispatch(TalkEvent.StopTapped) })
                }
                InputBar(
                    value = input,
                    onValueChange = { input = it.take(ASSISTANT_MAX_CHARS) },
                    onSend = send,
                    sending = state.isThinking,
                    onMic = onMic,
                    micActive = talk != null && talk.state != TalkState.Off,
                    micLabel = talk?.let { talkMicLabel(it.state) } ?: "Talk",
                    photo = state.pendingPhoto,
                    preparingPhoto = state.preparingPhoto,
                    onTakePhoto = openCamera,
                    onChoosePhoto = {
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRemovePhoto = onRemovePhoto
                )
            }
        }
    }
}

@Composable
private fun AssistantIntro(enabled: Boolean, onSuggestion: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DailyMindIconTile(Lucide.MessagesSquare)
        Spacer(Modifier.height(DailyMindSpacing.md))
        Text("Ask about your day", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(DailyMindSpacing.xs))
        Text(
            "Ask about your tasks and calendar, or paste a message or add a photo to turn it into reminders. Changes wait for your OK.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(DailyMindSpacing.lg))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
            SUGGESTIONS.forEach { suggestion ->
                Surface(
                    shape = ButtonShape,
                    color = DailyMindTheme.colors.cardSurface,
                    border = DailyMindTheme.cardBorder,
                    enabled = enabled,
                    onClick = { onSuggestion(suggestion) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (enabled) 1f else 0.5f)
                ) {
                    Text(
                        suggestion,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = DailyMindSpacing.md, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String, photo: EncodedPhoto? = null) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
    ) {
        if (photo != null) PhotoImage(photo, contentDescription = "Photo you sent", modifier = Modifier.widthIn(max = 220.dp).heightIn(max = 280.dp))
        if (text.isNotBlank()) Surface(
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 4.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}

@Composable
private fun AssistantMessage(
    message: ChatMessage,
    isSpeaking: Boolean,
    onStopReading: () -> Unit,
    onApply: (String) -> Unit,
    onApplyAll: () -> Unit,
    onDismiss: (String) -> Unit,
    onEdit: (ExtractionDto) -> Unit,
    onRetry: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
        Surface(
            color = if (message.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = if (message.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 12.dp),
            modifier = Modifier.widthIn(max = 320.dp).semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Text(message.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
        if (isSpeaking) {
            TextButton(onClick = onStopReading) {
                Icon(Lucide.VolumeX, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Stop reading")
            }
        }
        if (message.retryText != null) {
            TextButton(onClick = onRetry) { Text("Try again") }
        }
        message.actions.forEach { card ->
            ActionCardView(
                card,
                onApply = { onApply(card.action.id) },
                onEdit = card.action.toEditable()?.let { editable -> { onEdit(editable) } },
                onDismiss = { onDismiss(card.action.id) }
            )
        }
        if (message.actions.count { it.state == ActionState.PENDING } > 1) {
            TextButton(onClick = onApplyAll) { Text("Apply all") }
        }
    }
}

@Composable
private fun ActionCardView(card: ActionCard, onApply: () -> Unit, onEdit: (() -> Unit)?, onDismiss: () -> Unit) {
    DailyMindCard(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                actionIcon(card.action.type),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(DailyMindSpacing.sm))
            Text(
                card.action.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = if (card.state == ActionState.DISMISSED) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(DailyMindSpacing.sm))
        when (card.state) {
            ActionState.PENDING, ActionState.APPLYING, ActionState.FAILED -> {
                card.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onApply,
                        enabled = card.state != ActionState.APPLYING,
                        shape = ButtonShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) { Text(if (card.state == ActionState.FAILED) "Retry" else "Apply") }
                    // Fix the title, day, time or priority before applying.
                    if (onEdit != null && card.state != ActionState.APPLYING) {
                        TextButton(onClick = onEdit, modifier = Modifier.height(36.dp)) {
                            Icon(Lucide.Pencil, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }
                    }
                    if (card.state == ActionState.PENDING) {
                        TextButton(onClick = onDismiss, modifier = Modifier.height(36.dp)) { Text("Dismiss") }
                    }
                }
            }
            ActionState.APPLIED -> StatusLine(Lucide.Check, "Done", DailyMindTheme.colors.success)
            ActionState.DISMISSED -> StatusLine(null, "Dismissed", MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusLine(icon: ImageVector?, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

private fun actionIcon(type: String): ImageVector = when (type) {
    "CREATE_TASK" -> Lucide.ListPlus
    "CREATE_EVENT" -> Lucide.CalendarPlus
    "UPDATE_EVENT" -> Lucide.CalendarClock
    "COMPLETE_TASK" -> Lucide.CircleCheckBig
    "UPDATE_TASK" -> Lucide.Pencil
    else -> Lucide.CalendarCheck
}

@Composable
private fun ThinkingDots() {
    val transition = rememberInfiniteTransition(label = "thinking")
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.semantics { contentDescription = "Assistant is thinking" }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                val alpha by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(600, delayMillis = i * 150), RepeatMode.Reverse),
                    label = "dot$i"
                )
                Box(
                    Modifier
                        .size(8.dp)
                        .alpha(alpha)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    onMic: (() -> Unit)? = null,
    micActive: Boolean = false,
    micLabel: String = "Talk",
    photo: EncodedPhoto? = null,
    preparingPhoto: Boolean = false,
    onTakePhoto: (() -> Unit)? = null,
    onChoosePhoto: (() -> Unit)? = null,
    onRemovePhoto: () -> Unit = {}
) {
    val context = LocalContext.current
    var photoMenuOpen by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
        ) {
            if (photo != null) PhotoChip(photo, onRemove = onRemovePhoto)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Mic and Send sit inside the field: the mic while it is empty (or talk mode is on),
                // Send once there is text, so the field keeps the full width.
                val hasContent = value.isNotBlank() || photo != null
                val showMic = onMic != null && (!hasContent || micActive)
                val showSend = hasContent || onMic == null
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = { Text(if (photo != null) "Add a note, or just send" else "Ask, or paste a message…") },
                    // Paste a message, email or notice; the assistant turns it into tasks and events.
                    // A photo of a list, notice or timetable; and Paste while the field is empty.
                    leadingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onTakePhoto != null && onChoosePhoto != null) {
                                Box {
                                    if (preparingPhoto) {
                                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                        }
                                    } else {
                                        IconButton(onClick = { photoMenuOpen = true }, enabled = !sending) {
                                            Icon(Lucide.ImagePlus, contentDescription = "Add a photo", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    DropdownMenu(expanded = photoMenuOpen, onDismissRequest = { photoMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Take photo") },
                                            leadingIcon = { Icon(Lucide.Camera, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                photoMenuOpen = false
                                                onTakePhoto()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Choose from gallery") },
                                            leadingIcon = { Icon(Lucide.Images, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                photoMenuOpen = false
                                                onChoosePhoto()
                                            }
                                        )
                                    }
                                }
                            }
                            if (value.isEmpty() && photo == null) {
                                IconButton(onClick = { clipboardText(context)?.let { onValueChange(it) } }) {
                                    Icon(Lucide.ClipboardPaste, contentDescription = "Paste", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    },
                    trailingIcon = {
                        Row(
                            modifier = Modifier.padding(end = DailyMindSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showMic && onMic != null) {
                                // Talk: tap to speak, tap again to stop. Off while a reply is on its way.
                                if (micActive) {
                                    FilledTonalIconButton(onClick = onMic, shape = CircleShape, modifier = Modifier.size(40.dp)) {
                                        Icon(Lucide.MicOff, contentDescription = micLabel, modifier = Modifier.size(20.dp))
                                    }
                                } else {
                                    IconButton(onClick = onMic, enabled = !sending, modifier = Modifier.size(40.dp)) {
                                        Icon(Lucide.Mic, contentDescription = micLabel, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            if (showSend) {
                                FilledIconButton(
                                    onClick = onSend,
                                    enabled = hasContent && !sending && !preparingPhoto,
                                    shape = CircleShape,
                                    colors = IconButtonDefaults.filledIconButtonColors(),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Lucide.ArrowUp, contentDescription = "Send", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = DailyMindFieldDefaults.outlinedColors(),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (!sending && !preparingPhoto && hasContent) onSend() })
                )
            }
        }
    }
}

/** The attached photo above the field, with a button to remove it. */
@Composable
private fun PhotoChip(photo: EncodedPhoto, onRemove: () -> Unit) {
    Box {
        PhotoImage(photo, contentDescription = "Attached photo", modifier = Modifier.size(56.dp), crop = true)
        Surface(
            onClick = onRemove,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 8.dp, y = (-8).dp)
                .size(24.dp)
                .semantics { contentDescription = "Remove photo" }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Lucide.X, contentDescription = null, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** A sent or attached photo, decoded once from its JPEG bytes. */
@Composable
private fun PhotoImage(photo: EncodedPhoto, contentDescription: String, modifier: Modifier = Modifier, crop: Boolean = false) {
    val bitmap = remember(photo) {
        runCatching { BitmapFactory.decodeByteArray(photo.jpeg, 0, photo.jpeg.size)?.asImageBitmap() }.getOrNull()
    } ?: return
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        contentScale = if (crop) ContentScale.Crop else ContentScale.Fit,
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    )
}

/** A fresh file in the cache for the camera app to write into; shared through the FileProvider. */
private fun newCameraFile(context: Context): File {
    val dir = File(context.cacheDir, "photos").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() } // Leftovers from an interrupted capture.
    return File(dir, "capture-${System.currentTimeMillis()}.jpg")
}

/** While talk mode listens: what it has heard so far, and Stop. */
@Composable
private fun ListeningBar(partial: String, onStop: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xs, top = DailyMindSpacing.xxs, bottom = DailyMindSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(DailyMindSpacing.sm))
            Text(
                partial.ifBlank { "Listening…" },
                style = MaterialTheme.typography.bodyMedium,
                color = if (partial.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
            )
            TextButton(onClick = onStop) { Text("Stop") }
        }
    }
}

@Composable
private fun NoticeBar(
    text: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    icon: ImageVector = Lucide.Pause,
    onDismiss: (() -> Unit)? = null
) {
    AnimatedVisibility(visible = true, enter = fadeIn()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(DailyMindSpacing.sm))
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) { Text(actionLabel) }
                }
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss) {
                        Icon(Lucide.X, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun clipboardText(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
}
