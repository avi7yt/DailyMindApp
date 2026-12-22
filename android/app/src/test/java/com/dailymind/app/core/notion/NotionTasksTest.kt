package com.dailymind.app.core.notion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotionTasksTest {
    @Test
    fun `recognises imported tasks and reads the page link`() {
        val description = "From Notion: https://www.notion.so/Write-report-abc123"
        assertTrue(NotionTasks.isFromNotion(description))
        assertEquals("https://www.notion.so/Write-report-abc123", NotionTasks.pageUrl(description))
    }

    @Test
    fun `imported task without a link has no url`() {
        assertTrue(NotionTasks.isFromNotion("From Notion"))
        assertNull(NotionTasks.pageUrl("From Notion"))
    }

    @Test
    fun `ordinary tasks are not from Notion`() {
        assertFalse(NotionTasks.isFromNotion(null))
        assertFalse(NotionTasks.isFromNotion("Notes from the meeting"))
        assertNull(NotionTasks.pageUrl("See https://example.com"))
    }
}
