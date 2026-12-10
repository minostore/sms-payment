package com.example.smstotelegram

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** نتيجة محاولة إرسال واحدة. retryable = يستحق إعادة المحاولة (شبكة أو خطأ 5xx). */
data class IngestResult(val ok: Boolean, val retryable: Boolean, val detail: String)

/**
 * يرسل نص رسالة التحويل مباشرة إلى موقع فهمت (POST /api/payments/ingest)
 * ليتم تأكيد الطلب تلقائيًا. تليجرام لا يمكن استخدامه لهذا الغرض لأن البوت
 * لا يستقبل الرسائل التي يرسلها هو بنفسه، فالـ webhook لا يُستدعى.
 *
 * عند أي فشل: النص المُرجع للـ callback يحتوي (ماذا حدث / السبب / المطلوب) جاهزًا للعرض.
 * الرسائل التحذيرية (نجح الوصول لكن لم تتحول لدفع) تبدأ بـ «⚠️».
 */
object PaymentIngest {
    private const val TAG = "PaymentIngest"
    private const val MAX_ATTEMPTS = 4
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * محاولة واحدة متزامنة — يستخدمها طابور الإرسال الدائم (PaymentOutboxWorker).
     * الرابط بيتطبّع قبل الإرسال، فأي شكل من «رابط الموقع» بيروح على
     * /api/payments/ingest بدل ما يروح على صفحة عادية ويرجع 405.
     */
    fun postOnce(rawUrl: String, secret: String, text: String, test: Boolean = false): IngestResult {
        val url = IngestUrl.normalizeIngest(rawUrl)
        if (url.isBlank()) {
            return IngestResult(false, false, Explained(
                "رابط الموقع غير مضبوط", "حقل «رابط الاستقبال» فارغ.",
                "الإعدادات ← رابط الاستقبال: https://www.fahemt.online/api/payments/ingest").toText())
        }
        if (secret.isBlank()) {
            return IngestResult(false, false, Explained(
                "كلمة سر الربط غير مضبوطة", "حقل «كلمة السر» فارغ.",
                "الإعدادات ← كلمة السر: ضع نفس قيمة PAYMENT_INGEST_SECRET في Vercel.").toText())
        }
        val first = try {
            buildRequest(url, secret.trim(), text, test)
        } catch (e: Exception) {
            // رابط غير صالح كان يسبب انهيار التطبيق؛ الآن يظهر السبب
            return IngestResult(false, false, ErrorExplainer.fromException(e, url).toText())
        }
        var target = first.url.toString()
        var hops = 0
        while (true) {
            val response = try {
                client.newCall(buildRequest(target, secret.trim(), text, test)).execute()
            } catch (e: IOException) {
                Log.e(TAG, "فشل الاتصال بالموقع: ${e.javaClass.simpleName}")
                return IngestResult(false, true, ErrorExplainer.fromException(e, target).toText())
            } catch (e: Exception) {
                return IngestResult(false, false, ErrorExplainer.fromException(e, target).toText())
            }
            val code = response.code
            val location = response.header("Location")
            val raw = response.body?.string() ?: ""
            response.close()
            // السيرفر بيرد 301 على النطاق بدون www، وOkHttp بيحوّل البوست لـGET وقتها فيرجع 405.
            // هنا بنعيد نفس الـPOST على العنوان الجديد بدل ما نوع الطلب يتغيّر — بس بعد التحقق من الوجهة،
            // لأن الطلب فيه السر وممنوع يروح لأي دومين تاني.
            if (IngestUrl.isRedirect(code)) {
                val loc = location
                if (loc.isNullOrBlank()) {
                    return IngestResult(false, false, Explained(
                        "الموقع رد بتحويل بدون عنوان",
                        "الرد $code مش بيقول رايح فين، فمش آمن نكمل.",
                        "اتأكد إن الرابط في الإعدادات https://www.fahemt.online/api/payments/ingest").toText())
                }
                if (!IngestUrl.canFollowRedirect(hops)) {
                    return IngestResult(false, false, Explained(
                        "الموقع حوّل الطلب كذا مرة ورا بعض",
                        "اتعدّت ${IngestUrl.MAX_REDIRECT_HOPS} تحويلات متتالية، وده مش طبيعي.",
                        "اتأكد إن الرابط في الإعدادات https://www.fahemt.online/api/payments/ingest").toText())
                }
                val next = IngestUrl.allowedRedirect(target, loc)
                    ?: return IngestResult(false, false, Explained(
                        "الموقع حاول يحوّل الطلب لمكان غير مسموح",
                        "وجهة التحويل ($code) مش HTTPS، أو مش على نطاق فهمت، أو مسارها مش تحت /api/payments — " +
                            "والطلب فيه كلمة السر فما اتبعتش للوجهة دي.",
                        "اتأكد إن الرابط في الإعدادات https://www.fahemt.online/api/payments/ingest").toText())
                target = next
                hops++
                continue
            }
            if (code in 200..299) return IngestResult(true, false, describeSuccess(raw))
            Log.e(TAG, "الموقع رفض الطلب: $code - ${raw.take(200)}")
            val (explained, retryable) = ErrorExplainer.fromHttp(code, raw, target)
            return IngestResult(false, retryable, explained.toText())
        }
    }

