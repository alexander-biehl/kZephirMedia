package com.alexbiehl.kzephirmedia.playback

enum class AddBehavior {
    APPEND,
    PLAY_NEXT
}

object QueueMutationPlanner {
    fun planInsertions(
        existingSongIds: List<Long>,
        incomingSongIds: List<Long>,
        currentIndex: Int,
        addBehavior: AddBehavior
    ): List<Long> {
        if (incomingSongIds.isEmpty()) return existingSongIds

        return when (addBehavior) {
            AddBehavior.APPEND -> existingSongIds + incomingSongIds
            AddBehavior.PLAY_NEXT -> {
                val safeIndex = currentIndex.coerceAtLeast(-1).coerceAtMost(existingSongIds.lastIndex)
                val splitIndex = (safeIndex + 1).coerceAtMost(existingSongIds.size)
                existingSongIds.subList(0, splitIndex) + incomingSongIds + existingSongIds.subList(splitIndex, existingSongIds.size)
            }
        }
    }
}

