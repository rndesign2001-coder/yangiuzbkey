package uz.yangiuzbkey.keyboard.ime

import uz.yangiuzbkey.keyboard.util.TextOps

/** Finds emoji by Uzbek or English keywords (assets/emoji_names.txt: "emoji<TAB>word word …"). */
class EmojiSearch(lines: Sequence<String>) {
    private class Entry(val emoji: String, val words: List<String>)

    private val entries: List<Entry> = lines.mapNotNull { l ->
        val tab = l.indexOf('\t')
        if (tab <= 0) null else Entry(l.substring(0, tab), l.substring(tab + 1).split(' ').filter { it.isNotEmpty() })
    }.toList()

    /** Every query word must start some keyword; exact and earlier keywords rank first. */
    fun find(query: String, max: Int = 40, usable: (String) -> Boolean = { true }): List<String> {
        val q = TextOps.searchKey(query).split(' ').filter { it.isNotEmpty() }
        if (q.isEmpty()) return emptyList()
        val hits = ArrayList<Pair<String, Int>>()
        for (e in entries) {
            var score = 0
            var ok = true
            for (w in q) {
                var best = Int.MAX_VALUE
                e.words.forEachIndexed { i, k ->
                    if (k.startsWith(w)) best = minOf(best, minOf(i, 20) + if (k == w) 0 else 30)
                }
                if (best == Int.MAX_VALUE) { ok = false; break }
                score += best
            }
            if (ok && usable(e.emoji)) hits += e.emoji to score
        }
        return hits.sortedBy { it.second }.take(max).map { it.first }
    }
}
