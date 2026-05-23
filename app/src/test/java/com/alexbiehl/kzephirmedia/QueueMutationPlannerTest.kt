package com.alexbiehl.kzephirmedia

import com.alexbiehl.kzephirmedia.playback.AddBehavior
import com.alexbiehl.kzephirmedia.playback.QueueMutationPlanner
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueMutationPlannerTest {

    @Test
    fun append_addsToEnd() {
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = listOf(1L, 2L, 3L),
            incomingSongIds = listOf(9L, 10L),
            currentIndex = 1,
            addBehavior = AddBehavior.APPEND
        )

        assertEquals(listOf(1L, 2L, 3L, 9L, 10L), result)
    }

    @Test
    fun playNext_insertsAfterCurrent() {
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = listOf(1L, 2L, 3L),
            incomingSongIds = listOf(9L, 10L),
            currentIndex = 1,
            addBehavior = AddBehavior.PLAY_NEXT
        )

        assertEquals(listOf(1L, 2L, 9L, 10L, 3L), result)
    }
}


