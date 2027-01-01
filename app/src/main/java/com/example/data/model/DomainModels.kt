package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CalbankNavy
import com.example.ui.theme.FidelityGreen
import com.example.ui.theme.GcbBlue
import com.example.ui.theme.GhanaPayTeal
import com.example.ui.theme.GtbankOrange
import com.example.ui.theme.MtnYellow
import com.example.ui.theme.TelecelRed
import com.example.ui.theme.TransferSlate
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FinancialProvider(
    val displayName: String,
    val shortCode: String,
    val defaultSenders: List<String>,
    val badgeColor: Color,
    val onBadgeColor: Color
) {
    MTN_MOMO(
        displayName = "MTN MoMo",
        shortCode = "MoMo",
        defaultSenders = listOf("MobileMoney", "MTN MoMo", "MTNMoMo", "MTN"),
        badgeColor = MtnYellow,
        onBadgeColor = Color(0xFF1A1600)
    ),
    TELECEL_CASH(
        displayName = "TelecelCash",
        shortCode = "Telecel",
        defaultSenders = listOf("TelecelCash", "Telecel", "Vodafone", "VodaCash", "TCash"),
        badgeColor = TelecelRed,
        onBadgeColor = Color.White
    ),
    GTBANK(
        displayName = "GTBank",
        shortCode = "GTB",
        defaultSenders = listOf("GTBank", "GTB", "GTBankGH", "GTB Alert"),
        badgeColor = GtbankOrange,
        onBadgeColor = Color.White
    ),
    GHANAPAY(
        displayName = "GhanaPay",
        shortCode = "GPay",
        defaultSenders = listOf("GhanaPay", "GHANAPAY", "GHPay"),
        badgeColor = GhanaPayTeal,
        onBadgeColor = Color.White
    ),
    GCB(
        displayName = "GCB Bank",
        shortCode = "GCB",
        defaultSenders = listOf("GCB", "GCB Bank", "GCBBank", "G-Money"),
        badgeColor = GcbBlue,
        onBadgeColor = Color.White
    ),
    FIDELITY(
        displayName = "Fidelity Bank",
        shortCode = "FID",
        defaultSenders = listOf("Fidelity", "FidelityBank", "FidelityGH"),
        badgeColor = FidelityGreen,
        onBadgeColor = Color.White
    ),
    CALBANK(
        displayName = "CalBank",
        shortCode = "CAL",
        defaultSenders = listOf("CalBank", "CAL Bank", "CalBankPLC"),
        badgeColor = CalbankNavy,
        onBadgeColor = Color.White
    ),
    OTHER(
        displayName = "Other / Cash",
        shortCode = "GHS",
        defaultSenders = emptyList(),
        badgeColor = TransferSlate,
        onBadgeColor = Color.White
    );

    companion object {
        fun fromRaw(raw: String?): FinancialProvider =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class EntryKind {
    PRINCIPAL,
    FEE,
    E_LEVY;

    companion object {
        fun fromRaw(raw: String?): EntryKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRINCIPAL
    }
}

enum class TransactionType {
    DEBIT,
    CREDIT,
    TRANSFER;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEBIT
    }
}

enum class TransactionStatus {
    CONFIRMED,
    NEEDS_REVIEW;

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CONFIRMED
    }
}

enum class TransactionSource {
    SMS_LIVE,
    SMS_BACKFILL,
    SMS_PASTED,
    MANUAL;

    companion object {
        fun fromRaw(raw: String?): TransactionSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

enum class RuleDirection {
    DEBIT,
    CREDIT,
    AUTO,
    IGNORE;

    companion object {
        fun fromRaw(raw: String?): RuleDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class SyncState {
    PENDING,
    SYNCED;

    companion object {
        fun fromRaw(raw: String?): SyncState =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

object LedgerCategories {
    const val OVERALL = "OVERALL"
    const val FEES_AND_ELEVY = "Fees & E-Levy"
    const val TRANSFERS = "Transfers"
    const val UNCATEGORIZED = "Uncategorized"

    val expenseCategories = listOf(
        "Groceries",
        "Dining",
        "Transport",
        "Bills & Utilities",
        "Airtime & Data",
        "Shopping",
        "Health",
        "Education",
        "Rent & Housing",
        "Family & Giving",
        FEES_AND_ELEVY,
        "Other"
    )

    val incomeCategories = listOf(
        "Salary",
        "Business",
        "Client Payment",
        "Refund",
        "Gift",
        "Interest",
        "Other Income"
    )

    val allBudgetCategories = listOf(
        OVERALL,
        "Groceries",
        "Dining",
        "Transport",
        "Bills & Utilities",
        "Airtime & Data",
        "Shopping",
        "Health",
        "Rent & Housing",
        FEES_AND_ELEVY,
        "Other"
    )

    val defaultOtpKeywords = listOf(
        "OTP",
        "one-time password",
        "one time password",
        "verification code",
        "verification",
        "passcode",
        "PIN",
        "security code",
        "do not share",
        "never share",
        "auth code",
        "login code",
        "token"
    )
}

object MoneyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
    private val formatter = DecimalFormat("#,##0.00", symbols)

    fun formatGhs(pesewas: Long, showPlus: Boolean = false, showSign: Boolean = true): String {
        val absPesewas = kotlin.math.abs(pesewas)
        val major = absPesewas / 100.0
        val formatted = formatter.format(major)
        val prefix = when {
            !showSign -> ""
            pesewas < 0 -> "-"
            pesewas > 0 && showPlus -> "+"
            else -> ""
        }
        return "$prefix₵$formatted"
    }

    fun formatPlainAmount(pesewas: Long): String {
        val absPesewas = kotlin.math.abs(pesewas)
        return String.format(Locale.US, "%.2f", absPesewas / 100.0)
    }

    fun parseToPesewas(raw: String): Long? {
        val cleaned = raw
            .replace("GHS", "", ignoreCase = true)
            .replace("GH₵", "", ignoreCase = true)
            .replace("₵", "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val doubleVal = cleaned.toDoubleOrNull() ?: return null
        if (doubleVal < 0) return null
        return kotlin.math.round(doubleVal * 100.0).toLong()
    }

    fun currentMonthKey(timestampMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(timestampMillis))
    }

    fun formatMonthLabel(monthKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMMM yyyy", Locale.US).format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun formatShortMonth(monthKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMM", Locale.US).format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatRelativeTime(millis: Long): String {
        if (millis <= 0L) return "Never"
        val diff = System.currentTimeMillis() - millis
        return when {
            diff < 60_000L -> "Just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            else -> SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(millis))
        }
    }
}
