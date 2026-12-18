package com.cleansweep.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewOrderTest {

    private fun file(
        path: String,
        size: Long,
        modifiedAt: Long,
        section: Section = Section.ROOT
    ) = MediaFile(path, size, modifiedAt, section)

    @Test
    fun parseDefaultsToOldestForAbsentOrUnknownValues() {
        assertEquals(ReviewOrder.OLDEST, ReviewOrder.parse(null))
        assertEquals(ReviewOrder.OLDEST, ReviewOrder.parse("NOPE"))
        assertEquals(ReviewOrder.LARGEST, ReviewOrder.parse("LARGEST"))
    }

    @Test
    fun filterNullKeepsEverySectionAndSectionKeepsOnlyItsOwn() {
        val all = listOf(
            file("/m/a", 10, 1, Section.ROOT),
            file("/m/b", 20, 2, Section.SENT),
            file("/m/c", 30, 3, Section.PRIVATE)
        )

        assertEquals(all, DeckOrder.filter(all, null))
        assertEquals(listOf(all[1]), DeckOrder.filter(all, Section.SENT))
        assertEquals(listOf(all[2]), DeckOrder.filter(all, Section.PRIVATE))
        assertEquals(emptyList<MediaFile>(), DeckOrder.filter(all, null).filter { false })
    }

    @Test
    fun oldestSortsByModifiedTimeThenPath() {
        val files = listOf(
            file("/m/z", 99, 20),
            file("/m/b", 99, 10),
            file("/m/a", 1, 10),
            file("/m/c", 5, 30)
        )

        assertEquals(
            listOf("/m/a", "/m/b", "/m/z", "/m/c"),
            DeckOrder.sort(files, ReviewOrder.OLDEST).map { it.path }
        )
    }

    @Test
    fun largestSortsBySizeThenOldestThenPath() {
        val files = listOf(
            file("/m/small", 5, 1),
            file("/m/big-new", 50, 20),
            file("/m/big-old-b", 50, 10),
            file("/m/big-old-a", 50, 10)
        )

        assertEquals(
            listOf("/m/big-old-a", "/m/big-old-b", "/m/big-new", "/m/small"),
            DeckOrder.sort(files, ReviewOrder.LARGEST).map { it.path }
        )
    }
}
