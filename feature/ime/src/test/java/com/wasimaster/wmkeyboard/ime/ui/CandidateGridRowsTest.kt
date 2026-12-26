package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CandidateGridRowsTest {
    @Test
    fun `double pinyin preserves single syllable leaders ahead of expansions`() {
        val rows = packPinyinGridRows(listOf("切", "且", "企鹅"), listOf(80, 80, 95), 100, 3, doublePinyin = true)
        assertEquals(listOf(0, 1, 2), rows.flatten().map { it.first })
    }


    @Test
    fun `singles follow all phrases in stable order when rows have no gaps`() {
        val words = listOf("甲", "中国", "𠮷", "人民", "乙", "中华")
        val rows = packPinyinGridRows(words, List(words.size) { 90 }, 100, 3)
        assertEquals(listOf(1, 3, 5, 0, 2, 4), rows.flatten().map { it.first })
    }

    @Test
    fun `one cell takes the first fitting phrase before a higher ranked single`() {
        val words = listOf("中国人", "甲", "共和国", "人民", "中华", "乙")
        val rows = packPinyinGridRows(words, listOf(180, 60, 200, 100, 90, 60), 100, 3)
        assertEquals(listOf(0 to 2, 3 to 1), rows.first())
        assertEquals(listOf(0, 3, 2, 4, 1, 5), rows.flatten().map { it.first })
    }

    @Test
    fun `one spare cell takes the first fitting Han character even with two rows`() {
        val words = listOf("中国", "中国人", "甲")
        val rows = packPinyinGridRows(words, listOf(180, 180, 90), 100, 3)
        assertEquals(listOf(listOf(0 to 2, 2 to 1), listOf(1 to 2)), rows)
    }

    @Test
    fun `fill consecutive holes without promoting emoji or oversized singles`() {
        val words = listOf("中国", "人民", "共和国", "😀", "甲", "𠮷", "乙")
        val rows = packPinyinGridRows(words, listOf(180, 180, 180, 80, 160, 90, 90), 100, 3)
        assertEquals(listOf(0, 5, 1, 6, 2, 3, 4), rows.flatten().map { it.first })
    }

    @Test
    fun `retain wrapping when no fitting single remains`() {
        val words = listOf("中国", "人民", "甲")
        val widths = listOf(180, 180, 160)
        assertEquals(packAdaptiveGridRows(widths, 100, 3, fillWrappedRows = true),
            packPinyinGridRows(words, widths, 100, 3))
    }

    @Test
    fun `full rows keep long candidates ahead of singles`() {
        for (columns in 3..6) {
            val words = List(75) { "长候选$it" } + List(25) { (0x4e00 + it).toChar().toString() }
            val widths = List(75) { 600 } + List(25) { 90 }
            val rows = packPinyinGridRows(words, widths, 100, columns)
            assertEquals(words.indices.toList(), rows.flatten().map { it.first })
        }
    }

    @Test
    fun `a gap can hold a shorter phrase followed by a single`() {
        val words = listOf("长候选词", "下一个长词", "短词", "甲", "乙")
        val rows = packPinyinGridRows(words, listOf(350, 350, 180, 90, 90), 100, 7)
        assertEquals(listOf(listOf(0 to 4, 2 to 2, 3 to 1), listOf(1 to 4, 4 to 1)), rows)
    }

    @Test
    fun `single and two-char words pack into uniform 1-cell columns`() {
        val rows = packAdaptiveGridRows(
            widthsPx = listOf(100, 140, 150, 120, 145),
            cellPx = 156,
            columns = 4,
            fillWrappedRows = true,
        )
        assertEquals(2, rows.size)
        assertEquals(listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), rows[0])
        assertEquals(listOf(4 to 1), rows[1])
    }

    @Test
    fun `wrapped rows distribute leftover cells while last row keeps natural spans`() {
        val rows = packAdaptiveGridRows(
            widthsPx = listOf(140, 140, 140, 260, 140),
            cellPx = 156,
            columns = 4,
            fillWrappedRows = true,
        )
        assertEquals(2, rows.size)
        // First 3 items (1+1+1 = 3) wrapped before the 2-cell item, so item 0 gets the spare cell.
        assertEquals(listOf(0 to 2, 1 to 1, 2 to 1), rows[0])
        assertEquals(listOf(3 to 2, 4 to 1), rows[1])
    }

    @Test
    fun `non-filled mode leaves wrapped row spans untouched`() {
        val rows = packAdaptiveGridRows(
            widthsPx = listOf(140, 140, 140, 260),
            cellPx = 156,
            columns = 4,
            fillWrappedRows = false,
        )
        assertEquals(2, rows.size)
        assertEquals(listOf(0 to 1, 1 to 1, 2 to 1), rows[0])
        assertEquals(listOf(3 to 2), rows[1])
    }
}
