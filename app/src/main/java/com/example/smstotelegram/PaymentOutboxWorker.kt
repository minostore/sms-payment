package com.example.smstotelegram

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.smstotelegram.db.AppDatabase

/** يفرّغ طابور الإرسال: محاولة واحدة لكل رسالة، والفاشلة تُجدول لوقت لاحق بفاصل متزايد. */
class PaymentOutboxWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val dao = AppDatabase.getInstance(context).outboxDao()
        val due = dao.due(System.currentTimeMillis())
        if (due.isEmpty()) return Result.success()

        val url = Prefs.getIngestUrl(context)
        val secret = Prefs.getIngestSecret(context)
        var stillPending = false

        for (item in due) {
            val result = PaymentIngest.postOnce(url, secret, item.text)
            if (result.ok) {
                dao.delete(item.id)
                continue
            }
            val attempts = item.attempts + 1
            dao.markFailed(
                item.id,
                attempts,
                System.currentTimeMillis() + backoffMs(attempts),
                result.detail.take(300)
            )
            stillPending = true
            ErrorLog.record(
                context,
                "طابور إرسال عملية دفع",
                Explained(
                    if (result.retryable) "لم تُرسل العملية للموقع (محاولة $attempts)"
                    else "الموقع رفض العملية (محاولة $attempts)",
                    result.detail.lineSequence()
                        .firstOrNull { it.startsWith("السبب:") }
                        ?.removePrefix("السبب:")?.trim().orEmpty(),
                    "التطبيق هيعيد المحاولة تلقائيًا. لو الخطأ اتكرر راجع «رابط الاستقبال» وكلمة السر في الإعدادات.",
                    technical = item.text.lineSequence().firstOrNull().orEmpty()
                ),
                notify = attempts == 1
            )
        }

        // ممكن تكون رسائل جديدة اتضافت أثناء التشغيل، أو فيه رسائل مجدولة لوقت لاحق
        return if (stillPending || dao.count() > 0) Result.retry() else Result.success()
    }

    companion object {
        /** 2، 4، 8 … دقيقة، بحد أقصى 6 ساعات. */
        fun backoffMs(attempts: Int): Long {
            val step = (attempts - 1).coerceIn(0, 7)
            val minutes = minOf(2L shl step, 360L)
            return minutes * 60_000L
        }
    }
}
