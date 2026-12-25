package com.dailymind.app.feature.assistant

import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.assistant.withEdits
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.core.assistant.AssistantActionApplier
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.inbox.SharedTextBus
import com.dailymind.app.core.network.AssistantActionDto
import com.dailymind.app.core.network.AssistantAskRequest
import com.dailymind.app.core.network.ChatTurnDto
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/** Matches the server limit: long enough for a pasted email or notice. */
const val ASSISTANT_MAX_CHARS = 6000

enum class ActionState { PENDING, APPLYING, APPLIED, DISMISSED, FAILED }

data class ActionCard(val action: AssistantActionDto, val state: ActionState = ActionState.PENDING, val error: String? = null)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val actions: List<ActionCard> = emptyList(),
    val isError: Boolean = false,
    /** For a failed question: lets the user try it again. */
    val retryText: String? = null
)

data class AssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val aiPaused: Boolean = false,
    val signedIn: Boolean = true,
    /** Shared text that couldn't be sent straight away (AI paused or busy): goes into the composer. */
    val draft: String? = null
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val api: DailyMindApiService,
    private val applier: AssistantActionApplier,
    private val productivityRepository: ProductivityRepository,
    preferencesRepository: AppPreferencesRepository,
    private val sharedTextBus: SharedTextBus
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState(signedIn = productivityRepository.hasBackendSession()))
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs -> _state.update { it.copy(aiPaused = prefs.aiPaused) } }
        }
        // Text shared from another app (an explicit action): ask about it straight away.
        viewModelScope.launch {
            sharedTextBus.sharedText.collect { shared ->
                val text = shared?.trim()?.take(ASSISTANT_MAX_CHARS) ?: return@collect
                sharedTextBus.consumeSharedText()
                val current = _state.value
                if (current.signedIn && !current.aiPaused && !current.isThinking) ask(text)
                else _state.update { it.copy(draft = text) }
            }
        }
    }

    fun consumeDraft() {
        _state.update { it.copy(draft = null) }
    }

    fun ask(rawText: String) {
        val text = rawText.trim()
        val current = _state.value
        if (text.isEmpty() || current.isThinking || current.aiPaused) return

        // Earlier turns give the assistant context for follow-ups ("move it to 5 instead").
        val history = current.messages
            .filter { !it.isError }
            .takeLast(MAX_HISTORY)
            .map { ChatTurnDto(role = if (it.fromUser) "user" else "assistant", text = it.text) }

        _state.update {
            it.copy(
                messages = it.messages.filterNot { m -> m.retryText != null } + ChatMessage(fromUser = true, text = text),
                isThinking = true
            )
        }

        viewModelScope.launch {
            val reply = runCatching {
                api.askAssistant(AssistantAskRequest(text, history, ZoneId.systemDefault().id)).data
                    ?: error("Empty reply")
            }
            _state.update { state ->
                val message = reply.fold(
                    onSuccess = { dto -> ChatMessage(fromUser = false, text = dto.reply, actions = dto.actions.map { ActionCard(it) }) },
                    onFailure = { error ->
                        Log.w(TAG, "Assistant request failed", error)
                        ChatMessage(fromUser = false, text = errorText(error), isError = true, retryText = text)
                    }
                )
                state.copy(messages = state.messages + message, isThinking = false)
            }
        }
    }

    /** Re-sends a question that failed, without showing it twice. */
    fun retry(message: ChatMessage) {
        val text = message.retryText ?: return
        _state.update { state ->
            val index = state.messages.indexOfFirst { it.id == message.id }
            // Drop the failed reply and the question before it; ask() adds the question again.
            val trimmed = if (index > 0 && state.messages[index - 1].fromUser) {
                state.messages.filterIndexed { i, _ -> i != index && i != index - 1 }
            } else {
                state.messages.filterNot { it.id == message.id }
            }
            state.copy(messages = trimmed)
        }
        ask(text)
    }

    fun apply(messageId: String, actionId: String) {
        val card = findCard(messageId, actionId) ?: return
        if (card.state != ActionState.PENDING && card.state != ActionState.FAILED) return
        setCard(messageId, actionId) { it.copy(state = ActionState.APPLYING, error = null) }
        viewModelScope.launch {
            runCatching { applier.apply(card.action) }
                .onSuccess { setCard(messageId, actionId) { it.copy(state = ActionState.APPLIED) } }
                .onFailure { error ->
                    Log.w(TAG, "Applying ${card.action.type} failed", error)
                    val text = (error as? AssistantActionApplier.NotApplicable)?.message ?: "Couldn't make that change"
                    setCard(messageId, actionId) { it.copy(state = ActionState.FAILED, error = text) }
                }
        }
    }

    fun applyAll(messageId: String) {
        _state.value.messages.firstOrNull { it.id == messageId }?.actions
            ?.filter { it.state == ActionState.PENDING }
            ?.forEach { apply(messageId, it.action.id) }
    }

    /** Replaces a proposed new task or event with the person's edits; it still needs Apply. */
    fun edit(messageId: String, actionId: String, edited: ExtractionDto) =
        setCard(messageId, actionId) {
            if (it.state == ActionState.PENDING || it.state == ActionState.FAILED) {
                it.copy(action = it.action.withEdits(edited, ZoneId.systemDefault()), state = ActionState.PENDING, error = null)
            } else it
        }

    fun dismiss(messageId: String, actionId: String) =
        setCard(messageId, actionId) { if (it.state == ActionState.PENDING) it.copy(state = ActionState.DISMISSED) else it }

    fun clearChat() {
        if (_state.value.isThinking) return
        _state.update { it.copy(messages = emptyList()) }
    }

    private fun findCard(messageId: String, actionId: String): ActionCard? =
        _state.value.messages.firstOrNull { it.id == messageId }?.actions?.firstOrNull { it.action.id == actionId }

    private fun setCard(messageId: String, actionId: String, transform: (ActionCard) -> ActionCard) {
        _state.update { state ->
            state.copy(
                messages = state.messages.map { message ->
                    if (message.id != messageId) message
                    else message.copy(actions = message.actions.map { if (it.action.id == actionId) transform(it) else it })
                }
            )
        }
    }

    private fun errorText(error: Throwable): String = when {
        error is HttpException && error.code() == 503 -> "The assistant isn't available on the server right now."
        error is HttpException && error.code() == 429 -> "That's a lot of questions. Try again in a few minutes."
        error is HttpException && error.code() == 401 -> "Please sign in again to use the assistant."
        error is HttpException ->
            serverMessage(error) ?: "Couldn't get an answer. Try again."
        error is IOException -> "No connection. Check your internet and try again."
        else -> "Couldn't get an answer. Try again."
    }

    private fun serverMessage(error: HttpException): String? {
        val body = error.response()?.errorBody()?.string() ?: return null
        return Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
    }

    private companion object {
        const val TAG = "Assistant"
        const val MAX_HISTORY = 10
    }
}
