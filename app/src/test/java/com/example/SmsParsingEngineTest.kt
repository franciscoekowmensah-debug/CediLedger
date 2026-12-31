package com.example

import com.example.data.local.UserSettingsEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.LedgerCategories
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionType
import com.example.sms.DefaultGhanaRules
import com.example.sms.ParseOutcome
import com.example.sms.SmsParsingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParsingEngineTest {

    private val userId = "test-user"
    private val rules = DefaultGhanaRules.buildDefaultRules(userId)
    private val settings = UserSettingsEntity(
        userId = userId,
        ownPhoneNumbersPipe = "0241234567",
        ownAccountSuffixesPipe = "110|5812",
        ownNameAliasesPipe = "Kwame Mensah",
        otpKeywordsPipe = LedgerCategories.defaultOtpKeywords.joinToString("|")
    )

    @Test
    fun mtnMomoSplitsFeeAndELevySeparately() {
        val body = "TrxId: 83920174821 - Payment of GHS 125.00 to MELCOM OSU successful. Fee: GHS 1.25. E-Levy: GHS 1.25. Current Balance: GHS 842.50. Ref: Groceries."
        val outcome = SmsParsingEngine.parseSms(userId, "MobileMoney", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue(outcome is ParseOutcome.Matched)
        val matched = outcome as ParseOutcome.Matched
        assertEquals(FinancialProvider.MTN_MOMO, matched.principal.provider)
        assertEquals(TransactionType.DEBIT, matched.principal.type)
        assertEquals(12500L, matched.principal.amountPesewas)
        assertEquals(84250L, matched.principal.balanceAfterPesewas)
        val fee = matched.feeEntry
        assertNotNull(fee)
        assertEquals(EntryKind.FEE, fee!!.entryKind)
        assertEquals(125L, fee.amountPesewas)
        val eLevy = matched.eLevyEntry
        assertNotNull(eLevy)
        assertEquals(EntryKind.E_LEVY, eLevy!!.entryKind)
        assertEquals(125L, eLevy.amountPesewas)
        assertEquals(matched.principal.id, fee.parentTransactionId)
        assertEquals(matched.principal.id, eLevy.parentTransactionId)
    }

    @Test
    fun otpMessageIsStrictlyBlocked() {
        val body = "Your GTBank OTP verification code is 482910. Do not share this PIN with anyone."
        val outcome = SmsParsingEngine.parseSms(userId, "GTBank", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue(outcome is ParseOutcome.BlockedOtp)
    }

    @Test
    fun selfTransferIsDetectedByNormalizedPhone() {
        val body = "TrxId: 123456 - Transfer of GHS 300.00 to KWAME MENSAH (233241234567) successful. Fee: GHS 0.00. Current Balance: GHS 500.00."
        val outcome = SmsParsingEngine.parseSms(userId, "MobileMoney", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue(outcome is ParseOutcome.Matched)
        val matched = outcome as ParseOutcome.Matched
        assertTrue(matched.isSelfTransfer)
        assertEquals(TransactionType.TRANSFER, matched.principal.type)
        assertEquals(LedgerCategories.TRANSFERS, matched.principal.category)
    }

    @Test
    fun unknownFormatFromKnownSenderRoutesToNeedsReview() {
        val body = "MoMo Promo Alert: Special merchant settlement GHS 45.00 processed on wallet."
        val outcome = SmsParsingEngine.parseSms(userId, "MobileMoney", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue(outcome is ParseOutcome.NeedsReview)
        val review = outcome as ParseOutcome.NeedsReview
        assertEquals(4500L, review.draft.amountPesewas)
        assertEquals(FinancialProvider.MTN_MOMO, review.provider)
    }

    @Test
    fun gtBankGcbFidelityCalBankGhanaPayTelecelAllParse() {
        val cases = listOf(
            "GTBank" to "Dear Customer, your a/c 203********999 has been CREDITED with GHS 500.00 on 06-JUN-2026. Desc: TRFR/FRM AKOSUA APPIAH. Total Available Balance: GHS 2,140.85.",
            "GCB" to "Acct: 1011********402 * Desc: EPAY/FRM KOFI ASARE * Amt: GHS 1,200.00 CR * Bal: GHS 4,350.20 * Date: 06-06-2026 * Ref: Inv 042.",
            "Fidelity" to "ALERT: Debit on Acct **9999. Amt: GHS 300.00. Desc: POS Withdrawal - Melcom Osu. Avail Bal: GHS 1,020.15. Date: 06-06-2026 14:32:10.",
            "CalBank" to "Acct: *******890 Trx: DEPOSIT Amt(GHS): 2,500.00 Desc: SALARY/JUN2026 Avail Bal(GHS): 5,890.40 Date: 06-06-2026.",
            "GhanaPay" to "GhanaPay Alert: You have received GHS 75.00 from 026****789 (ABENA SIKA). Wallet Balance: GHS 340.00. Ref: Contribution.",
            "TelecelCash" to "You have sent GHS 85.00 to ECG PREPAID. Fee: GHS 0.85. E-Levy: GHS 0.85. Current Telecel Cash Balance: GHS 233.80."
        )
        for ((sender, body) in cases) {
            val res = SmsParsingEngine.parseSms(userId, sender, body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
            assertTrue("Expected Matched for $sender but got $res", res is ParseOutcome.Matched)
        }
    }
}
