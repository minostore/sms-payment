package com.example.smstotelegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * حماية التحويلات: الطلب فيه سر الربط، فممنوع يتبعت لأي وجهة غير النطاق الرسمي
 * أو مسار مش تابع للـAPI أو على HTTP. كل القيم هنا اصطناعية — مفيش أي اتصال حقيقي.
 */
class RedirectGuardTest {

    private val ingest = "https://www.fahemt.online/api/payments/ingest"

    @Test
    fun sameHostRedirectIsAllowed() {
        assertEquals(ingest, IngestUrl.allowedRedirect(ingest, "/api/payments/ingest"))
        assertEquals(ingest, IngestUrl.allowedRedirect(ingest, ingest))
    }

    @Test
    fun apexIsAllowedAndUpgradedToWww() {
        assertEquals(ingest, IngestUrl.allowedRedirect(ingest, "https://fahemt.online/api/payments/ingest"))
    }

    @Test
    fun otherHostIsRejected() {
        assertNull(IngestUrl.allowedRedirect(ingest, "https://evil.example.com/api/payments/ingest"))
        assertNull(IngestUrl.allowedRedirect(ingest, "https://fahemt.online.evil.example/api/payments/ingest"))
    }

    @Test
    fun plainHttpIsRejected() {
        assertNull(IngestUrl.allowedRedirect(ingest, "http://www.fahemt.online/api/payments/ingest"))
    }

    @Test
    fun pathOutsideApiIsRejected() {
        assertNull(IngestUrl.allowedRedirect(ingest, "/dashboard"))
        assertNull(IngestUrl.allowedRedirect(ingest, "https://www.fahemt.online/admin/login"))
        assertNull(IngestUrl.allowedRedirect(ingest, "https://www.fahemt.online/"))
    }

    @Test
    fun blankOrUnparsableLocationIsRejected() {
        assertNull(IngestUrl.allowedRedirect(ingest, ""))
        assertNull(IngestUrl.allowedRedirect(ingest, "   "))
    }

    @Test
    fun atMostTwoHopsAreFollowed() {
        assertTrue(IngestUrl.canFollowRedirect(0))
        assertTrue(IngestUrl.canFollowRedirect(1))
        assertFalse(IngestUrl.canFollowRedirect(2))
        assertFalse(IngestUrl.canFollowRedirect(3))
    }

    @Test
    fun redirectCodesAreRecognised() {
        assertTrue(IngestUrl.isRedirect(301))
        assertTrue(IngestUrl.isRedirect(308))
        assertFalse(IngestUrl.isRedirect(200))
        assertFalse(IngestUrl.isRedirect(405))
    }
}
