package com.quillshelf.reader.data.update

object SemanticVersionComparator {

    fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
    }

    fun isNewerVersion(currentVersion: String, candidateTag: String): Boolean {
        val currentParts = parseParts(currentVersion)
        val candidateParts = parseParts(candidateTag)
        val maxLen = maxOf(currentParts.size, candidateParts.size)

        for (i in 0 until maxLen) {
            val cur = currentParts.getOrElse(i) { 0 }
            val cand = candidateParts.getOrElse(i) { 0 }
            if (cand > cur) return true
            if (cand < cur) return false
        }
        return false
    }

    private fun parseParts(raw: String): List<Int> {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split('.').map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
