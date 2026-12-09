package com.example.smstotelegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {

    @Test
    fun readsArabicAmountTransactionAndSender() {
        val body = "تم استلام مبلغ 150.00 جنيه من رقم 01012345678. رقم العملية: 998877"
        assertEquals(150.0, SmsParser.findAmount(body)!!, 0.001)
        assertEquals("998877", SmsParser.findTransactionId(body))
        assertEquals("01012345678", SmsParser.findFromNumber(body))
    }

    @Test
    fun readsArabicIndicDigits() {
        val body = "تم استلام مبلغ ١٥٠ جنيه من رقم 01012345678. رقم العملية: 998877"
        assertEquals(150.0, SmsParser.findAmount(body)!!, 0.001)
    }

    @Test
    fun ignoresWalletBalanceAndCashback() {
        val body = "رصيد حسابك الحالي 0.90 جنيه. تم استلام مبلغ 75 جنيه من رقم 01098765432 رقم العملية 5566778899"
        assertEquals(75.0, SmsParser.findAmount(body)!!, 0.001)
    }

    @Test
    fun readsEnglishMessage() {
        val body = "Your transfer of EGP 250.50 from 01112223334. Transaction ID: ABC123456 on 05/10/2026 13:10"
        assertEquals(250.5, SmsParser.findAmount(body)!!, 0.001)
        assertEquals("ABC123456", SmsParser.findTransactionId(body))
    }

    /** الشكل اللي التطبيق بيبعته للموقع — لو اتغير لازم السيرفر يعرف يقراه. */
    @Test
    fun parsesTheFormattedTextTheAppSends() {
        val formatted = buildString {
            append("رقم العملية: 123456789\n")
            append("المبلغ: 150\n")
            append("تاريخ العملية: 2026-12-06 15:24:53\n")
            append("من رقم: 01012345678\n")
            append("مزود الخدمة: فودافون كاش\n")
            append("طريقة الدفع: محفظة إلكترونية")
        }
        assertEquals("123456789", SmsParser.findTransactionId(formatted))
        assertEquals(150.0, SmsParser.findAmount(formatted)!!, 0.001)
        assertEquals("01012345678", SmsParser.findFromNumber(formatted))
    }

    @Test
    fun matchesProviderBySenderIdOrName() {
        val provider = Provider(
            name = "فودافون كاش",
            recipientNumber = "01000000000",
            senderId = "VF-Cash",
            method = "محفظة إلكترونية"
        )
        assertNotNull(SmsParser.findProvider("VF-Cash", "", listOf(provider)))
        assertNotNull(SmsParser.findProvider("فودافون كاش", "", listOf(provider)))
        assertNull(SmsParser.findProvider("12345", "", listOf(provider)))
    }

    @Test
    fun returnsNullWhenNoAmountFound() {
        assertNull(SmsParser.findAmount("رسالة بدون أي مبلغ"))
    }
}
