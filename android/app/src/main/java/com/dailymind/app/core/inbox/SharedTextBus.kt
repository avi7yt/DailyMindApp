package com.dailymind.app.core.inbox

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands text shared into DailyMind from another app to the Assistant (which turns it into
 * proposed tasks and events), and "open this tab" requests from notifications to the tab bar.
 * Held until consumed, so it survives the sign-in screen.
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

    /** Text shared from another app goes to the Assistant. */
    private val _openAssistant = MutableStateFlow(false)
    val openAssistant: StateFlow<Boolean> = _openAssistant.asStateFlow()

    fun share(text: String) {
        _sharedText.value = text
        _openAssistant.value = true
    }

    fun consumeOpenAssistant() {
        _openAssistant.value = false
    }

    fun requestOpenInbox() {
        _openInbox.value = true
    }

    fun consumeSharedText(): String? = _sharedText.value.also { _sharedText.value = null }

    fun consumeOpenInbox() {
        _openInbox.value = false
    }

    /** A day tapped outside the Calendar (Profile → Months) to show in the Calendar. */
    private val _calendarDay = MutableStateFlow<java.time.LocalDate?>(null)
    val calendarDay: StateFlow<java.time.LocalDate?> = _calendarDay.asStateFlow()

    private val _openCalendar = MutableStateFlow(false)
    val openCalendar: StateFlow<Boolean> = _openCalendar.asStateFlow()

    fun requestCalendarDay(day: java.time.LocalDate) {
        _calendarDay.value = day
        _openCalendar.value = true
    }

    fun consumeCalendarDay() {
        _calendarDay.value = null
    }

    fun consumeOpenCalendar() {
        _openCalendar.value = false
    }
}
