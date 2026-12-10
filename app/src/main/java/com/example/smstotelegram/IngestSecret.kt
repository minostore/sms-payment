package com.example.smstotelegram

/**
 * اختيار سر الربط اللي بيتبعت للسيرفر.
 *
 * السر اللي المستخدم بيكتبه في الإعدادات هو اللي يغلب دايمًا: السر اللي على السيرفر
 * ممكن يكون من بيلد مش عندنا ومفيش طريقة نعرفه، فلازم نقبل اللي معاه.
 * سر البناء (BuildConfig.INGEST_SECRET) احتياطي بس لو الحقل فاضي.
 * مفيش أي مسح تلقائي للسر المحفوظ.
 */
object IngestSecret {
    fun resolve(saved: String, built: String): String =
        saved.trim().ifBlank { built.trim() }
}