    /**
     * إرسال فوري مع إعادة محاولة قصيرة — لشاشة الاختبار فقط.
     * رسائل الاستقبال الحقيقية بتمشي على الطابور الدائم (Outbox) مش على الدالة دي.
     */
    fun send(rawUrl: String, secret: String, text: String, test: Boolean = false, callback: ((Boolean, String?) -> Unit)?) {
        val target = IngestUrl.normalizeIngest(rawUrl)
        if (target.isBlank()) {
            callback?.invoke(false, Explained(
                "رابط الموقع غير مضبوط", "حقل «رابط الاستقبال» فارغ.",
                "الإعدادات ← رابط الاستقبال: https://www.fahemt.online/api/payments/ingest").toText())
            return
        }
        Thread {
            var attempt = 1
            while (true) {
                val result = postOnce(target, secret, text, test)
                if (result.ok || !result.retryable || attempt >= MAX_ATTEMPTS) {
                    val detail = if (result.ok) result.detail
                    else if (attempt >= MAX_ATTEMPTS) "${result.detail}\n(فشلت $MAX_ATTEMPTS محاولات)"
                    else result.detail
                    callback?.invoke(result.ok, detail)
                    return@Thread
                }
                try { Thread.sleep(3000L * attempt) } catch (e: InterruptedException) { }
                attempt++
            }
        }.start()
    }

    private fun buildRequest(url: String, secret: String, text: String, test: Boolean): Request {
        val payload = JSONObject().put("text", text)
        if (test) payload.put("test", true)
        return Request.Builder()
            .url(url)
            .header("x-ingest-secret", secret)
            .post(payload.toString().toRequestBody(JSON))
            .build()
    }

    /** تفسير رد السيرفر الناجح إلى رسالة مفهومة للمستخدم. */
    private fun describeSuccess(raw: String): String = try {
        val j = JSONObject(raw)
        when {
            j.optBoolean("test", false) -> "🧪 وصلت للموقع في وضع الاختبار (لم تُحسب كعملية دفع)"
            j.optBoolean("ignored", false) -> "⚠️ المزود غير مضاف/غير مفعّل في لوحة التحكم: لم تتحول الرسالة لعملية دفع\nالمطلوب: لوحة الأدمن ← مراجعة عمليات الدفع ← «المزودون المقبولون» فعّل المزود، وتأكد أن اسم المزود في هذا التطبيق يطابق اسمه أو أحد ألقابه هناك."
            j.optBoolean("duplicateTx", false) -> "⚠️ رقم العملية مستخدم من قبل لنفس طريقة الدفع (عملية مكررة)"
            j.optBoolean("rejectedDuplicate", false) -> "⚠️ تم رفض الطلب: رقم العملية مستخدم من قبل (عملية مكررة)"
            j.optBoolean("duplicate", false) -> "الرسالة مرسلة من قبل (مكررة)"
            j.has("parseOk") && !j.optBoolean("parseOk", true) -> "⚠️ وصلت للموقع لكن لم يستطع قراءة (المبلغ/الرقم/الوقت)\nالسبب: صيغة الرسالة مختلفة عن المتوقعة.\nالمطلوب: أرسل نص الرسالة الأصلي للمطوّر ليضيف الصيغة."
            (j.optJSONArray("confirmed")?.length() ?: 0) > 0 -> {
                val order = j.optJSONArray("orders")?.optString(0) ?: ""
                if (order.isNotBlank()) "تم تأكيد الطلب تلقائيًا ✅ (رقم الطلب: $order)" else "تم تأكيد الطلب تلقائيًا ✅"
            }
            else -> "وصلت للموقع ولم يوجد طلب مطابق: تأكد أن المبلغ والرقم نفس الطلب، وأن وقت العملية ليس قبل الطلب بأكثر من 10 دقائق"
        }
    } catch (e: Exception) { "وصلت للموقع" }
}
