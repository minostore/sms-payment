package com.example.smstotelegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تطبيع رابط الاستقبال: أي شكل يكتبه المستخدم لازم يوصل لمسار الـ API،
 * لأن البوست على صفحة عادية بيرجع 405 وبتضيع العملية.
 */
class IngestUrlTest {

    private val ingest = "https://www.fahemt.online/api/payments/ingest"
    private val status = "https://www.fahemt.online/api/payments/status"

    @Test
    fun siteRootGetsIngestPath() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online"))
    }

    @Test
    fun trailingSlashIsRemoved() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online/"))
    }

    @Test
    fun fullEndpointStaysAsIs() {
        assertEquals(ingest, IngestUrl.normalizeIngest(ingest))
    }

    @Test
    fun endpointWithTrailingSlashIsNormalized() {
        assertEquals(ingest, IngestUrl.normalizeIngest("$ingest/"))
    }

    @Test
    fun surroundingSpacesAreTrimmed() {
        assertEquals(ingest, IngestUrl.normalizeIngest("  $ingest  "))
    }

    @Test
    fun statusUrlBecomesIngest() {
        assertEquals(ingest, IngestUrl.normalizeIngest(status))
    }

    @Test
    fun apiPaymentsRootIsCompleted() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online/api/payments"))
    }

    @Test
    fun apiRootIsCompleted() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online/api"))
    }

    @Test
    fun blankStaysBlank() {
        assertEquals("", IngestUrl.normalizeIngest("   "))
        assertEquals("", IngestUrl.statusUrl(""))
    }

    @Test
    fun statusUrlFromSiteRoot() {
        assertEquals(status, IngestUrl.statusUrl("https://www.fahemt.online"))
    }

    @Test
    fun statusUrlFromIngestEndpoint() {
        assertEquals(status, IngestUrl.statusUrl(ingest))
    }

    @Test
    fun legacyDeadHostIsRemapped() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://fahemny86.vercel.app/api/payments/ingest"))
        assertEquals(ingest, IngestUrl.normalizeIngest("https://fahemny86.vercel.app"))
        assertEquals(status, IngestUrl.statusUrl("https://fahemny.vercel.app/api/payments/status"))
    }

    @Test
    fun otherHostsAreKept() {
        assertEquals(
            "https://staging.example.com/api/payments/ingest",
            IngestUrl.normalizeIngest("https://staging.example.com")
        )
    }

    @Test
    fun apexWithoutWwwGoesToWww() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://fahemt.online"))
        assertEquals(ingest, IngestUrl.normalizeIngest("https://fahemt.online/api/payments/ingest"))
        assertEquals(status, IngestUrl.statusUrl("https://fahemt.online"))
    }

    @Test
    fun queryStringIsDropped() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online/?x=1"))
        assertEquals(ingest, IngestUrl.normalizeIngest("$ingest?x=1"))
    }

    @Test
    fun fragmentIsDropped() {
        assertEquals(ingest, IngestUrl.normalizeIngest("https://www.fahemt.online/#dashboard"))
    }

    @Test
    fun schemeLessHostGetsHttps() {
        assertEquals(ingest, IngestUrl.normalizeIngest("www.fahemt.online"))
        assertEquals(ingest, IngestUrl.normalizeIngest("fahemt.online"))
    }

    @Test
    fun httpIsUpgradedToHttps() {
        assertEquals(ingest, IngestUrl.normalizeIngest("http://www.fahemt.online"))
    }

    @Test
    fun redirectCodesAreRecognised() {
        assertTrue(IngestUrl.isRedirect(301))
        assertTrue(IngestUrl.isRedirect(302))
        assertTrue(IngestUrl.isRedirect(307))
        assertTrue(IngestUrl.isRedirect(308))
        assertFalse(IngestUrl.isRedirect(200))
        assertFalse(IngestUrl.isRedirect(401))
        assertFalse(IngestUrl.isRedirect(405))
    }
}
