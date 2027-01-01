package com.ember.reader.core.repository

import java.text.Normalizer

/**
 * Whether a book on the device and one on Grimmory are the same book, strictly enough to link
 * them without asking: the titles are equal once case, accents, punctuation and spacing are
 * set aside, and the device's author is one of Grimmory's. A book without an author on either
 * side never matches this way; Relink to Server is still there for it.
 *
 * Grimmory's API has no file hashes, so this goes by metadata. A looser match (one title
 * containing the other) would link "Dune" to "Dune Messiah".
 */
internal fun isSameBook(
    localTitle: String,
    localAuthor: String?,
    remoteTitle: String,
    remoteAuthors: List<String>,
): Boolean {
    val title = normalizeForMatch(localTitle)
    if (title.isEmpty() || title != normalizeForMatch(remoteTitle)) return false
    val author = localAuthor?.let(::normalizeForMatch)?.takeIf { it.isNotEmpty() } ?: return false
    return remoteAuthors.any { normalizeForMatch(it) == author || sameNameReversed(it, localAuthor) }
}

/** "Torgersen, Brad R." against "Brad R. Torgersen". */
private fun sameNameReversed(remote: String, local: String): Boolean {
    val parts = remote.split(',', limit = 2)
    if (parts.size != 2) return false
    return normalizeForMatch("${parts[1]} ${parts[0]}") == normalizeForMatch(local)
}

internal fun normalizeForMatch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
