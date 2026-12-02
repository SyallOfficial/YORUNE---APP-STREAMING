package com.example.player

import com.example.data.model.RepeatMode
import com.example.data.model.Song
import kotlin.random.Random

sealed class PreviousAction {
    data object RestartCurrent : PreviousAction()
    data class JumpToIndex(val index: Int) : PreviousAction()
}

data class QueueSnapshot(
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val orderedUpNext: List<Song> = emptyList()
) {
    val currentSong: Song? get() = queue.getOrNull(currentIndex)
}

/**
 * Pure, deterministic music queue & playback mode engine.
 * Preserves original playlist order when Shuffle is toggled and guarantees
 * every track plays once per shuffle cycle before repeating.
 */
class QueueManager(private val random: Random = Random.Default) {

    private var originalQueue: MutableList<Song> = mutableListOf()
    private var currentIndex: Int = -1
    private var shuffleEnabled: Boolean = false
    private var shuffledIndices: MutableList<Int> = mutableListOf()
    private var shuffleCursor: Int = -1

    fun snapshot(): QueueSnapshot {
        val upNext = if (currentIndex !in originalQueue.indices) {
            emptyList()
        } else if (shuffleEnabled && shuffleCursor in shuffledIndices.indices) {
            shuffledIndices.drop(shuffleCursor + 1).mapNotNull { originalQueue.getOrNull(it) }
        } else {
            originalQueue.drop(currentIndex + 1)
        }
        return QueueSnapshot(
            queue = originalQueue.toList(),
            currentIndex = currentIndex,
            shuffleEnabled = shuffleEnabled,
            orderedUpNext = upNext
        )
    }

    fun setQueue(songs: List<Song>, startIndex: Int = 0): QueueSnapshot {
        originalQueue = songs.distinctBy { it.id }.toMutableList()
        currentIndex = if (originalQueue.isEmpty()) -1 else startIndex.coerceIn(0, originalQueue.lastIndex)
        if (shuffleEnabled) {
            rebuildShuffleCycle(anchorIndex = currentIndex)
        } else {
            shuffledIndices.clear()
            shuffleCursor = -1
        }
        return snapshot()
    }

    fun setShuffleEnabled(enabled: Boolean): QueueSnapshot {
        if (shuffleEnabled == enabled) return snapshot()
        shuffleEnabled = enabled
        if (enabled && originalQueue.isNotEmpty() && currentIndex in originalQueue.indices) {
            rebuildShuffleCycle(anchorIndex = currentIndex)
        } else {
            shuffledIndices.clear()
            shuffleCursor = -1
        }
        return snapshot()
    }

    fun setCurrentIndex(index: Int): QueueSnapshot {
        if (index !in originalQueue.indices) return snapshot()
        currentIndex = index
        if (shuffleEnabled) {
            val foundPos = shuffledIndices.indexOf(index)
            if (foundPos >= 0) {
                shuffleCursor = foundPos
            } else {
                rebuildShuffleCycle(anchorIndex = index)
            }
        }
        return snapshot()
    }

    fun playNext(song: Song): QueueSnapshot {
        if (originalQueue.isEmpty() || currentIndex !in originalQueue.indices) {
            return setQueue(listOf(song), 0)
        }
        if (originalQueue[currentIndex].id == song.id) return snapshot()

        val existingIdx = originalQueue.indexOfFirst { it.id == song.id }
        if (existingIdx >= 0) {
            originalQueue.removeAt(existingIdx)
            if (existingIdx < currentIndex) currentIndex -= 1
        }
        val insertIdx = (currentIndex + 1).coerceAtMost(originalQueue.size)
        originalQueue.add(insertIdx, song)

        if (shuffleEnabled) {
            rebuildShuffleCyclePreservingNext(nextSongId = song.id)
        }
        return snapshot()
    }

    fun addToQueue(song: Song): Pair<QueueSnapshot, Boolean> {
        if (originalQueue.isEmpty() || currentIndex !in originalQueue.indices) {
            return setQueue(listOf(song), 0) to true
        }
        if (originalQueue.any { it.id == song.id }) {
            return snapshot() to false
        }
        originalQueue.add(song)
        if (shuffleEnabled) {
            shuffledIndices.add(originalQueue.lastIndex)
        }
        return snapshot() to true
    }

    fun removeFromQueue(index: Int): QueueSnapshot {
        if (index !in originalQueue.indices) return snapshot()
        originalQueue.removeAt(index)
        if (originalQueue.isEmpty()) {
            currentIndex = -1
            shuffledIndices.clear()
            shuffleCursor = -1
            return snapshot()
        }
        when {
            index < currentIndex -> currentIndex -= 1
            index == currentIndex -> currentIndex = currentIndex.coerceAtMost(originalQueue.lastIndex)
        }
        if (shuffleEnabled) {
            rebuildShuffleCycle(anchorIndex = currentIndex)
        }
        return snapshot()
    }

