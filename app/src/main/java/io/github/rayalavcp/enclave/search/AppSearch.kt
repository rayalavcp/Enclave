package io.github.rayalavcp.enclave.search

import java.text.Normalizer

/**
 * How well an app name matches what was typed. Higher is better; null = no match.
 *
 * - "maps" in "Maps" (name starts with it) beats
 * - "ma" in "Google Maps" (a word starts with it), beats
 * - "gm" for "Google Maps" (first letters of the words), beats
 * - "aps" in "Maps" (anywhere), beats
 * - "gmps" for "Google Maps" (the letters in order).
 * Accents and case are ignored ("cafe" finds "Café").
 */
object AppSearch {
    fun score(label: String, query: String): Int? {
        val q = fold(query).trim()
        if (q.isEmpty()) return null
        val name = fold(label)
        val words = name.split(' ', '-', '_', '.').filter { it.isNotEmpty() }
        return when {
            name == q -> 1000
            name.startsWith(q) -> 900 - name.length
            words.any { it.startsWith(q) } -> 800 - name.length
            q.length >= 2 && words.joinToString("") { it.take(1) }.startsWith(q) -> 700
            name.contains(q) -> 600 - name.indexOf(q)
            q.length >= 3 && isSubsequence(q.replace(" ", ""), name.replace(" ", "")) -> 400
            else -> null
        }
    }

    /** Apps matching [query], best first (then alphabetical). */
    fun <T> rank(items: List<T>, query: String, label: (T) -> String): List<T> =
        items.mapNotNull { item -> score(label(item), query)?.let { item to it } }
            .sortedWith(compareByDescending<Pair<T, Int>> { it.second }.thenBy { label(it.first).lowercase() })
            .map { it.first }

    private fun isSubsequence(q: String, s: String): Boolean {
        var i = 0
        for (c in s) if (i < q.length && c == q[i]) i++
        return i == q.length
    }

    private fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
