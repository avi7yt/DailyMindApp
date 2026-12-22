package com.dailymind.app.feature.inbox

import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.core.datastore.AppPreferencesRepository
import com.dailymind.app.core.inbox.AiUnavailableException
import com.dailymind.app.core.inbox.InboxNotifications
import com.dailymind.app.core.inbox.InboxRepository
import com.dailymind.app.core.inbox.SharedTextBus
import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.inbox.kindEnum
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.network.InboxItemDto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

data class InboxUiState(
    val isLoading: Boolean = true,
    /** Pull-to-refresh: checking Gmail and reloading the list. */
    val isRefreshing: Boolean = false,
    /** null until the server has answered. */
    val aiAvailable: Boolean? = null,
    val aiPaused: Boolean = false,
    val isOffline: Boolean = false,
    val draft: String = "",
    val isCapturing: Boolean = false,
    val items: List<InboxItemDto> = emptyList(),
    /** Suggestion or inbox-item ids with a request in flight. */
    val busyIds: Set<String> = emptySet()
) {
    /** Important emails from Gmail, newest first; each stays until the user dismisses it. */
    val emails: List<InboxItemDto>
        get() = items.filter { it.sourceType == "GMAIL" }
    val toReview: List<InboxItemDto>
        get() = items.filter { item ->
            item.sourceType != "GMAIL" && (
                item.processingStatus == "FAILED" ||
                    item.extractions.any { it.reviewStatus == "PENDING_REVIEW" }
                )
        }
    val earlier: List<InboxItemDto>
        get() = items.filter { it.sourceType != "GMAIL" && it !in toReview && it.processingStatus == "COMPLETED" }
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: InboxRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val sharedTextBus: SharedTextBus
) : ViewModel() {

    private val _state = MutableStateFlow(InboxUiState())
    val state: StateFlow<InboxUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _state.update { it.copy(aiPaused = prefs.aiPaused) }
            }
        }
        viewModelScope.launch {
            refresh()
            // Text shared from another app: capture it straight away (it was an explicit action).
            sharedTextBus.sharedText.collect { text ->
                if (text != null) {
                    sharedTextBus.consumeSharedText()
                    _state.update { it.copy(draft = text) }
                    capture(shared = true)
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    /** Pull-to-refresh: checks recent Gmail first (when connected), then reloads the list. */
    fun pullRefresh() {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            val found = if (repository.hasSession()) {
                runCatching { repository.checkGmail() }
                    .onFailure { Log.w(TAG, "Gmail check failed: ${it.message}") }
                    .getOrNull()
            } else {
                null
            }
            load()
            _state.update { it.copy(isRefreshing = false) }
            when {
                found == null -> Unit
                found == 1 -> _messages.tryEmit("1 new important email")
                found > 1 -> _messages.tryEmit("$found new important emails")
                else -> _messages.tryEmit("No new important email")
            }
        }
    }

    private suspend fun load() {
        _state.update { it.copy(isLoading = it.items.isEmpty()) }
        runCatching {
            val available = repository.aiEnabled()
            val items = repository.list()
            available to items
        }.onSuccess { (available, items) ->
            _state.update { it.copy(isLoading = false, isOffline = false, aiAvailable = available, items = items) }
        }.onFailure { error ->
            Log.w(TAG, "Inbox refresh failed", error)
            _state.update { it.copy(isLoading = false, isOffline = error is IOException || !repository.hasSession()) }
        }
    }

    fun onDraftChanged(value: String) {
        _state.update { it.copy(draft = value.take(MAX_CHARS)) }
    }

    fun capture(shared: Boolean = false) {
        val current = _state.value
        val text = current.draft.trim()
        if (text.isEmpty() || current.isCapturing) return
        if (current.aiPaused) {
            _messages.tryEmit("AI is paused. Turn it on to find tasks.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isCapturing = true) }
            val timezone = preferencesRepository.preferencesFlow.first().timezone
            runCatching { repository.capture(text, shared, timezone) }
                .onSuccess { item ->
                    _state.update {
                        it.copy(isCapturing = false, draft = "", items = listOf(item) + it.items.filterNot { old -> old.id == item.id })
                    }
                    val found = item.extractions.count { e -> e.reviewStatus == "PENDING_REVIEW" }
                    when {
                        item.processingStatus == "FAILED" -> Unit // shown on the card with Retry
                        found == 0 -> _messages.tryEmit("No tasks or events found")
                        !isAppInForeground() -> notifyFound(found)
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Capture failed", error)
                    _state.update { it.copy(isCapturing = false) }
                    if (error is AiUnavailableException) _state.update { it.copy(aiAvailable = false) }
                    _messages.tryEmit(errorText(error))
                }
        }
    }

    fun retry(item: InboxItemDto) = withBusy(item.id) {
        val updated = repository.retry(item.id)
        replaceItem(updated)
    }

    fun delete(item: InboxItemDto) = withBusy(item.id) {
        repository.delete(item.id)
        _state.update { s -> s.copy(items = s.items.filterNot { it.id == item.id }) }
    }

    fun approve(extraction: ExtractionDto) = withBusy(extraction.id) {
        repository.approve(extraction)
        markReviewed(extraction, "APPROVED")
        _messages.tryEmit(
            if (extraction.kindEnum == SuggestionKind.EVENT && extraction.suggestedDate != null) "Added to Calendar"
            else "Added to Work"
        )
    }

    fun dismiss(extraction: ExtractionDto) = withBusy(extraction.id) {
        repository.dismiss(extraction)
        markReviewed(extraction, "REJECTED")
    }

    fun resumeAi() {
        viewModelScope.launch { preferencesRepository.setAiPaused(false) }
    }

    private fun markReviewed(extraction: ExtractionDto, status: String) {
        _state.update { s ->
            s.copy(items = s.items.map { item ->
                if (item.id != extraction.inboxItemId) item
                else item.copy(extractions = item.extractions.map {
                    if (it.id == extraction.id) it.copy(reviewStatus = status) else it
                })
            })
        }
    }

    private fun replaceItem(updated: InboxItemDto) {
        _state.update { s -> s.copy(items = s.items.map { if (it.id == updated.id) updated else it }) }
    }

    private fun withBusy(id: String, block: suspend () -> Unit) {
        if (id in _state.value.busyIds) return
        viewModelScope.launch {
            _state.update { it.copy(busyIds = it.busyIds + id) }
            runCatching { block() }.onFailure {
                Log.w(TAG, "Inbox action failed", it)
                _messages.tryEmit(errorText(it))
            }
            _state.update { it.copy(busyIds = it.busyIds - id) }
        }
    }

    private suspend fun notifyFound(count: Int) {
        if (preferencesRepository.preferencesFlow.first().notificationPreferences.newTasksFoundEnabled) {
            InboxNotifications.showFound(appContext, count)
        }
    }

    private fun isAppInForeground(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun errorText(error: Throwable): String = when {
        error is AiUnavailableException -> "AI capture isn't set up on the server yet."
        error is IOException -> "Can't reach DailyMind. Check your connection."
        error is HttpException && error.code() == 429 -> "Too many captures. Try again in a few minutes."
        error is HttpException && error.code() == 401 -> "Please sign in again."
        else -> "Something went wrong. Try again."
    }

    private companion object {
        const val TAG = "DailyMindInbox"
        const val MAX_CHARS = 20_000
    }
}
