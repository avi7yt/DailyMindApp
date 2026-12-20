package com.dailymind.app.feature.work

import com.dailymind.app.core.database.SyncState
import com.dailymind.app.core.database.TaskEntity
import com.dailymind.app.core.database.TaskPriorityEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkViewModelTest {

    @Test
    fun `priorityRank orders Urgent above High above Medium above Low`() {
        assertTrue(
            WorkViewModel.priorityRank(TaskPriorityEntity.URGENT) >
                WorkViewModel.priorityRank(TaskPriorityEntity.HIGH)
        )
        assertTrue(
            WorkViewModel.priorityRank(TaskPriorityEntity.HIGH) >
                WorkViewModel.priorityRank(TaskPriorityEntity.MEDIUM)
        )
        assertTrue(
            WorkViewModel.priorityRank(TaskPriorityEntity.MEDIUM) >
                WorkViewModel.priorityRank(TaskPriorityEntity.LOW)
        )
    }

    @Test
    fun `hasPendingSync identifies unsynced Room entities`() {
        val synced = TaskEntity(
            id = "t1",
            title = "Synced",
            syncState = SyncState.SYNCED,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        val pending = synced.copy(syncState = SyncState.PENDING_CREATE)

        assertFalse(WorkViewModel.hasPendingSync(synced))
        assertTrue(WorkViewModel.hasPendingSync(pending))
    }
}
