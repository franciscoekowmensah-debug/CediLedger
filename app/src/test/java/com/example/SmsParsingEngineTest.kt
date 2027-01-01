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

    @Test
    fun telecelCashRealWorldFormatsParseAndIgnoreSecurityDisclaimer() {
        // 1. Received with anti-fraud disclaimer containing "PIN or OTP"
        val received = "0000015890726686 Confirmed. You have received GHS1,000.00 from MTN MOBILE MONEY with transaction reference: Transfer From: 233244875768-FRANCISEKOWYEBOAHMENSAH on 2026-12-30 at 09:19:57. Your Telecel Cash balance is GHS1,000.60..Stay alert. Never share your PIN or OTP with anyone or click unknown links. Protect your personal information."
        val r1 = SmsParsingEngine.parseSms(userId, "TelecelCash", received, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for Telecel received but got $r1", r1 is ParseOutcome.Matched)
        val m1 = r1 as ParseOutcome.Matched
        assertEquals(FinancialProvider.TELECEL_CASH, m1.principal.provider)
        assertEquals(TransactionType.CREDIT, m1.principal.type)
        assertEquals(100000L, m1.principal.amountPesewas)
        assertEquals(100060L, m1.principal.balanceAfterPesewas)
        assertEquals("MTN MOBILE MONEY", m1.principal.counterparty)
        assertEquals("Transfer From: 233244875768-FRANCISEKOWYEBOAHMENSAH", m1.principal.reference)

        // 2. Sent to GhanaPay with "You were charged GHS0.37" & "Your E-levy charge is GHS0.00"
        val sentGhanaPay = "0000015898714287 Confirmed. GHS62.00 sent to 0207930935 MENSAH FRANCIS EKOW YEBOAH  on GHANAPAY on 2026-12-30 at 20:19:21. Your Telecel Cash balance is GHS837.23. You were charged GHS0.37. Your E-levy charge is GHS0.00. Sending money from Telecel Cash to Telecel Cash remains FREE on the Telecel Play App. Download the App https://telecel.me/TelecelPlayApp and continue to enjoy the convenience.Reference: savee. Sendi k3k3!"
        val r2 = SmsParsingEngine.parseSms(userId, "TelecelCash", sentGhanaPay, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for Telecel GhanaPay sent but got $r2", r2 is ParseOutcome.Matched)
        val m2 = r2 as ParseOutcome.Matched
        assertEquals(TransactionType.DEBIT, m2.principal.type)
        assertEquals(6200L, m2.principal.amountPesewas)
        assertEquals(83723L, m2.principal.balanceAfterPesewas)
        assertEquals("savee", m2.principal.reference)
        assertEquals(37L, m2.feeEntry?.amountPesewas)
        assertEquals(null, m2.eLevyEntry)

        // 3. Sent to MTN MoMo
        val sentMtn = "0000015843895455 Confirmed. GHS72.00 sent to 0243367425 - HARRIET YEBOAH MENSAH on MTN MOBILE MONEY on 2026-12-26 at 11:10:01. Your Telecel Cash balance is GHS111.60. You were charged GHS0.43. Your E-levy charge is GHS0.00. Sending money from Telecel Cash to Telecel Cash remains FREE on the Telecel Play App. Download the App https://telecel.me/TelecelPlayApp and continue to enjoy the convenience.Reference: Tithe. Sendi k3k3!"
        val r3 = SmsParsingEngine.parseSms(userId, "TelecelCash", sentMtn, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for Telecel MTN sent but got $r3", r3 is ParseOutcome.Matched)
        val m3 = r3 as ParseOutcome.Matched
        assertEquals(7200L, m3.principal.amountPesewas)
        assertEquals(11160L, m3.principal.balanceAfterPesewas)
        assertEquals("Tithe", m3.principal.reference)
        assertEquals(43L, m3.feeEntry?.amountPesewas)

        // 4. Agent Withdrawal
        val withdrawn = "0000015898619643 Confirmed. You have withdrawn GHS100.00 from G53672 - FRESH   MIRACLE  PHOTOS on 2026-12-30 at 20:12:34. Your Telecel Cash balance is GHS899.60."
        val r4 = SmsParsingEngine.parseSms(userId, "TelecelCash", withdrawn, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for Telecel withdrawal but got $r4", r4 is ParseOutcome.Matched)
        val m4 = r4 as ParseOutcome.Matched
        assertEquals(TransactionType.DEBIT, m4.principal.type)
        assertEquals(10000L, m4.principal.amountPesewas)
        assertEquals(89960L, m4.principal.balanceAfterPesewas)
        assertEquals("G53672 - FRESH MIRACLE PHOTOS", m4.principal.counterparty)
    }

    @Test
    fun gtBankCompactAcctFormatParsesCleanly() {
        val body = "Acct: 1********6503Amt: GHS 500  CR Desc: 692219906543_**/_GIP_SAVEEE _REF:692219906543_30/12/26 20:23:24 865-81Avail Bal: GHS 1741.32Date: 2026-12-30 8:23:25 PM"
        val res = SmsParsingEngine.parseSms(userId, "GTBank", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for GTBank compact alert but got $res", res is ParseOutcome.Matched)
        val m = res as ParseOutcome.Matched
        assertEquals(FinancialProvider.GTBANK, m.principal.provider)
        assertEquals(TransactionType.CREDIT, m.principal.type)
        assertEquals(50000L, m.principal.amountPesewas)
        assertEquals(174132L, m.principal.balanceAfterPesewas)
        assertTrue(m.principal.counterparty!!.contains("GIP_SAVEEE"))
        assertEquals("692219906543_30/12/26", m.principal.reference)
    }

    @Test
    fun realOtpWithDisclaimerIsStillBlocked() {
        val body = "Never share your OTP 482910 with anyone. It expires in 5 minutes."
        val res = SmsParsingEngine.parseSms(userId, "TelecelCash", body, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected BlockedOtp for real OTP containing digits but got $res", res is ParseOutcome.BlockedOtp)
    }

    @Test
    fun ghanaPayReceivedAndTransferredFormatsParseCleanly() {
        val received = "You have received GHS 62.00 from: 2332****935 , TELECEL CASH. Ref: savee . Transaction ID: 636420196805. Balance: GHS 200.06."
        val r1 = SmsParsingEngine.parseSms(userId, "GhanaPay", received, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for GhanaPay received but got $r1", r1 is ParseOutcome.Matched)
        val m1 = r1 as ParseOutcome.Matched
        assertEquals(FinancialProvider.GHANAPAY, m1.principal.provider)
        assertEquals(TransactionType.CREDIT, m1.principal.type)
        assertEquals(6200L, m1.principal.amountPesewas)
        assertEquals(20006L, m1.principal.balanceAfterPesewas)
        assertEquals("2332****935, TELECEL CASH", m1.principal.counterparty)
        assertEquals("savee", m1.principal.reference)

        val transferred = "You have transferred GHS 58.00 to 0598552568 MTN MOBILE MONEY. Ref: provisions. Transaction ID: 636210594502. Balance: GHS 138.06."
        val r2 = SmsParsingEngine.parseSms(userId, "GhanaPay", transferred, 1700000000000L, TransactionSource.SMS_LIVE, rules, settings)
        assertTrue("Expected Matched for GhanaPay transferred but got $r2", r2 is ParseOutcome.Matched)
        val m2 = r2 as ParseOutcome.Matched
        assertEquals(FinancialProvider.GHANAPAY, m2.principal.provider)
        assertEquals(TransactionType.DEBIT, m2.principal.type)
        assertEquals(5800L, m2.principal.amountPesewas)
        assertEquals(13806L, m2.principal.balanceAfterPesewas)
        assertEquals("0598552568 MTN MOBILE MONEY", m2.principal.counterparty)
        assertEquals("provisions", m2.principal.reference)
    }

    @Test
    fun ignoreRuleSkipsPromotionalMessagesWithoutAmount() {
        val ignoreRule = com.example.data.local.ParserRuleEntity(
            id = "rule-promo-ignore",
            userId = userId,
            provider = FinancialProvider.MTN_MOMO,
            senderAliasesPipe = "MobileMoney|MTN MoMo",
            patternName = "Ignore MoMo Promos",
            regexPattern = "(?i)promo|bonus|win\\s+big|discount",
            direction = com.example.data.model.RuleDirection.IGNORE,
            enabled = true,
            builtIn = false,
            priority = 5
        )
        val promoSms = "MoMo Promo Alert: Special merchant cashback bonus on your next transfer!"
        val res = SmsParsingEngine.parseSms(
            userId,
            "MobileMoney",
            promoSms,
            1700000000000L,
            TransactionSource.SMS_LIVE,
            rules + ignoreRule,
            settings
        )
        assertTrue("Expected IgnoredByRule but got $res", res is ParseOutcome.IgnoredByRule)
        assertEquals("rule-promo-ignore", (res as ParseOutcome.IgnoredByRule).ruleUsed.id)
    }
}
