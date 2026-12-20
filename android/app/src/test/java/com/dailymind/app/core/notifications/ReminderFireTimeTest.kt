package com.dailymind.app.core.notifications

import com.dailymind.app.core.database.ReminderEntity
import com.dailymind.app.core.database.ReminderStatusEntity
import com.dailymind.app.core.database.ReminderTargetTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderFireTimeTest {

    private fun reminder(
        status: ReminderStatusEntity,
        snoozedUntil: Long? = null,
        deletedAt: Long? = null
    ) = ReminderEntity(
        id = "r1",
        targetType = ReminderTargetTypeEntity.TASK,
        taskId = "t1",
        title = "Test",
        remindAtEpochMs = 1_000L,
        status = status,
        snoozedUntilEpochMs = snoozedUntil,
        createdAtEpochMs = 0L,
        updatedAtEpochMs = 0L,
        deletedAtEpochMs = deletedAt
    )

    @Test
    fun scheduledReminderFiresAtRemindTime() {
        assertEquals(1_000L, reminder(ReminderStatusEntity.SCHEDULED).fireAtEpochMs())
    }

    @Test
    fun snoozedReminderFiresAtSnoozeTime() {
        assertEquals(5_000L, reminder(ReminderStatusEntity.SNOOZED, snoozedUntil = 5_000L).fireAtEpochMs())
    }

    @Test
    fun snoozedWithoutTimeFallsBackToRemindTime() {
        assertEquals(1_000L, reminder(ReminderStatusEntity.SNOOZED).fireAtEpochMs())
    }

    @Test
    fun finishedOrDeletedRemindersNeverFire() {
        assertNull(reminder(ReminderStatusEntity.TRIGGERED).fireAtEpochMs())
        assertNull(reminder(ReminderStatusEntity.COMPLETED).fireAtEpochMs())
        assertNull(reminder(ReminderStatusEntity.CANCELLED).fireAtEpochMs())
        assertNull(reminder(ReminderStatusEntity.SCHEDULED, deletedAt = 2_000L).fireAtEpochMs())
    }
}
