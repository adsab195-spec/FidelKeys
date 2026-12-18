package app.fidelkeys.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KaomojiIndexTest {
    private val small = KaomojiIndex(listOf(
        "🤷 Meh\t¯\\_(ツ)_/¯\tshrug idk",
        "🤷 Meh\t(・・?)\tconfused idk",
        "😢 Sad\t(T_T)\tcry sad",
        "broken line without tabs",
    ))

    private fun real(): KaomojiIndex? =
        listOf("../app/src/main/assets/dict/kaomoji.tsv", "app/src/main/assets/dict/kaomoji.tsv").map(::File).firstOrNull { it.exists() }
            ?.let { KaomojiIndex(it.readLines(Charsets.UTF_8)) }

    @Test fun categoriesKeepFileOrderAndItems() {
        assertEquals(listOf("🤷 Meh", "😢 Sad"), small.categories)
        assertEquals(listOf("¯\\_(ツ)_/¯", "(・・?)"), small.inCategory("🤷 Meh"))
        assertEquals(3, small.size)
    }

    @Test fun searchByExactKeyword() {
        assertEquals(listOf("¯\\_(ツ)_/¯"), small.search("shrug", 3))
        assertEquals(listOf("¯\\_(ツ)_/¯", "(・・?)"), small.search("IDK", 3))
        assertEquals(listOf("¯\\_(ツ)_/¯"), small.search("idk", 1))
        assertTrue(small.search("shr", 3).isEmpty())    // whole keywords only
        assertTrue(small.search("s", 3).isEmpty())
    }

    @Test fun recognisesKaomoji() {
        assertTrue(small.isKaomoji("(T_T)"))
        assertFalse(small.isKaomoji("cry"))
    }

    @Test fun shippedDataIsWellFormed() {
        val k = real() ?: return
        assertTrue(k.size >= 150, "expected a decent kaomoji set, got ${k.size}")
        assertTrue(k.categories.size >= 8)
        assertTrue(k.search("shrug", 3).any { it.contains("ツ") })
        for (c in k.categories) assertTrue(k.inCategory(c).size >= 10, c)
        // the row layout of the panel needs every face to be a single line
        for (c in k.categories) for (t in k.inCategory(c)) assertFalse(t.contains('\n'), t)
    }
}
