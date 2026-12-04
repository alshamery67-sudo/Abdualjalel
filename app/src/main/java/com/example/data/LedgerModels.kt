package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TransactionType(val value: String, val arabicLabel: String) {
    DEBT("debt", "سحب"),
    PAYMENT("payment", "واصل");

    companion object {
        fun fromValue(raw: String?): TransactionType =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: DEBT
    }
}

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientId: String = "",
    val type: String = TransactionType.DEBT.value,
    val amount: Double = 0.0,
    val displayDate: String = "",
    val note: String? = null,
    val source: String = SOURCE_MANUAL,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun transactionType(): TransactionType = TransactionType.fromValue(type)

    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_AI_SCAN = "ai_scan"
        const val SOURCE_IMPORT = "import"
    }
}

data class ClientLedgerSummary(
    val client: Client,
    val transactions: List<LedgerTransaction>,
    val balance: Double,
    val totalDebt: Double,
    val totalPayments: Double
)

data class ScannedLedgerEntry(
    val id: String,
    val clientName: String,
    val type: TransactionType,
    val amount: Double,
    val note: String? = null
)

object LedgerFormatters {
    private val arabicLocale = Locale("ar", "YE")
    private val numberFormat = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

    fun formatArabicDayAndDate(date: Date = Date()): String {
        val dayFormat = SimpleDateFormat("EEEE", arabicLocale)
        val dateFormat = SimpleDateFormat("yyyy/M/d", Locale.US)
        return "${dayFormat.format(date)} ${dateFormat.format(date)}"
    }

    fun formatAmount(amount: Double): String = "${numberFormat.format(amount)} ر.ي"

    fun formatNumberOnly(amount: Double): String = numberFormat.format(amount)
}
