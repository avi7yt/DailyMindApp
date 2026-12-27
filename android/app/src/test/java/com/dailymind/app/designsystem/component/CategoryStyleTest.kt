package com.dailymind.app.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryStyleTest {

    @Test
    fun `the same name always gets the same slot, ignoring case and spaces`() {
        assertEquals(categorySlot("Study"), categorySlot(" study "))
        assertEquals(categorySlot("Client work"), categorySlot("CLIENT WORK"))
        assertTrue(categorySlot("Gym") in 0 until CATEGORY_SLOTS)
    }

    @Test
    fun `names spread across the slots`() {
        val names = listOf("Assignments", "Classes", "Exams", "Labs", "Clubs", "Personal", "Meetings", "Invoices",
            "Hiring", "Reports", "Gym", "Reading", "Family", "Travel", "Health", "Finance")
        assertTrue(names.map(::categorySlot).toSet().size >= 6)
    }

    @Test
    fun `no category has no slot`() {
        assertNull(categorySlotOrNull(null))
        assertNull(categorySlotOrNull("  "))
    }

    @Test
    fun `known categories get an icon and others their first letter`() {
        assertEquals(CategoryGlyph.Icon(CategoryIcon.NOTEBOOK), categoryGlyph("Assignments"))
        assertEquals(CategoryGlyph.Icon(CategoryIcon.PEOPLE), categoryGlyph("team syncs"))
        assertEquals(CategoryGlyph.Icon(CategoryIcon.HEART), categoryGlyph("Personal"))
        assertEquals(CategoryGlyph.Letter("G"), categoryGlyph("gym"))
        assertEquals(CategoryGlyph.Icon(CategoryIcon.LIST), categoryGlyph(null))
        assertNotEquals(categoryGlyph("Exams"), categoryGlyph("Classes"))
    }
}
