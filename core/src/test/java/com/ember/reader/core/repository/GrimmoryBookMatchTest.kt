package com.ember.reader.core.repository

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GrimmoryBookMatchTest {

    @Test
    fun `same title and author match whatever the case, accents and punctuation`() {
        assertTrue(isSameBook("The Chaplain's War", "Brad R. Torgersen", "the chaplain’s war", listOf("Brad R Torgersen")))
        assertTrue(isSameBook("Les Misérables", "Victor Hugo", "Les Miserables", listOf("Victor Hugo")))
    }

    @Test
    fun `an author written surname first matches`() {
        assertTrue(isSameBook("Footfall", "Larry Niven", "Footfall", listOf("Niven, Larry", "Jerry Pournelle")))
    }

    @Test
    fun `a title that only contains the other does not match`() {
        assertFalse(isSameBook("Dune", "Frank Herbert", "Dune Messiah", listOf("Frank Herbert")))
    }

    @Test
    fun `a different author does not match`() {
        assertFalse(isSameBook("Oathbringer", "Brandon Sanderson", "Oathbringer", listOf("Someone Else")))
    }

    @Test
    fun `a book without an author never matches on its own`() {
        assertFalse(isSameBook("Oathbringer", null, "Oathbringer", listOf("Brandon Sanderson")))
        assertFalse(isSameBook("Oathbringer", "Brandon Sanderson", "Oathbringer", emptyList()))
    }
}
