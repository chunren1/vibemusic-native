package com.cyk666.vibemusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueuePlacementTest {

    private fun song(id: String, platform: String = "netease") =
        Song(id, "n$id", "a$id", "al", "", 180, platform)

    @Test
    fun searchTapDefault_replacesQueueWithSearchListAndIndex() {
        val oldQueue = listOf(song("old1"), song("old2"))
        val results = listOf(song("r1"), song("r2"), song("r3"))
        val placed = placeSearchTap(oldQueue, 1, results[2], results, 2, singleOnly = false)
        assertEquals(results, placed.queue)
        assertEquals(2, placed.index)
    }

    @Test
    fun searchTapSingleOnly_keepsQueueAndInsertsAfterCurrent() {
        val oldQueue = listOf(song("old1"), song("old2"))
        val results = listOf(song("r1"), song("r2"))
        val placed = placeSearchTap(oldQueue, 0, results[1], results, 1, singleOnly = true)
        assertEquals(listOf(song("old1"), song("r2"), song("old2")), placed.queue)
        assertEquals(1, placed.index)
    }

    @Test
    fun searchTapSingleOnly_allowsDuplicateInsert() {
        val oldQueue = listOf(song("a"), song("b"))
        val placed = placeSearchTap(oldQueue, 0, song("a"), listOf(song("a")), 0, singleOnly = true)
        assertEquals(listOf(song("a"), song("a"), song("b")), placed.queue)
        assertEquals(1, placed.index)
    }

    @Test
    fun searchTapDefault_missingListFallsBackToSingleAppend() {
        val oldQueue = listOf(song("old1"))
        val placed = placeSearchTap(oldQueue, 0, song("x"), null, null, singleOnly = false)
        assertEquals(listOf(song("old1"), song("x")), placed.queue)
        assertEquals(1, placed.index)
    }

    @Test
    fun searchTapOutOfRangeIndexFallsBackToSingleAppend() {
        val oldQueue = listOf(song("old1"))
        val results = listOf(song("r1"))
        val placed = placeSearchTap(oldQueue, 0, song("x"), results, 9, singleOnly = false)
        assertEquals(listOf(song("old1"), song("x")), placed.queue)
    }

    @Test
    fun playNext_insertsRightAfterCurrent() {
        val queue = listOf(song("1"), song("2"), song("3"))
        val placed = insertPlayNext(queue, 0, song("x"))
        assertEquals(listOf(song("1"), song("x"), song("2"), song("3")), placed.queue)
        assertEquals(1, placed.index)
    }

    @Test
    fun playNext_atTailAppends() {
        val queue = listOf(song("1"), song("2"))
        val placed = insertPlayNext(queue, 1, song("x"))
        assertEquals(listOf(song("1"), song("2"), song("x")), placed.queue)
        assertEquals(2, placed.index)
    }

    @Test
    fun playNext_allowsDuplicateTrack() {
        val queue = listOf(song("a"), song("b"))
        val placed = insertPlayNext(queue, 0, song("a"))
        assertEquals(listOf(song("a"), song("a"), song("b")), placed.queue)
        assertEquals(1, placed.index)
    }

    @Test
    fun playNext_emptyQueueBecomesSingleItem() {
        val placed = insertPlayNext(emptyList(), 0, song("x"))
        assertEquals(listOf(song("x")), placed.queue)
        assertEquals(0, placed.index)
    }

    @Test
    fun playNext_outOfRangeCurrentClampsToTail() {
        val queue = listOf(song("1"), song("2"))
        val placed = insertPlayNext(queue, 99, song("x"))
        assertEquals(listOf(song("1"), song("2"), song("x")), placed.queue)
        assertTrue(placed.queue.containsAll(queue))
    }
}
