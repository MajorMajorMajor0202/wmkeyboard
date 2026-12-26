package com.wasimaster.wmkeyboard.ime.ui

/** Change only the expanded grid. Taps and adjustments need the engine's original indices. */
internal fun packPinyinGridRows(
    candidates: List<String>,
    widths: List<Int>,
    cellPx: Int,
    columns: Int,
    doublePinyin: Boolean = false,
): List<List<Pair<Int, Int>>> {
    if (columns <= 0 || cellPx <= 0) return emptyList()
    val spans = widths.map { candidateGridSpan(it, cellPx, columns) }
    // Double Pinyin already ranks by consumed syllables, including one-syllable input.
    val order = if (doublePinyin) candidates.indices.toMutableList() else candidates.indices.sortedBy { index ->
        val word = candidates[index]
        word.codePointCount(0, word.length) == 1 && Character.isIdeographic(word.codePointAt(0))
    }.toMutableList()
    // A short phrase may fit even in one cell. Try it before reaching the singles.
    var free = columns
    for (position in order.indices) {
        if (free == 0) free = columns
        if (spans[order[position]] > free) {
            val filler = (position + 1 until order.size).firstOrNull { next ->
                val index = order[next]
                val word = candidates[index]
                spans[index] <= free && word.isNotEmpty() && word.codePoints().allMatch(Character::isIdeographic)
            }
            if (filler == null) {
                free = columns
            } else {
                order.add(position, order.removeAt(filler))
            }
        }
        free -= spans[order[position]]
    }
    return packAdaptiveGridRows(order.map { widths[it] }, cellPx, columns, fillWrappedRows = true)
        .map { row -> row.map { (position, span) -> order[position] to span } }
}