    fun moveItem(fromIndex: Int, toIndex: Int): QueueSnapshot {
        if (fromIndex !in originalQueue.indices || toIndex !in originalQueue.indices || fromIndex == toIndex) {
            return snapshot()
        }
        val activeId = originalQueue.getOrNull(currentIndex)?.id
        val item = originalQueue.removeAt(fromIndex)
        originalQueue.add(toIndex, item)
        if (activeId != null) {
            currentIndex = originalQueue.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        }
        if (shuffleEnabled) {
            rebuildShuffleCycle(anchorIndex = currentIndex)
        }
        return snapshot()
    }

    fun clearUpcoming(): QueueSnapshot {
        val current = originalQueue.getOrNull(currentIndex) ?: return clearAll()
        originalQueue = mutableListOf(current)
        currentIndex = 0
        if (shuffleEnabled) {
            shuffledIndices = mutableListOf(0)
            shuffleCursor = 0
        }
        return snapshot()
    }

    fun clearAll(): QueueSnapshot {
        originalQueue.clear()
        currentIndex = -1
        shuffledIndices.clear()
        shuffleCursor = -1
        return snapshot()
    }

    fun nextIndex(repeatMode: RepeatMode, isAutoTransition: Boolean): Int? {
        if (originalQueue.isEmpty() || currentIndex !in originalQueue.indices) return null
        if (repeatMode == RepeatMode.ONE && isAutoTransition) {
            return currentIndex
        }
        if (shuffleEnabled) {
            if (shuffledIndices.size != originalQueue.size) {
                rebuildShuffleCycle(anchorIndex = currentIndex)
            }
            if (shuffleCursor + 1 < shuffledIndices.size) {
                shuffleCursor += 1
                currentIndex = shuffledIndices[shuffleCursor]
                return currentIndex
            }
            return if (repeatMode == RepeatMode.ALL) {
                val lastIdx = currentIndex
                val pool = originalQueue.indices.toMutableList()
                pool.shuffle(random)
                if (pool.size > 1 && pool.first() == lastIdx) {
                    val swapWith = 1 + random.nextInt(pool.size - 1)
                    val tmp = pool[0]
                    pool[0] = pool[swapWith]
                    pool[swapWith] = tmp
                }
                shuffledIndices = pool
                shuffleCursor = 0
                currentIndex = shuffledIndices[0]
                currentIndex
            } else {
                null
            }
        } else {
            return if (currentIndex + 1 < originalQueue.size) {
                currentIndex += 1
                currentIndex
            } else if (repeatMode == RepeatMode.ALL) {
                currentIndex = 0
                currentIndex
            } else {
                null
            }
        }
    }

    fun previousAction(positionMs: Long, repeatMode: RepeatMode): PreviousAction {
        if (originalQueue.isEmpty() || currentIndex !in originalQueue.indices) {
            return PreviousAction.RestartCurrent
        }
        if (positionMs > 3000L) {
            return PreviousAction.RestartCurrent
        }
        return if (shuffleEnabled) {
            if (shuffleCursor > 0) {
                shuffleCursor -= 1
                currentIndex = shuffledIndices[shuffleCursor]
                PreviousAction.JumpToIndex(currentIndex)
            } else if (repeatMode == RepeatMode.ALL && shuffledIndices.isNotEmpty()) {
                shuffleCursor = shuffledIndices.lastIndex
                currentIndex = shuffledIndices[shuffleCursor]
                PreviousAction.JumpToIndex(currentIndex)
            } else {
                PreviousAction.RestartCurrent
            }
        } else {
            if (currentIndex > 0) {
                currentIndex -= 1
                PreviousAction.JumpToIndex(currentIndex)
            } else if (repeatMode == RepeatMode.ALL && originalQueue.isNotEmpty()) {
                currentIndex = originalQueue.lastIndex
                PreviousAction.JumpToIndex(currentIndex)
            } else {
                PreviousAction.RestartCurrent
            }
        }
    }

    private fun rebuildShuffleCycle(anchorIndex: Int) {
        if (originalQueue.isEmpty() || anchorIndex !in originalQueue.indices) {
            shuffledIndices.clear()
            shuffleCursor = -1
            return
        }
        val remaining = originalQueue.indices.filter { it != anchorIndex }.toMutableList()
        remaining.shuffle(random)
        shuffledIndices = (listOf(anchorIndex) + remaining).toMutableList()
        shuffleCursor = 0
    }

    private fun rebuildShuffleCyclePreservingNext(nextSongId: String) {
        val nextIdx = originalQueue.indexOfFirst { it.id == nextSongId }
        if (nextIdx < 0 || currentIndex !in originalQueue.indices) {
            rebuildShuffleCycle(currentIndex)
            return
        }
        val remaining = originalQueue.indices
            .filter { it != currentIndex && it != nextIdx }
            .toMutableList()
        remaining.shuffle(random)
        shuffledIndices = (listOf(currentIndex, nextIdx) + remaining).toMutableList()
        shuffleCursor = 0
    }
}
