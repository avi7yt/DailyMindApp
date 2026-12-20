package com.dailymind.app.core.profile

import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.model.IntegrationConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkProfileTest {

    @Test
    fun `UserRole fromTag resolves all supported roles and defaults safely`() {
        assertEquals(UserRole.STUDENT, UserRole.fromTag("college_student"))
        assertEquals(UserRole.FREELANCER, UserRole.fromTag("freelancer"))
        assertEquals(UserRole.STARTUP_FOUNDER, UserRole.fromTag("startup_founder"))
        assertEquals(UserRole.PROFESSIONAL, UserRole.fromTag("professional"))
        assertEquals(UserRole.TEAM_MANAGER, UserRole.fromTag("team_manager"))
        assertEquals(UserRole.STUDENT, UserRole.fromTag("unknown_role"))
    }

    @Test
    fun `fromStoredPreferences restores custom sections and categories`() {
        val config = RoleDashboardDefaults.fromStoredPreferences(
            role = UserRole.FREELANCER,
            rawSectionOrder = "priorities,briefing,schedule",
            rawCategoryOrder = "finance,deadlines"
        )

        assertEquals(
            listOf(DashboardSection.PRIORITIES, DashboardSection.BRIEFING, DashboardSection.SCHEDULE),
            config.sectionOrder
        )
        assertEquals(
            listOf(InformationCategory.FINANCE, InformationCategory.DEADLINES),
            config.preferredCategories
        )
    }

    @Test
    fun `integrations never fabricate connected state in default catalog`() {
        UserRole.entries.forEach { role ->
            val config = RoleDashboardDefaults.forRole(role)
            val integrations = RoleDemoCatalog.integrationsFor(config)
            assertEquals(6, integrations.size)
            assertTrue(integrations.all { it.state == IntegrationConnectionState.NOT_CONNECTED })
            assertEquals(3, integrations.count { it.isRecommended })
        }
    }
}
