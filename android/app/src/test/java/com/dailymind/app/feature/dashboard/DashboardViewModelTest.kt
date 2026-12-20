package com.dailymind.app.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardViewModelTest {

    @Test
    fun `greetingForHour maps time of day accurately`() {
        assertEquals("Good morning", DashboardViewModel.greetingForHour(8))
        assertEquals("Good afternoon", DashboardViewModel.greetingForHour(13))
        assertEquals("Good evening", DashboardViewModel.greetingForHour(18))
        assertEquals("Working late", DashboardViewModel.greetingForHour(23))
        assertEquals("Working late", DashboardViewModel.greetingForHour(2))
    }
}
