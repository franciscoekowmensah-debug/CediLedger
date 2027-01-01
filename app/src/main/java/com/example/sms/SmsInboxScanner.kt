package com.example.sms

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import com.example.data.local.CediLedgerDatabase
import com.example.data.model.TransactionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InboxScanSummary(
    val scannedCount: Int,
    val importedCount: Int,
    val feesSplitCount: Int,
    val flaggedReviewCount: Int,
    val blockedOtpCount: Int,
    val skippedDuplicateCount: Int,
    val errorMessage: String? = null,
    val ignoredPromoCount: Int = 0
)

object SmsInboxScanner {

    suspend fun scanInbox(
        context: Context,
        userId: String,
        lookbackDays: Int?
    ): InboxScanSummary = withContext(Dispatchers.IO) {
        val db = CediLedgerDatabase.getInstance(context)
        val ruleDao = db.parserRuleDao()
        val txDao = db.transactionDao()
        val settingsDao = db.userSettingsDao()

        val rules = ruleDao.getEnabledRules(userId)
        val settings = settingsDao.getSettings(userId)

        val uri: Uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        val minTimestamp = lookbackDays?.let {
            System.currentTimeMillis() - (it.toLong() * 86_400_000L)
        }
        val selection = if (minTimestamp != null) "${Telephony.Sms.DATE} >= ?" else null
        val selectionArgs = if (minTimestamp != null) arrayOf(minTimestamp.toString()) else null
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        var scanned = 0
        var imported = 0
        var feesSplit = 0
        var flagged = 0
        var blockedOtp = 0
        var ignoredPromo = 0
        var skippedDup = 0

        try {
            val cursor = context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            ) ?: return@withContext InboxScanSummary(
                scannedCount = 0,
                importedCount = 0,
                feesSplitCount = 0,
                flaggedReviewCount = 0,
                blockedOtpCount = 0,
                skippedDuplicateCount = 0,
                errorMessage = "Could not access SMS inbox."
            )

            cursor.use { c ->
                val addrIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)

                while (c.moveToNext()) {
                    val sender = if (addrIdx >= 0) c.getString(addrIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) c.getString(bodyIdx).orEmpty() else ""
                    val dateMillis = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()

                    if (sender.isBlank() || body.isBlank()) continue
                    scanned++

                    val outcome = SmsParsingEngine.parseSms(
                        userId = userId,
                        sender = sender,
                        body = body,
                        occurredAtMillis = dateMillis,
                        source = TransactionSource.SMS_BACKFILL,
                        rules = rules,
                        settings = settings
                    )

                    when (outcome) {
                        is ParseOutcome.BlockedOtp -> blockedOtp++
                        is ParseOutcome.IgnoredByRule -> ignoredPromo++
                        is ParseOutcome.IgnoredNonFinancial -> Unit
                        is ParseOutcome.Matched -> {
                            val fp = outcome.principal.smsFingerprint
                            if (fp != null && txDao.countByFingerprint(userId, fp) > 0) {
                                skippedDup++
                            } else {
                                txDao.upsertAll(outcome.allEntries)
                                imported++
                                if (outcome.feeEntry != null) feesSplit++
                                if (outcome.eLevyEntry != null) feesSplit++
                            }
                        }
                        is ParseOutcome.NeedsReview -> {
                            val fp = outcome.draft.smsFingerprint
                            if (fp != null && txDao.countByFingerprint(userId, fp) > 0) {
                                skippedDup++
                            } else {
                                txDao.upsert(outcome.draft)
                                flagged++
                            }
                        }
                    }
                }
            }

            if (settings != null) {
                settingsDao.upsert(settings.copy(lastInboxScanMillis = System.currentTimeMillis()))
            }

            InboxScanSummary(
                scannedCount = scanned,
                importedCount = imported,
                feesSplitCount = feesSplit,
                flaggedReviewCount = flagged,
                blockedOtpCount = blockedOtp,
                skippedDuplicateCount = skippedDup,
                ignoredPromoCount = ignoredPromo
            )
        } catch (e: SecurityException) {
            InboxScanSummary(0, 0, 0, 0, 0, 0, "SMS permission not granted.")
        } catch (e: Exception) {
            InboxScanSummary(0, 0, 0, 0, 0, 0, e.localizedMessage ?: "Inbox scan failed.")
        }
    }
}
