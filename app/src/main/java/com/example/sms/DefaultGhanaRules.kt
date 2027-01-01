package com.example.sms

import com.example.data.local.ParserRuleEntity
import com.example.data.model.FinancialProvider
import com.example.data.model.RuleDirection
import com.example.data.model.SyncState

data class SampleSms(
    val label: String,
    val sender: String,
    val provider: FinancialProvider,
    val body: String
)

object DefaultGhanaRules {

    fun buildDefaultRules(userId: String, now: Long = System.currentTimeMillis()): List<ParserRuleEntity> = listOf(
        // MTN MoMo - Payment / Transfer Sent
        ParserRuleEntity(
            id = "rule-mtn-payment-sent",
            userId = userId,
            provider = FinancialProvider.MTN_MOMO,
            senderAliasesPipe = "MobileMoney|MTN MoMo|MTNMoMo|MTN",
            patternName = "MTN MoMo Payment / Sent",
            regexPattern = "(?i)(?:Payment|Transfer) of GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) (?:made )?to (?<counterparty>[^.]+?)(?:\\.|$).*?(?:Fee(?: charged)?:?\\s?GHS\\s?(?<fee>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:(?:E-?Levy|Tax):?\\s?GHS\\s?(?<elevy>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:(?:Current|Available) Bal(?:ance)?:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?",
            direction = RuleDirection.DEBIT,
            sampleSms = "TrxId: 83920174821 - Payment of GHS 50.00 to SUPERMARKET LTD successful. Fee: GHS 0.50. E-Levy: GHS 0.50. Current Balance: GHS 152.28. Ref: Groceries.",
            enabled = true,
            builtIn = true,
            priority = 10,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // MTN MoMo - Received / Cash In
        ParserRuleEntity(
            id = "rule-mtn-received",
            userId = userId,
            provider = FinancialProvider.MTN_MOMO,
            senderAliasesPipe = "MobileMoney|MTN MoMo|MTNMoMo|MTN",
            patternName = "MTN MoMo Received / Cash In",
            regexPattern = "(?i)(?:Payment received|Cash In received|You have received)(?: for)? GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) from (?<counterparty>[^.]+?)(?:\\.|$).*?(?:(?:Current|Available) Bal(?:ance)?:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:Fee(?: charged)?:?\\s?GHS\\s?(?<fee>[\\d,]+\\.\\d{2}|[\\d,]+))?",
            direction = RuleDirection.CREDIT,
            sampleSms = "Cash In received for GHS 200.00 from BOYE TENNO ENTERPRISE. Current Balance GHS 202.80. Transaction ID: 50831423976. Fee charged: GHS 0.00.",
            enabled = true,
            builtIn = true,
            priority = 12,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // MTN MoMo - Cash Out
        ParserRuleEntity(
            id = "rule-mtn-cashout",
            userId = userId,
            provider = FinancialProvider.MTN_MOMO,
            senderAliasesPipe = "MobileMoney|MTN MoMo|MTNMoMo|MTN",
            patternName = "MTN MoMo Cash Out",
            regexPattern = "(?i)Cash Out made for GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)(?: to (?<counterparty>[^.]+?))?(?:\\.|$).*?(?:Fee(?: charged)?:?\\s?GHS\\s?(?<fee>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:(?:Current|Available) Bal(?:ance)?:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?",
            direction = RuleDirection.DEBIT,
            sampleSms = "Cash Out made for GHS 120.00 to AMA K. ENTERPRISE. Fee charged: GHS 1.20. Current Balance: GHS 430.50. Transaction ID: 98123456112.",
            enabled = true,
            builtIn = true,
            priority = 14,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // TelecelCash - Received
        ParserRuleEntity(
            id = "rule-telecel-received",
            userId = userId,
            provider = FinancialProvider.TELECEL_CASH,
            senderAliasesPipe = "TelecelCash|Telecel|Vodafone|VodaCash|TCash",
            patternName = "TelecelCash Received",
            regexPattern = "(?i)You have received GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) from (?<counterparty>.+?)(?:\\s+with transaction reference:\\s?(?<ref>.+?))?(?:\\s+on\\s+\\d{4}-\\d{2}-\\d{2}|\\.)",
            direction = RuleDirection.CREDIT,
            sampleSms = "0000015890726686 Confirmed. You have received GHS1,000.00 from MTN MOBILE MONEY with transaction reference: Transfer From: 233244875768-FRANCISEKOWYEBOAHMENSAH on 2026-12-30 at 09:19:57. Your Telecel Cash balance is GHS1,000.60..Stay alert. Never share your PIN or OTP with anyone or click unknown links. Protect your personal information.",
            enabled = true,
            builtIn = true,
            priority = 20,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // TelecelCash - Sent / Paid (supports both "sent GHS X to" and "GHS X sent to")
        ParserRuleEntity(
            id = "rule-telecel-sent",
            userId = userId,
            provider = FinancialProvider.TELECEL_CASH,
            senderAliasesPipe = "TelecelCash|Telecel|Vodafone|VodaCash|TCash",
            patternName = "TelecelCash Sent / Payment",
            regexPattern = "(?i)(?:(?:sent|paid)\\s+GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)|GHS\\s?(?<amount2>[\\d,]+\\.\\d{2}|[\\d,]+)\\s+(?:sent|paid))\\s+to\\s+(?<counterparty>.+?)(?:\\s+on\\s+\\d{4}-\\d{2}-\\d{2}|\\.(?:\\s|$)|$)",
            direction = RuleDirection.DEBIT,
            sampleSms = "0000015898714287 Confirmed. GHS62.00 sent to 0207930935 MENSAH FRANCIS EKOW YEBOAH on GHANAPAY on 2026-12-30 at 20:19:21. Your Telecel Cash balance is GHS837.23. You were charged GHS0.37. Your E-levy charge is GHS0.00.Reference: savee.",
            enabled = true,
            builtIn = true,
            priority = 22,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // TelecelCash - Agent Withdrawal
        ParserRuleEntity(
            id = "rule-telecel-withdrawn",
            userId = userId,
            provider = FinancialProvider.TELECEL_CASH,
            senderAliasesPipe = "TelecelCash|Telecel|Vodafone|VodaCash|TCash",
            patternName = "TelecelCash Withdrawal",
            regexPattern = "(?i)(?:You have\\s+)?withdrawn\\s+GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)\\s+from\\s+(?<counterparty>.+?)(?:\\s+on\\s+\\d{4}-\\d{2}-\\d{2}|\\.(?:\\s|$)|$)",
            direction = RuleDirection.DEBIT,
            sampleSms = "0000015898619643 Confirmed. You have withdrawn GHS100.00 from G53672 - FRESH MIRACLE PHOTOS on 2026-12-30 at 20:12:34. Your Telecel Cash balance is GHS899.60.",
            enabled = true,
            builtIn = true,
            priority = 24,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // GTBank - Compact Acct/Amt/CR/DR Alert
        ParserRuleEntity(
            id = "rule-gtbank-acct-alert",
            userId = userId,
            provider = FinancialProvider.GTBANK,
            senderAliasesPipe = "GTBank|GTB|GTBankGH|GTB Alert",
            patternName = "GTBank Acct CR/DR Alert",
            regexPattern = "(?i)Acct:\\s*\\S*?\\s*Amt:\\s*(?:GHS|GH₵|₵)\\s?(?<amount>[\\d,]+(?:\\.\\d{1,2})?)\\s+(?<direction>CR|DR|CREDIT|DEBIT)\\s*Desc:\\s*(?<counterparty>.+?)(?=\\s*Avail(?:able)?\\s*Bal|\\s*Bal(?:ance)?:|\\s*Date:|$)",
            direction = RuleDirection.AUTO,
            sampleSms = "Acct: 1********6503Amt: GHS 500  CR Desc: 692219906543_**/_GIP_SAVEEE _REF:692219906543_30/12/26 20:23:24 865-81Avail Bal: GHS 1741.32Date: 2026-12-30 8:23:25 PM",
            enabled = true,
            builtIn = true,
            priority = 28,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // GTBank - Credit & Debit (Verbose)
        ParserRuleEntity(
            id = "rule-gtbank-alert",
            userId = userId,
            provider = FinancialProvider.GTBANK,
            senderAliasesPipe = "GTBank|GTB|GTBankGH|GTB Alert",
            patternName = "GTBank Credit / Debit Alert",
            regexPattern = "(?i)has been (?<direction>CREDITED|DEBITED) with GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+).*?Desc:\\s?(?<counterparty>[^.]+?)(?:\\.|$).*?(?:Available Balance:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?",
            direction = RuleDirection.AUTO,
            sampleSms = "Dear Customer, your a/c 203********110 has been CREDITED with GHS 500.00 on 06-JUN-2026. Desc: TRFR/FRM AKOSUA APPIAH. Total Available Balance: GHS 2,140.85. Thank you for banking with GTBank.",
            enabled = true,
            builtIn = true,
            priority = 30,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // GhanaPay - Received / Transferred / Sent / Paid
        ParserRuleEntity(
            id = "rule-ghanapay-alert",
            userId = userId,
            provider = FinancialProvider.GHANAPAY,
            senderAliasesPipe = "GhanaPay|GHANAPAY|GHPay",
            patternName = "GhanaPay Wallet Alert",
            regexPattern = "(?i)(?<direction>received|transferred|sent|paid)\\s+GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)\\s+(?:from|to):?\\s*(?<counterparty>.+?)\\.(?:\\s|$)",
            direction = RuleDirection.AUTO,
            sampleSms = "You have received GHS 62.00 from: 2332****935 , TELECEL CASH. Ref: savee . Transaction ID: 636420196805. Balance: GHS 200.06.",
            enabled = true,
            builtIn = true,
            priority = 40,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // GCB Bank
        ParserRuleEntity(
            id = "rule-gcb-alert",
            userId = userId,
            provider = FinancialProvider.GCB,
            senderAliasesPipe = "GCB|GCB Bank|GCBBank|G-Money",
            patternName = "GCB Account Alert",
            regexPattern = "(?i)Desc:\\s?(?<counterparty>[^*]+?)\\s?\\*\\s?Amt:\\s?GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)\\s?(?<direction>CR|DR).*?Bal:\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+)",
            direction = RuleDirection.AUTO,
            sampleSms = "Acct: 1011********402 * Desc: EPAY/FRM KOFI ASARE * Amt: GHS 1,200.00 CR * Bal: GHS 4,350.20 * Date: 06-06-2026 * Ref: Inv 042.",
            enabled = true,
            builtIn = true,
            priority = 50,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // Fidelity Bank
        ParserRuleEntity(
            id = "rule-fidelity-alert",
            userId = userId,
            provider = FinancialProvider.FIDELITY,
            senderAliasesPipe = "Fidelity|FidelityBank|FidelityGH",
            patternName = "Fidelity Bank Alert",
            regexPattern = "(?i)(?<direction>Debit|Credit) on Acct\\s+\\S+\\.\\s+Amt:\\s?GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)\\.\\s+Desc:\\s?(?<counterparty>[^.]+?)\\.\\s+Avail Bal:\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+)",
            direction = RuleDirection.AUTO,
            sampleSms = "ALERT: Debit on Acct **5812. Amt: GHS 300.00. Desc: POS Withdrawal - Melcom Osu. Avail Bal: GHS 1,020.15. Date: 06-06-2026 14:32:10.",
            enabled = true,
            builtIn = true,
            priority = 60,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
        // CalBank
        ParserRuleEntity(
            id = "rule-calbank-alert",
            userId = userId,
            provider = FinancialProvider.CALBANK,
            senderAliasesPipe = "CalBank|CAL Bank|CalBankPLC",
            patternName = "CalBank Account Alert",
            regexPattern = "(?i)Trx:\\s?(?<direction>DEPOSIT|CREDIT|WITHDRAWAL|DEBIT|TRANSFER)\\s+Amt\\(GHS\\):\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+)\\s+Desc:\\s?(?<counterparty>\\S+).*?Avail Bal\\(GHS\\):\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+)",
            direction = RuleDirection.AUTO,
            sampleSms = "Acct: *******890 Trx: DEPOSIT Amt(GHS): 2,500.00 Desc: SALARY/JUN2026 Avail Bal(GHS): 5,890.40 Date: 06-06-2026.",
            enabled = true,
            builtIn = true,
            priority = 70,
            updatedAtMillis = now,
            syncState = SyncState.PENDING
        ),
    )

    // Unmodified legacy built-in regex strings that should auto-upgrade for existing installs
    val legacyRegexByRuleId: Map<String, Set<String>> = mapOf(
        "rule-telecel-received" to setOf(
            "(?i)You have received GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) from (?<counterparty>[^.]+?)(?:\\.|$).*?(?:Reference:\\s?(?<ref>[^.]+?)(?:\\.|$))?.*?(?:Balance:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?"
        ),
        "rule-telecel-sent" to setOf(
            "(?i)(?:sent|paid) GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) to (?<counterparty>[^.]+?)(?:\\.|$).*?(?:Fee:?\\s?GHS\\s?(?<fee>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:(?:E-?Levy|Tax):?\\s?GHS\\s?(?<elevy>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:Balance:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?"
        ),
        "rule-ghanapay-alert" to setOf(
            "(?i)(?<direction>received|sent|paid) GHS\\s?(?<amount>[\\d,]+\\.\\d{2}|[\\d,]+) (?:from|to) (?<counterparty>[^.]+?)(?:\\.|$).*?(?:Wallet Balance:?\\s?GHS\\s?(?<balance>[\\d,]+\\.\\d{2}|[\\d,]+))?.*?(?:Ref:?\\s?(?<ref>[^.]+?)(?:\\.|$))?"
        )
    )

    val sampleMessages: List<SampleSms> = listOf(
        SampleSms(
            label = "MTN MoMo + Fee & E-Levy",
            sender = "MobileMoney",
            provider = FinancialProvider.MTN_MOMO,
            body = "TrxId: 83920174821 - Payment of GHS 125.00 to MELCOM OSU successful. Fee: GHS 1.25. E-Levy: GHS 1.25. Current Balance: GHS 842.50. Ref: Groceries."
        ),
        SampleSms(
            label = "GTBank Credit",
            sender = "GTBank",
            provider = FinancialProvider.GTBANK,
            body = "Dear Customer, your a/c 203********110 has been CREDITED with GHS 1,500.00 on 30-DEC-2026. Desc: TRFR/FRM KWAME OWUSU. Total Available Balance: GHS 4,240.85. Thank you for banking with GTBank."
        ),
        SampleSms(
            label = "TelecelCash Bill Pay",
            sender = "TelecelCash",
            provider = FinancialProvider.TELECEL_CASH,
            body = "You have sent GHS 90.00 to ECG PREPAID. Fee: GHS 0.90. E-Levy: GHS 0.90. Current Telecel Cash Balance: GHS 318.20. Ref ID: TC-77120411."
        ),
        SampleSms(
            label = "Fidelity POS Debit",
            sender = "Fidelity",
            provider = FinancialProvider.FIDELITY,
            body = "ALERT: Debit on Acct **5812. Amt: GHS 240.00. Desc: POS Withdrawal - Shoprite Accra Mall. Avail Bal: GHS 1,180.15. Date: 30-12-2026 16:40:10."
        ),
        SampleSms(
            label = "GCB Credit",
            sender = "GCB",
            provider = FinancialProvider.GCB,
            body = "Acct: 1011********402 * Desc: EPAY/FRM AMA MENSAH * Amt: GHS 800.00 CR * Bal: GHS 3,450.20 * Date: 30-12-2026 * Ref: Design Work."
        ),
        SampleSms(
            label = "GhanaPay Transfer",
            sender = "GhanaPay",
            provider = FinancialProvider.GHANAPAY,
            body = "GhanaPay Alert: You have received GHS 75.00 from 026****789 (ABENA SIKA). Wallet Balance: GHS 415.00. Ref: Contribution. Trx ID: GP-8839201."
        ),
        SampleSms(
            label = "CalBank Deposit",
            sender = "CalBank",
            provider = FinancialProvider.CALBANK,
            body = "Acct: *******890 Trx: DEPOSIT Amt(GHS): 3,200.00 Desc: SALARY/DEC2026 Avail Bal(GHS): 6,590.40 Date: 28-12-2026."
        ),
        SampleSms(
            label = "OTP Block Test",
            sender = "GTBank",
            provider = FinancialProvider.GTBANK,
            body = "Your GTBank OTP verification code is 482910. Do not share this PIN or code with anyone."
        ),
        SampleSms(
            label = "Unknown Format (Review)",
            sender = "MobileMoney",
            provider = FinancialProvider.MTN_MOMO,
            body = "MoMo Promo Alert: Special merchant settlement GHS 45.00 processed on wallet. Check app for statement."
        )
    )
}
