package com.example.smstotelegram.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * رسالة دفع في انتظار الإرسال للموقع.
 * تُحفظ قبل أي محاولة شبكة، فما تضيعش لو النت قطع أو الموقع وقع أو النظام قتل التطبيق.
 */
@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val lastError: String = ""
)
