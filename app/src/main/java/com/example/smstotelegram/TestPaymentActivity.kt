package com.example.smstotelegram

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.smstotelegram.databinding.ActivityTestPaymentBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * صفحة اختبار مستقلة: ترسل عملية دفع تجريبية لموقع فهمت.
 * الرسالة بتتعلّم بـ test = true في البودي، عشان السيرفر ما يحسبهاش عملية دفع حقيقية.
 */
class TestPaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTestPaymentBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTestPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spMethod.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            arrayOf("فودافون كاش", "اورنج كاش", "اتصالات كاش", "وي باي", "انستا باي", "أخرى")
        )
        binding.btnBack.setOnClickListener { finish() }
        binding.btnSend.setOnClickListener { send() }
    }

    private fun send() {
        val from = binding.etFrom.text.toString().trim()
        val amount = binding.etAmount.text.toString().trim()
        if (from.isBlank() || amount.isBlank()) {
            showResult("اكتب رقم المُحوِّل والمبلغ المطلوب للاختبار", R.color.result_err)
            return
        }
        val txId = binding.etTxId.text.toString().trim().ifBlank { "TEST" + (100000..999999).random() }
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        val message = buildString {
            append("🧪 رسالة اختبار\n\n")
            append("رقم العملية: $txId\n")
            append("المبلغ: $amount\n")
            append("تاريخ العملية: $now\n")
            append("من رقم: $from\n")
            append("مزود الخدمة: ${binding.spMethod.selectedItem}")
        }

        AlertDialog.Builder(this)
            .setTitle("اختبار فقط")
            .setMessage(
                "الرسالة بتتبعت بعلامة اختبار للسيرفر، ومش المفروض تتحول لعملية دفع.\n" +
                "لحد ما يتحدّث السيرفر بالعلامة دي، ممكن رقم ومبلغ طلب معلّق يتطابقوا فعليًا — " +
                "فمتستخدمش رقم ومبلغ عميل حقيقي في الاختبار."
            )
            .setPositiveButton("إرسال الاختبار") { _, _ -> post(message) }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun post(message: String) {
        binding.btnSend.isEnabled = false
        showResult("جاري الإرسال للموقع في وضع الاختبار...", R.color.result_info)

        // test = true: علامة في البودي عشان السيرفر يستثنيها من مطابقة الطلبات
        PaymentIngest.send(
            Prefs.getIngestUrl(this), Prefs.getIngestSecret(this), message, test = true
        ) { success, detail ->
            runOnUiThread {
                binding.btnSend.isEnabled = true
                when {
                    success && (detail ?: "").startsWith("تم تأكيد") ->
                        showResult("$detail\n⚠️ اتأكد طلب حقيقي — بلّغ المطوّر فورًا", R.color.result_err)
                    success -> showResult(detail ?: "وصلت للموقع", R.color.result_warn)
                    else -> showResult("فشل الإرسال: ${detail ?: "خطأ غير معروف"}", R.color.result_err)
                }
            }
        }
    }

    private fun showResult(text: String, colorRes: Int) {
        binding.tvResult.visibility = View.VISIBLE
        binding.tvResult.text = text
        binding.tvResult.setTextColor(ContextCompat.getColor(this, colorRes))
    }
}
