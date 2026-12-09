package com.example.smstotelegram

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * مسؤول عن حفظ وقراءة إعدادات الربط مع موقع فهمت وقائمة مزودي الخدمة (فلاتر المرسلين)
 * كل القيم بتتخزن محليًا على الجهاز فقط (SharedPreferences)
 */
object Prefs {
    private const val FILE_NAME = "sms_to_telegram_prefs"

    private const val KEY_BOT_TOKEN = "bot_token"
    private const val KEY_CHAT_ID = "chat_id"
    private const val KEY_ENABLED = "forwarding_enabled"
    private const val KEY_PROVIDERS = "providers_json"
    private const val KEY_INGEST_URL = "ingest_url"
    private const val KEY_INGEST_SECRET = "ingest_secret"

    /** النطاق الرسمي للمنصة. أي رابط تاني (زي النطاقات القديمة) مش مضمون. */
    const val DEFAULT_INGEST_URL = "https://www.fahemt.online/api/payments/ingest"

    private val gson = Gson()

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun getBotToken(context: Context): String =
        prefs(context).getString(KEY_BOT_TOKEN, "") ?: ""

    fun setBotToken(context: Context, value: String) {
        prefs(context).edit().putString(KEY_BOT_TOKEN, value.trim()).apply()
    }

    fun getChatId(context: Context): String =
        prefs(context).getString(KEY_CHAT_ID, "") ?: ""

    fun setChatId(context: Context, value: String) {
        prefs(context).edit().putString(KEY_CHAT_ID, value.trim()).apply()
    }

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun isTelegramConfigured(context: Context): Boolean =
        getBotToken(context).isNotBlank() && getChatId(context).isNotBlank()

    fun getIngestUrl(context: Context): String =
        (prefs(context).getString(KEY_INGEST_URL, "") ?: "").ifBlank { DEFAULT_INGEST_URL }

    fun setIngestUrl(context: Context, value: String) {
        // بنحفظ الرابط مطبَّع عشان الإرسال والاستعلام يمشوا على مسار الـ API الصح
        prefs(context).edit().putString(KEY_INGEST_URL, IngestUrl.normalizeIngest(value)).apply()
    }

    /**
     * كلمة سر الربط. **لا توجد أي قيمة مكتوبة في الكود.**
     * المستخدم بيدخلها من شاشة الإعدادات، أو توصل وقت البناء من متغير بيئة
     * (SMSPAYMENT_INGEST_SECRET) لبناء نسخة موزّعة جاهزة — وبرضه مش بتتكتب في المستودع.
     */
    fun getIngestSecret(context: Context): String {
        val saved = prefs(context).getString(KEY_INGEST_SECRET, "") ?: ""
        val built = BuildConfig.INGEST_SECRET
        // السر المحفوظ من نسخة قديمة ما يفضلش يتبعت لو النسخة الحالية جاية بسر مختلف،
        // وإلا كل إرسال هياخد 401 من غير ما المستخدم يفهم السبب.
        if (saved.isNotBlank() && built.isNotBlank() && saved != built) {
            prefs(context).edit().remove(KEY_INGEST_SECRET).apply()
            return built
        }
        return saved.ifBlank { built }
    }

    /** يمسح السر المحفوظ يدويًا (زرار في الإعدادات) عشان يترجع لسر النسخة الحالية. */
    fun clearIngestSecret(context: Context) {
        prefs(context).edit().remove(KEY_INGEST_SECRET).apply()
    }

    fun setIngestSecret(context: Context, value: String) {
        prefs(context).edit().putString(KEY_INGEST_SECRET, value.trim()).apply()
    }

    fun isIngestConfigured(context: Context): Boolean =
        getIngestUrl(context).isNotBlank() && getIngestSecret(context).isNotBlank()

    /** التطبيق جاهز للعمل إذا كان الإرسال للموقع أو لتليجرام مضبوطًا */
    fun isConfigured(context: Context): Boolean =
        isIngestConfigured(context) || isTelegramConfigured(context)

    // ---------------- مزودي الخدمة ----------------

    fun getProviders(context: Context): List<Provider> {
        val json = prefs(context).getString(KEY_PROVIDERS, null) ?: return emptyList()
        val type = object : TypeToken<List<Provider>>() {}.type
        return try {
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveProviders(context: Context, providers: List<Provider>) {
        prefs(context).edit().putString(KEY_PROVIDERS, gson.toJson(providers)).apply()
    }

    fun addProvider(context: Context, provider: Provider) {
        val current = getProviders(context).toMutableList()
        current.add(provider)
        saveProviders(context, current)
    }

    fun deleteProvider(context: Context, providerId: String) {
        val current = getProviders(context).filterNot { it.id == providerId }
        saveProviders(context, current)
    }

    fun getProvider(context: Context, providerId: String): Provider? =
        getProviders(context).find { it.id == providerId }
}
