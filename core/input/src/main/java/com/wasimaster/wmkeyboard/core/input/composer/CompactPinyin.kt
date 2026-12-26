package com.wasimaster.wmkeyboard.core.input.composer

/**
 * Pure keystroke-to-syllable adapter for the shipped 5/5/4 Compact grid.
 *
 * A private-use character records one ambiguous tap; Latin letters remain
 * exact (popup picks, pasted readings). Thus deletion and prefix consumption
 * still count one UTF-16 character per key, without a mutable side channel.
 * Match the finite syllable inventory, never the Cartesian product of letters.
 */
object CompactPinyin {
    val defaultGroups: List<String> = listOf("qw", "er", "ty", "ui", "op", "as", "df", "gh", "jk", "l", "zx", "cv", "bn", "m")
    val groups = defaultGroups
    val supportedGroups = defaultGroups + listOf("tu", "yi", "lm")
    val GROUPS: List<String> =
        listOf("qw", "er", "ty", "ui", "op", "as", "df", "gh", "jk", "l", "zx", "cv", "bn", "m")

    /** The most letters one key can carry and still be a guess: a T9 key has four. */
    private const val MAX_LETTERS = 8

    /** A key as tapped, then each of its letters as picked, then each as a picked syllable's start. */
    private const val STRIDE = 1 + 2 * MAX_LETTERS

    /** Far more keys than any board has; a key past it is read as its first letter. */
    private const val MAX_GROUPS = 128

    private const val FIRST = '\uE000'
    private val LAST = FIRST + STRIDE * MAX_GROUPS - 1

    /**
     * The letters of every key a buffer can name, in the order they were first
     * met. The shipped keys come first, then each letter alone (a picked
     * syllable can have exact letters in it), and then the keys of a layout the
     * user edited, as they are tapped. Only ever added to while the process
     * runs, and no buffer outlives it, so a number never changes its meaning.
     */
    @Volatile
    private var tapGroups: List<String> = GROUPS.filter { it.length > 1 } + ('a'..'z').map { it.toString() }

    private fun indexOf(letters: String): Int {
        val known = tapGroups.indexOf(letters)
        if (known >= 0) return known
        synchronized(this) {
            val again = tapGroups.indexOf(letters)
            if (again >= 0) return again
            if (tapGroups.size >= MAX_GROUPS) return -1
            tapGroups = tapGroups + letters
            return tapGroups.size - 1
        }
    }

    /**
     * What a press typing [text] adds to the buffer, [letters] being every
     * letter its key stands for, or null for a letter that came from nowhere
     * else. Only a tap is ambiguous, and a tap types its key's first letter: a
     * flick to the other letter, or a letter from the popup, stays itself.
     */
    fun tap(text: String, letters: String?): String {
        val typed = text.singleOrNull()?.lowercaseChar() ?: return text
        val set = letters?.lowercase()?.filter { it in 'a'..'z' }.orEmpty()
        if (set.length !in 2..MAX_LETTERS || set[0] != typed) return text
        val group = indexOf(set)
        return if (group < 0) text else (FIRST + group * STRIDE).toString()
    }

    /** [letters] as taps on the keys of [board], for a spelling that was never pressed key by key. */
    fun taps(letters: String, board: List<String> = GROUPS): String = buildString(letters.length) {
        for (c in letters) {
            val key = board.firstOrNull { c.lowercaseChar() in it }
            append(if (key == null) c.toString() else tap(key.take(1), key))
        }
    }

    private fun isKey(c: Char): Boolean = c in FIRST..LAST

    /** Whether [c] is a press the user has settled the letter of by picking a syllable. */
    fun isPicked(c: Char): Boolean = isKey(c) && (c - FIRST) % STRIDE != 0

    /** Whether [c] is the first press of a picked syllable. */
    fun startsPick(c: Char): Boolean = isKey(c) && (c - FIRST) % STRIDE > MAX_LETTERS

    /** Whether [c] still has more than one letter it could be. */
    fun isOpen(c: Char): Boolean = isKey(c) && (c - FIRST) % STRIDE == 0

