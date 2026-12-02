package com.example

import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.player.PreviousAction
import com.example.player.QueueManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueManagerTest {

    private fun song(id: String) = Song(
        id = id,
        title = "Track $id",
        artistName = "Artist $id",
        durationMs = 120_000L,
        audioUrl = "https://cdn.sorevia.id/audio/$id.mp3"
    )

    @Test
    fun setQueue_andPlayNext_insertsAfterCurrentWithoutDuplicates() {
        val qm = QueueManager(Random(42))
        val s1 = song("1")
        val s2 = song("2")
        val s3 = song("3")
        val s4 = song("4")

        val snap = qm.setQueue(listOf(s1, s2, s3), startIndex = 0)
        assertEquals("1", snap.currentSong?.id)

        // Play s4 next -> should appear right after s1
        val afterNew = qm.playNext(s4)
        assertEquals(listOf("1", "4", "2", "3"), afterNew.queue.map { it.id })
        assertEquals(0, afterNew.currentIndex)

        // Play existing s3 next -> moves s3 right after s1 without duplicating
        val afterMoveExisting = qm.playNext(s3)
        assertEquals(listOf("1", "3", "4", "2"), afterMoveExisting.queue.map { it.id })
        assertEquals(0, afterMoveExisting.currentIndex)
    }

    @Test
    fun addToQueue_appendsOnlyUniqueTracks() {
        val qm = QueueManager(Random(42))
        qm.setQueue(listOf(song("1"), song("2")), startIndex = 0)

        val (afterAdd, added1) = qm.addToQueue(song("3"))
        assertTrue(added1)
        assertEquals(listOf("1", "2", "3"), afterAdd.queue.map { it.id })

        val (afterDuplicate, added2) = qm.addToQueue(song("2"))
        assertFalse(added2)
        assertEquals(3, afterDuplicate.queue.size)
    }

    @Test
    fun removeFromQueue_shiftsIndexWithoutLosingCurrentTrack() {
        val qm = QueueManager(Random(42))
        qm.setQueue(listOf(song("1"), song("2"), song("3"), song("4")), startIndex = 2)

        // Removing earlier item shifts currentIndex down to keep song("3") active
        val afterRemoveBefore = qm.removeFromQueue(0)
        assertEquals("3", afterRemoveBefore.currentSong?.id)
        assertEquals(1, afterRemoveBefore.currentIndex)

        // Removing upcoming item preserves current song
        val afterRemoveAfter = qm.removeFromQueue(2)
        assertEquals("3", afterRemoveAfter.currentSong?.id)
        assertEquals(listOf("2", "3"), afterRemoveAfter.queue.map { it.id })
    }

    @Test
    fun moveItem_andClearUpcoming_preserveActiveSong() {
        val qm = QueueManager(Random(42))
        qm.setQueue(listOf(song("1"), song("2"), song("3"), song("4")), startIndex = 1)

        val moved = qm.moveItem(fromIndex = 3, toIndex = 0)
        assertEquals("2", moved.currentSong?.id)
        assertEquals(2, moved.currentIndex)
        assertEquals(listOf("4", "1", "2", "3"), moved.queue.map { it.id })

        val cleared = qm.clearUpcoming()
        assertEquals(1, cleared.queue.size)
        assertEquals(0, cleared.currentIndex)
        assertEquals("2", cleared.currentSong?.id)
    }

    @Test
    fun shuffle_playsEverySongOnceBeforeRepeating_andRestoresOriginalOrderWhenDisabled() {
        val qm = QueueManager(Random(7))
        val tracks = (1..5).map { song(it.toString()) }
        qm.setQueue(tracks, startIndex = 0)
        qm.setShuffleEnabled(true)

        val playedIds = mutableListOf(qm.snapshot().currentSong!!.id)
        repeat(4) {
            val nextIdx = qm.nextIndex(RepeatMode.OFF, isAutoTransition = true)
            playedIds.add(qm.snapshot().queue[nextIdx!!].id)
        }

        // All 5 unique songs visited exactly once
        assertEquals(5, playedIds.toSet().size)
        // Repeat OFF ends after cycle completes
        assertNull(qm.nextIndex(RepeatMode.OFF, isAutoTransition = true))

        // Original queue order remained intact
        assertEquals(listOf("1", "2", "3", "4", "5"), qm.snapshot().queue.map { it.id })

        // Toggling shuffle off continues sequentially from current index
        val offSnap = qm.setShuffleEnabled(false)
        assertFalse(offSnap.shuffleEnabled)
        assertEquals(listOf("1", "2", "3", "4", "5"), offSnap.queue.map { it.id })
    }

    @Test
    fun repeatModes_behaveCorrectlyForOffOneAndAll() {
        val qm = QueueManager(Random(11))
        qm.setQueue(listOf(song("1"), song("2")), startIndex = 1)

        // Repeat OFF at end returns null
        assertNull(qm.nextIndex(RepeatMode.OFF, isAutoTransition = true))

        // Repeat ONE keeps same index on auto-transition, advances on manual skip
        assertEquals(1, qm.nextIndex(RepeatMode.ONE, isAutoTransition = true))
        assertEquals(1, qm.snapshot().currentIndex)

        // Repeat ALL wraps back to index 0
        assertEquals(0, qm.nextIndex(RepeatMode.ALL, isAutoTransition = true))
    }

    @Test
    fun previousAction_restartsTrackWhenOver3Seconds_andGoesPreviousWhenUnderOrEqual3Seconds() {
        val qm = QueueManager(Random(1))
        qm.setQueue(listOf(song("1"), song("2"), song("3")), startIndex = 1)

        // > 3000ms restarts current track
        assertEquals(PreviousAction.RestartCurrent, qm.previousAction(positionMs = 3500L, repeatMode = RepeatMode.OFF))
        assertEquals(1, qm.snapshot().currentIndex)

        // <= 3000ms jumps to previous track
        assertEquals(PreviousAction.JumpToIndex(0), qm.previousAction(positionMs = 2500L, repeatMode = RepeatMode.OFF))
        assertEquals(0, qm.snapshot().currentIndex)

        // At index 0 with Repeat ALL wraps to last track
        assertEquals(PreviousAction.JumpToIndex(2), qm.previousAction(positionMs = 1000L, repeatMode = RepeatMode.ALL))
        assertEquals(2, qm.snapshot().currentIndex)
    }
}
