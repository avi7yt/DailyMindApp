package com.dailymind.app.core.inbox

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands text shared into DailyMind from another app (or an "open Inbox" tap on a notification)
 * from MainActivity to the Inbox screen. Held until consumed, so it survives the sign-in screen.
 */
@Singleton
class SharedTextBus @Inject constructor() {
    private val _sharedText = MutableStateFlow<String?>(null)
    val sharedText: StateFlow<String?> = _sharedText.asStateFlow()

    private val _openInbox = MutableStateFlow(false)
    val openInbox: StateFlow<Boolean> = _openInbox.asStateFlow()

    /** Set by a tap on the daily briefing notification. */
    private val _openToday = MutableStateFlow(false)
    val openToday: StateFlow<Boolean> = _openToday.asStateFlow()

    fun requestOpenToday() {
        _openToday.value = true
    }

    fun consumeOpenToday() {
        _openToday.value = false
    }

    fun share(text: String) {
        _sharedText.value = text
        _openInbox.value = true
    }

    fun requestOpenInbox() {
        _openInbox.value = true
    }

    fun consumeSharedText(): String? = _sharedText.value.also { _sharedText.value = null }

    fun consumeOpenInbox() {
        _openInbox.value = false
    }
}