    /** Every letter the key behind [c] stands for, whether or not one was picked; empty for a boundary. */
    private fun keyLetters(c: Char): String = when {
        isKey(c) -> tapGroups.getOrElse((c - FIRST) / STRIDE) { "" }
        c in 'a'..'z' -> c.toString()
        c in 'A'..'Z' -> c.lowercaseChar().toString()
        // A thumb that caught the number row (#1107): each digit stands over
        // one half of a key, so it can mean either of that key's letters.
        c in '0'..'9' -> NUMBER_ROW_LETTERS[c - '0'].let { letter -> GROUPS.first { letter in it } }
        else -> ""
    }

    /** What [c] can spell: the letter it was picked as, else every letter of its key. */
    fun letters(c: Char): String {
        val all = keyLetters(c)
        if (!isPicked(c)) return all
        return all.getOrNull(((c - FIRST) % STRIDE - 1) % MAX_LETTERS)?.toString().orEmpty()
    }

    /** [c] settled as [letter], as the [first] of its syllable or not; [c] itself when its key has no such letter. */
    fun picked(c: Char, letter: Char, first: Boolean): Char {
        val all = keyLetters(c)
        val at = all.indexOf(letter)
        val group = if (at < 0) -1 else indexOf(all)
        if (group < 0) return c
        return FIRST + group * STRIDE + 1 + at + if (first) MAX_LETTERS else 0
    }

    /** [c] as it was pressed, before any syllable was picked over it. */
    fun unpicked(c: Char): Char {
        if (!isPicked(c)) return c
        val all = keyLetters(c)
        return if (all.length == 1) all[0] else FIRST + (c - FIRST) / STRIDE * STRIDE
    }

    /**
     * [buffer] as plain letters, each press as the first letter it could be:
     * what shows when nothing reads it, and never a private-use character.
     */
    fun spelled(buffer: String): String = buildString(buffer.length) {
        for (c in buffer) if (isKey(c)) append(letters(c).firstOrNull() ?: continue) else append(c)
    }

    /**
     * Where the picked syllable starting at [from] ends, or [from] when none
     * starts there. A pick whose presses were since edited into or cut short
     * has lost its start or its end, and the caller decides what is left of it.
     */
    fun pickEnd(buffer: String, from: Int): Int {
        if (from >= buffer.length || !isPicked(buffer[from])) return from
        var end = from + 1
        while (end < buffer.length && isPicked(buffer[end]) && !startsPick(buffer[end])) end++
        return end
    }

    /** The letter under each digit of a number row, `0` first, as full pinyin reads a slip onto it. */
    private const val NUMBER_ROW_LETTERS = "pqwertyuio"
    fun key(text: String, letters: String?): String {
        if (text.length != 1 || letters == null) return text
        val group = letters.lowercase()
        val index = supportedGroups.indexOfFirst { it.length==group.length && it.all { c -> c in group } }
        return if (index >= 0 && group.length > 1 && text[0].lowercaseChar() in group) {
            tap(supportedGroups[index].take(1), supportedGroups[index])
        } else {
            text
        }
    }

    /** Convenience for fixtures: the Compact taps spelling a full reading. */
    fun encode(reading: String, activeGroups: List<String> = defaultGroups): String = buildString {
        for (c in reading.lowercase()) {
            val group = activeGroups.firstOrNull { c in it }
            append(key(c.toString(), group))
        }
    }


    /** Safe, readable fallback even before the Chinese pack has loaded. */
    fun literal(buffer: String): String = buffer.map { letters(it).first() }.joinToString("")

    /** Resolve a pair without choosing a letter outside either physical key. */
    fun doubleCode(
        first: Char, second: Char, reading: String, table: DoublePinyin.Table,
        inventory: Set<String>,
    ): String? {
        var fuzzy: String? = null
        for (a in letters(first)) for (b in letters(second)) {
            val code = "$a$b"
            val exact = DoublePinyin.translate(code, table, inventory)
            if (exact == reading) return code
            if (fuzzy == null && exact in inventory &&
                PinyinFuzzy.costed(exact, inventory).any { it.first == reading }
            ) fuzzy = code
        }
        return fuzzy
    }

    data class Edge(val to: Int, val reading: String, val abbreviated: Boolean, val cost: Double = 0.0)

