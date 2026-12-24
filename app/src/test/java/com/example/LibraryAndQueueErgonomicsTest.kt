package com.example

import com.example.ui.library.buildAlphabetIndex
import com.example.ui.library.sectionBucketFor
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryAndQueueErgonomicsTest {

    @Test
    fun sectionBucketFor_groupsDigitsSymbolsAsciiAndBengali() {
        assertEquals("#", sectionBucketFor(""))
        assertEquals("#", sectionBucketFor("   "))
        assertEquals("#", sectionBucketFor("42 Nights"))
        assertEquals("#", sectionBucketFor("(Bonus) Track"))
        assertEquals("A", sectionBucketFor("aurora"))
        assertEquals("Z", sectionBucketFor("  Zenith"))
        assertEquals("গ", sectionBucketFor("গান"))
    }

    @Test
    fun buildAlphabetIndex_preservesFirstIndexAndAppliesOffset() {
        val labels = listOf("100 Miles", "Alpha", "amber", "Beta", "delta")
        val index = buildAlphabetIndex(labels, itemIndexOffset = 1)
        assertEquals(listOf("#", "A", "B", "D"), index.sections)
        assertEquals(1, index.sectionToItemIndex["#"])
        assertEquals(2, index.sectionToItemIndex["A"])
        assertEquals(4, index.sectionToItemIndex["B"])
        assertEquals(5, index.sectionToItemIndex["D"])
    }

    @Test
    fun buildAlphabetIndex_emptyListReturnsEmptyData() {
        val index = buildAlphabetIndex(emptyList(), itemIndexOffset = 1)
        assertEquals(emptyList<String>(), index.sections)
        assertEquals(emptyMap<String, Int>(), index.sectionToItemIndex)
    }
}
