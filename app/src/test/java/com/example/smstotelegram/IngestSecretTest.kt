package com.example.smstotelegram

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * السر المكتوب في الإعدادات لازم يغلب دايمًا؛ سر البناء احتياطي بس.
 * ده اللي يخلي المستخدم قادر يكتب السر اللي على السيرفر مهما كان مصدره.
 */
class IngestSecretTest {

    @Test
    fun savedSecretWinsOverBuiltIn() {
        assertEquals("user-secret", IngestSecret.resolve("user-secret", "built-secret"))
    }

    @Test
    fun savedSecretIsTrimmed() {
        assertEquals("user-secret", IngestSecret.resolve("  user-secret  ", "built-secret"))
    }

    @Test
    fun savedSecretIsKeptEvenWhenItDiffersFromBuiltIn() {
        // قبل كده كان بيتمسح لو مختلف عن BuildConfig، فالمستخدم ما كانش يقدر يصلّح بنفسه
        assertEquals("old-server-secret", IngestSecret.resolve("old-server-secret", "new-built-secret"))
    }

    @Test
    fun builtInIsUsedWhenFieldIsEmpty() {
        assertEquals("built-secret", IngestSecret.resolve("", "built-secret"))
        assertEquals("built-secret", IngestSecret.resolve("   ", "built-secret"))
    }

    @Test
    fun emptyWhenNothingIsSet() {
        assertEquals("", IngestSecret.resolve("", ""))
        assertEquals("", IngestSecret.resolve("  ", "  "))
    }
}
