package com.dailymind.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailymind.app.core.network.DailyMindApiService
import com.dailymind.app.core.network.EmailForwardStatusDto
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EmailForwardingUiState(
    /** null until the server has answered once. */
    val status: EmailForwardStatusDto? = null,
    val isOffline: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null
) {
    val isOn: Boolean get() = status?.address != null
}

/** Settings → Email forwarding: the user's private address and Gmail's setup code. */
@HiltViewModel
class EmailForwardingViewModel @Inject constructor(
    private val api: DailyMindApiService
) : ViewModel() {

    private val _state = MutableStateFlow(EmailForwardingUiState())
    val state: StateFlow<EmailForwardingUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /** Reloads quietly; used on open and while waiting for Gmail's confirmation code. */
    fun refresh() {
        viewModelScope.launch {
            runCatching { api.getEmailForwardStatus().data }
                .onSuccess { status -> _state.update { it.copy(status = status ?: it.status, isOffline = false) } }
                .onFailure { _state.update { it.copy(isOffline = it.status == null) } }
        }
    }

    fun turnOn() = act("Couldn't turn on forwarding. Check your connection.") {
        api.enableEmailForward().data
    }

    /** The user finished Gmail's confirmation page. */
    fun markConfirmed() = act("Couldn't save that. Check your connection.") {
        api.confirmEmailForward().data
    }

    fun newAddress() = act("Couldn't make a new address. Check your connection.") {
        api.regenerateEmailForward().data
    }

    fun turnOff() = act("Couldn't turn off forwarding. Check your connection.") {
        api.disableEmailForward()
        _state.value.status?.copy(
            address = null,
            confirmationCode = null,
            confirmationUrl = null,
            confirmed = false,
            lastReceivedAt = null
        )
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun act(failure: String, call: suspend () -> EmailForwardStatusDto?) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            runCatching { call() }
                .onSuccess { status -> _state.update { it.copy(busy = false, status = status ?: it.status) } }
                .onFailure { _state.update { it.copy(busy = false, error = failure) } }
        }
    }
}
