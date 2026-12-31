package com.devakhi.app.missions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingTextTest {
    @Test
    fun `arabic letters, half-spaces, spaces and punctuation do not matter`() {
        assertTrue(TypingText.matches("یکی می\u200Cره، بیا", "\u064A\u0643\u064A  می ره بیا "))
        assertTrue(TypingText.matches("آدم بیدار", "ادم بیدار!"))
        assertFalse(TypingText.matches("من بیدارم", "من بیدار"))
        assertEquals("", TypingText.normalise(" \u200C ، "))
    }

    @Test
    fun `a half-space may be left out, a space may not`() {
        val target = "نمی\u200Cکنه دیگه"
        for (typed in listOf("نمیکنه دیگه", "نمی کنه دیگه", "نمی\u200Cکنه دیگه")) {
            assertTrue(typed, TypingText.matches(target, typed))
        }
        assertFalse(TypingText.hasMistake(target, "نمیک"))
        assertEquals("نمی\u200Cک".length, TypingText.matchedLength(target, "نمیک"))
        assertFalse(TypingText.matches(target, "نمیکنهدیگه"))
        assertTrue(TypingText.hasMistake(target, "نمیکنهد"))
    }

    @Test
    fun `the matched part is measured in the original text`() {
        val target = "خوبه، پاشو"
        assertEquals(0, TypingText.matchedLength(target, ""))
        assertEquals("خوبه".length, TypingText.matchedLength(target, "خوبه"))
        assertEquals("خوبه، پا".length, TypingText.matchedLength(target, "خوبه پا"))
        assertEquals("خوبه، پا".length, TypingText.matchedLength(target, "خوبه پاک"))
        assertEquals(target.length, TypingText.matchedLength(target, "خوبه پاشو"))
    }

    @Test
    fun `mistakes are seen at once`() {
        assertFalse(TypingText.hasMistake("من بیدارم", ""))
        assertFalse(TypingText.hasMistake("من بیدارم", "من بی"))
        assertTrue(TypingText.hasMistake("من بیدارم", "من خو"))
        assertTrue(TypingText.hasMistake("من بیدارم", "من بیدارم ها"))
    }

    @Test
    fun `words may be inserted, sentences may not`() {
        for (sentence in TypingText.sentences) {
            assertTrue(sentence, TypingText.isPaste(sentence, "", sentence))
            assertTrue(sentence, TypingText.isPaste(sentence, "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxx", sentence))
            var typed = ""
            for (word in sentence.split(' ')) {
                val next = "$typed$word "
                assertFalse(sentence, TypingText.isPaste(sentence, typed, next))
                typed = next
            }
            assertTrue(sentence, TypingText.matches(sentence, typed))
            assertFalse(sentence, TypingText.isPaste(sentence, sentence, ""))
        }
    }

    @Test
    fun `sentences are varied and clean`() {
        assertTrue(TypingText.sentences.size >= 30)
        assertEquals(TypingText.sentences.size, TypingText.sentences.map(TypingText::normalise).distinct().size)
        val foreign = Regex("[\u064A\u0643\u0649\u0629\u064B-\u065F]")
        assertTrue(TypingText.sentences.none(foreign::containsMatchIn))
    }
}
