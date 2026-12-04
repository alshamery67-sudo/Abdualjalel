package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

class AiReceiptScanner {
    private val ledgerScanSchema = Schema.obj(
        properties = mapOf(
            "entries" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "اسم العميل كما هو مكتوب في الدفتر"),
                        "type" to Schema.enumeration(
                            values = listOf("debt", "payment"),
                            description = "debt لسحب أو دين جديد، و payment لواصل أو تسديد"
                        ),
                        "amount" to Schema.double(description = "المبلغ الرقمي بالريال اليمني"),
                        "note" to Schema.string(
                            description = "ملاحظة أو تفاصيل الطلب إن وجدت",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("note")
                ),
                description = "قائمة الحركات المستخرجة من صفحة الدفتر"
            )
        )
    )

    private fun createScanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = ledgerScanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createScanConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createScanConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun scanLedgerBitmap(bitmap: Bitmap): List<ScannedLedgerEntry> {
        val scaledBitmap = scaleBitmapForAi(bitmap)
        val prompt = content {
            image(scaledBitmap)
            text(
                "اقرأ صورة كشف الديون المكتوبة بخط اليد أو المطبوعة بدقة، واستخرج أسماء العملاء والمبالغ. " +
                    "افترض أن كل حركة سحب (debt) ما لم يُكتب بجانبها واصل أو تسديد أو مدفوع فتعتبر (payment). " +
                    "استخرج المبالغ كأرقام صحيحة أو عشرية بدون عملة، وأضف اسم الصنف في note إن وُجد."
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع الذكاء الاصطناعي أي نتائج من الصورة.")
        }

        val root = JSONObject(jsonText)
        val entriesArray = root.optJSONArray("entries")
            ?: throw IllegalStateException("تعذر قراءة قائمة الحركات من استجابة الذكاء الاصطناعي.")

        val results = mutableListOf<ScannedLedgerEntry>()
        for (i in 0 until entriesArray.length()) {
            val item = entriesArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val amount = item.optDouble("amount", 0.0)
            val type = TransactionType.fromValue(item.optString("type", "debt"))
            val rawNote = if (item.isNull("note")) null else item.optString("note").trim().takeIf { it.isNotEmpty() }

            if (name.isNotEmpty() && amount > 0.0 && !amount.isNaN()) {
                results.add(
                    ScannedLedgerEntry(
                        id = UUID.randomUUID().toString(),
                        clientName = name,
                        type = type,
                        amount = amount,
                        note = rawNote
                    )
                )
            }
        }
        return results
    }

    private fun scaleBitmapForAi(source: Bitmap): Bitmap {
        val maxDimension = 1600
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private companion object {
        const val TAG = "AiReceiptScanner"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
