package com.alexbiehl.kzephirmedia

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alexbiehl.kzephirmedia.playback.AddBehavior
import com.alexbiehl.kzephirmedia.playback.QueueMutationPlanner
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationAndQueueTest {

    @Test
    fun queueAppendBehaviorAddsToEnd() {
        val existing = listOf(1L, 2L, 3L)
        val incoming = listOf(99L, 100L)
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = existing,
            incomingSongIds = incoming,
            currentIndex = 1,
            addBehavior = AddBehavior.APPEND
        )
        assertEquals(listOf(1L, 2L, 3L, 99L, 100L), result)
    }

    @Test
    fun queuePlayNextInsertsBehindCurrent() {
        val existing = listOf(1L, 2L, 3L)
        val incoming = listOf(99L, 100L)
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = existing,
            incomingSongIds = incoming,
            currentIndex = 1,
            addBehavior = AddBehavior.PLAY_NEXT
        )
        assertEquals(listOf(1L, 2L, 99L, 100L, 3L), result)
    }

    @Test
    fun queuePlayNextWithEmptyQueue() {
        val existing = emptyList<Long>()
        val incoming = listOf(99L, 100L)
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = existing,
            incomingSongIds = incoming,
            currentIndex = 0,
            addBehavior = AddBehavior.PLAY_NEXT
        )
        assertEquals(listOf(99L, 100L), result)
    }

    @Test
    fun queuePlayNextWithInvalidCurrentIndex() {
        val existing = listOf(1L, 2L, 3L)
        val incoming = listOf(99L, 100L)
        val result = QueueMutationPlanner.planInsertions(
            existingSongIds = existing,
            incomingSongIds = incoming,
            currentIndex = 999,
            addBehavior = AddBehavior.PLAY_NEXT
        )
        assertEquals(listOf(1L, 2L, 3L, 99L, 100L), result)
    }

}


