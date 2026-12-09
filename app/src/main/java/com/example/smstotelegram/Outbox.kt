package com.example.smstotelegram

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.smstotelegram.db.AppDatabase
import com.example.smstotelegram.db.OutboxEntity
import java.util.concurrent.TimeUnit

/**
 * طابور إرسال دائم لعمليات الدفع.
 *
 * كل رسالة مزود مطابقة تتخزن في قاعدة البيانات أولًا، وبعدين Worker بيبعتها للموقع.
 * لو الإرسال فشل، الرسالة تفضل في الطابور وتُعاد المحاولة بفاصل متزايد،
 * فلا تضيع عملية مدفوعة بسبب انقطاع نت أو تعطّل الموقع.
 */
object Outbox {
    private const val WORK_NAME = "payment_outbox"

    suspend fun enqueue(context: Context, text: String) {
        AppDatabase.getInstance(context.applicationContext).outboxDao()
            .insert(OutboxEntity(text = text, createdAt = System.currentTimeMillis()))
        schedule(context)
    }

    fun schedule(context: Context) {
        val request = OneTimeWorkRequestBuilder<PaymentOutboxWorker>()
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
