package com.example.smstotelegram

/**
 * تطبيع روابط استقبال الدفع.
 *
 * المستخدم بيكتب في الإعدادات «رابط الموقع» أحيانًا، وأحيانًا رابط الإندبوينت كامل،
 * وأحيانًا يكون محفوظ عند نسخة قديمة نطاقها اتوقف. أي شكل لازم يوصل لمسار الـ API الصح،
 * لأن البوست على صفحة عادية بيرجع 405 Method Not Allowed وبتضيع العملية.
 */
object IngestUrl {
    const val INGEST_PATH = "/api/payments/ingest"
    const val STATUS_PATH = "/api/payments/status"
    private const val API_PAYMENTS = "/api/payments"
    private const val API_ROOT = "/api"

    /** النطاق الرسمي للمنصة. */
    const val OFFICIAL_HOST = "www.fahemt.online"

    /** نطاقات قديمة/متوقفة كانت محفوظة عند نسخ سابقة — بتتحول للنطاق الرسمي. */
    private val LEGACY_HOSTS = setOf("fahemny86.vercel.app", "fahemny.vercel.app", "fahemt.vercel.app")

    fun normalizeIngest(raw: String): String {
        val url = remapHost(raw.trim())
        if (url.isBlank()) return ""
        val noSlash = url.trimEnd('/')
        return when {
            noSlash.endsWith(INGEST_PATH) -> noSlash
            noSlash.endsWith(STATUS_PATH) -> noSlash.removeSuffix(STATUS_PATH) + INGEST_PATH
            noSlash.endsWith(API_PAYMENTS) -> noSlash + "/ingest"
            noSlash.endsWith(API_ROOT) -> noSlash + "/payments/ingest"
            else -> noSlash + INGEST_PATH
        }
    }

    fun statusUrl(raw: String): String {
        val ingest = normalizeIngest(raw)
        return if (ingest.isBlank()) "" else ingest.removeSuffix(INGEST_PATH) + STATUS_PATH
    }

    /** يبدّل النطاق القديم بالنطاق الرسمي مع الحفاظ على المسار. */
    private fun remapHost(url: String): String {
        val schemeIdx = url.indexOf("://")
        if (schemeIdx < 0) return url
        val hostStart = schemeIdx + 3
        val pathIdx = url.indexOf('/', hostStart)
        val host = if (pathIdx < 0) url.substring(hostStart) else url.substring(hostStart, pathIdx)
        val path = if (pathIdx < 0) "" else url.substring(pathIdx)
        val target = if (host.lowercase() in LEGACY_HOSTS) OFFICIAL_HOST else host
        return url.substring(0, hostStart) + target + path
    }
}
