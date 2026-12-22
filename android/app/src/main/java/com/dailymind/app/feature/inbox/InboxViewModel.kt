package com.dailymind.app.feature.inbox

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.core.database.TaskPriorityEntity
import com.dailymind.app.core.database.TaskStatusEntity
import com.dailymind.app.core.inbox.InboxRepository
import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.inbox.kindEnum
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.network.InboxItemDto
import com.dailymind.app.core.notion.NotionTasks
import com.dailymind.app.data.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

enum class InboxFilter(val label: String) { ALL("All"), EMAIL("Email"), NOTION("Notion") }

/** An open task imported from Notion, as Inbox lists it. */
data class NotionRow(
    val id: String,
    val title: String,
    val dueAtEpochMs: Long?,
    val isOverdue: Boolean,
    val inProgress: Boolean,
    val priority: TaskPriorityEntity,
    val url: String?
)

data class InboxUiState(
    val isLoading: Boolean = true,
    /** Pull-to-refresh: checking Gmail and Notion, then reloading. */
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val items: List<InboxItemDto> = emptyList(),
    val notion: List<NotionRow> = emptyList(),
    /** null until the server has answered. */
    val gmailConnected: Boolean? = null,
    val notionConnected: Boolean? = null,
    val filter: InboxFilter = InboxFilter.ALL,
    /** Suggestion or inbox-item ids with a request in flight. */
    val busyIds: Set<String> = emptySet()
) {
    /** Important emails from Gmail, newest first; each stays until the user dismisses it. */
    val emails: List<InboxItemDto>
        get() = items.filter { it.sourceType == "GMAIL" }

    /** Suggestions from text pasted before the Assistant took that over, still waiting for review. */
    val pasted: List<InboxItemDto>
        get() = items.filter { item ->
            item.sourceType != "GMAIL" && (
                item.processingStatus == "FAILED" ||
                    item.extractions.any { it.reviewStatus == "PENDING_REVIEW" }
                )
        }

    val showEmail: Boolean get() = filter != InboxFilter.NOTION
    val showNotion: Boolean get() = filter != InboxFilter.EMAIL
    val nothingConnected: Boolean get() = gmailConnected == false && notionConnected == false
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: InboxRepository,
    private val productivityRepository: ProductivityRepository
) : ViewModel() {

    private val _state = MutableStateFlow(InboxUiState())
    val state: StateFlow<InboxUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.items.collect { items -> _state.update { it.copy(items = items) } }
        }
        viewModelScope.launch {
            productivityRepository.observeTasks().collect { tasks ->
                val now = System.currentTimeMillis()
                val rows = tasks.map { it.task }
                    .filter {
                        it.deletedAtEpochMs == null &&
                            (it.status == TaskStatusEntity.TODO || it.status == TaskStatusEntity.IN_PROGRESS) &&
                            NotionTasks.isFromNotion(it.description)
                    }
                    .sortedWith(compareBy(nullsLast()) { it.dueAtEpochMs })
                    .map {
                        NotionRow(
                            id = it.id,
                            title = it.title,
                            dueAtEpochMs = it.dueAtEpochMs,
                            isOverdue = it.dueAtEpochMs != null && it.dueAtEpochMs < now,
                            inProgress = it.status == TaskStatusEntity.IN_PROGRESS,
                            priority = it.priority,
                            url = NotionTasks.pageUrl(it.description)
                        )
                    }
                _state.update { it.copy(notion = rows) }
            }
        }
        refresh()
    }

    fun setFilter(filter: InboxFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    /** Pull-to-refresh: checks recent Gmail and Notion first, then reloads the list. */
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
            // Pulls Notion changes too (the server imports them during sync).
            productivityRepository.syncWithBackend()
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
        if (!repository.hasSession()) {
            _state.update { it.copy(isLoading = false, isOffline = true) }
            return
        }
        _state.update { it.copy(isLoading = it.items.isEmpty() && it.notion.isEmpty()) }
        val connections = repository.connections()
        runCatching { repository.list() }
            .onSuccess {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isOffline = false,
                        gmailConnected = connections?.first ?: it.gmailConnected,
                        notionConnected = connections?.second ?: it.notionConnected
                    )
                }
            }
            .onFailure { error ->
                Log.w(TAG, "Inbox refresh failed", error)
                _state.update { it.copy(isLoading = false, isOffline = error is IOException) }
            }
    }

    fun retry(item: InboxItemDto) = withBusy(item.id) { repository.retry(item.id) }

    fun delete(item: InboxItemDto) = withBusy(item.id) { repository.delete(item.id) }

    fun approve(extraction: ExtractionDto) = withBusy(extraction.id) {
        repository.approve(extraction)
        _messages.tryEmit(
            if (extraction.kindEnum == SuggestionKind.EVENT && extraction.suggestedDate != null) "Added to Calendar"
            else "Reminder set"
        )
    }

    fun dismiss(extraction: ExtractionDto) = withBusy(extraction.id) { repository.dismiss(extraction) }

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

    private fun errorText(error: Throwable): String = when {
        error is IOException -> "Can't reach DailyMind. Check your connection."
        error is HttpException && error.code() == 401 -> "Please sign in again."
        else -> "Something went wrong. Try again."
    }

    private companion object {
        const val TAG = "DailyMindInbox"
    }
}