    /** Nodes are original key positions, including apostrophes. */
    fun graph(buffer: String, inventory: Set<String>, jianpin: Boolean): Array<List<Edge>> {
        val out = Array(buffer.length + 1) { mutableListOf<Edge>() }
        val lastKey = buffer.indexOfLast { it != '\'' } + 1
        val starts = IntArray(buffer.length + 1) { it }
        for (i in buffer.indices.reversed()) {
            if (buffer[i] == '\'') starts[i] = starts[i + 1]
        }
        val syllables = inventory.filter { it.isNotEmpty() && it.length <= 6 && it.all { c -> c in 'a'..'z' } }.sorted()
        fun matches(start: Int, spelling: String): Boolean =
            start + spelling.length <= buffer.length && spelling.indices.all { i ->
                spelling[i] in letters(buffer[start + i])
            }
        for (from in buffer.indices) {
            val start = starts[from]
            if (start == buffer.length) continue
            fun add(length: Int, syllable: String, abbreviated: Boolean) {
                var to = start + length
                // A trailing separator belongs to the reading it terminates.
                if (to >= lastKey) to = buffer.length
                out[from].add(Edge(to, syllable, abbreviated))
            }
            for (syllable in syllables) {
                if (matches(start, syllable)) add(syllable.length, syllable, false)
                // An unfinished final syllable still offers its word (niha →
                // nihao), without inventing input or crossing a separator.
                val tail = buffer.length - start
                if (lastKey == buffer.length && tail in (if (jianpin) 2 else 1) until syllable.length &&
                    matches(start, syllable.take(tail))
                ) add(tail, syllable, true)
                if (!jianpin) continue
                if (syllable.length > 1 && matches(start, syllable.take(1))) add(1, syllable, true)
                if (syllable.length > 2 && syllable.take(2) in DIGRAPHS && matches(start, syllable.take(2))) {
                    add(2, syllable, true)
                }
            }
        }
        // Keep all complete splits, but not an abbreviated prefix which
        // strands keys that another split can read (x + i'an). With an invalid
        // tail, retain the longest readable prefix so it can still be committed.
        val reachable = BooleanArray(out.size)
        reachable[0] = true
        for (node in buffer.indices) {
            if (reachable[node]) for (edge in out[node]) reachable[edge.to] = true
        }
        val end = reachable.indexOfLast { it }
        val finishes = BooleanArray(out.size)
        finishes[end] = true
        for (node in end - 1 downTo 0) finishes[node] = out[node].any { finishes[it.to] }
        return Array(out.size) { node -> out[node].filter { finishes[it.to] }.distinct() }
    }

    /** Fixed two-key syllables; no whole-buffer letter combinations. */
    fun doubleGraph(
        buffer: String, table: DoublePinyin.Table, inventory: Set<String>, completeTail: Boolean = false,
    ): Array<List<Edge>> {
        val out = Array(buffer.length + 1) { emptyList<Edge>() }
        val lastKey = buffer.indexOfLast { it != '\'' } + 1
        var from = 0
        while (from < buffer.length) {
            var start = from
            while (start < buffer.length && buffer[start] == '\'') start++
            if (start >= lastKey) break
            if (start + 1 == lastKey) {
                if (completeTail) {
                    out[from] = letters(buffer[start]).flatMap { key ->
                        DoublePinyin.firstKeyReadings(key, table, inventory)
                    }.sortedByDescending { it.second }.distinctBy { it.first }.map { (reading, cost) ->
                        Edge(buffer.length, reading, abbreviated = true, cost = cost)
                    }
                }
                break
            }
            if (buffer[start + 1] == '\'') break
            val edges = mutableListOf<Edge>()
            for (a in letters(buffer[start])) for (b in letters(buffer[start + 1])) {
                val reading = DoublePinyin.translate("$a$b", table, inventory)
                if(reading in inventory) for((variant,cost) in PinyinFuzzy.costed(reading,inventory)) {
                    val prior = if (cost < 0.0) DOUBLE_PINYIN_FUZZY_PRIOR else cost
                    edges.add(Edge(if(start+2>=lastKey) buffer.length else start+2,variant,false,prior))
                }
            }
            out[from] = edges.sortedByDescending { it.cost }.distinctBy { it.to to it.reading }
            from = start + 2
        }
        return out
    }

    internal const val DOUBLE_PINYIN_FUZZY_PRIOR = -3.0
    private val DIGRAPHS = setOf("zh", "ch", "sh")
}
