package com.dailymind.app.core.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleCategoryDefaultsTest {
    @Test
    fun ownCategoriesComeFirstThenRoleSuggestionsWithoutDuplicates() {
        val merged = RoleCategoryDefaults.merge(
            own = listOf("Hackathon", "exams"),
            roleDefaults = RoleCategoryDefaults.taskCategories(UserRole.STUDENT)
        )
        assertEquals(listOf("Hackathon", "exams", "Assignments", "Projects", "Personal"), merged)
    }

    @Test
    fun newUserSeesTheirRoleDefaults() {
        UserRole.entries.forEach { role ->
            val merged = RoleCategoryDefaults.merge(emptyList(), RoleCategoryDefaults.eventCategories(role))
            assertEquals(RoleCategoryDefaults.eventCategories(role), merged)
            assertTrue(RoleCategoryDefaults.taskCategories(role).isNotEmpty())
        }
    }

    @Test
    fun limitAndBlanks() {
        val merged = RoleCategoryDefaults.merge(listOf(" ", "A", "B", "C"), listOf("D", "E"), limit = 4)
        assertEquals(listOf("A", "B", "C", "D"), merged)
    }
}
