package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.data.local.CediLedgerDatabase
import com.example.data.model.TransactionSource
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        // Concatenate multi-part SMS alerts by sender
        val groupedBySender = messages.groupBy { it.displayOriginatingAddress.orEmpty() }
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeUid = try {
                    Firebase.auth.currentUser?.uid
                } catch (_: Exception) {
                    null
                } ?: "local"

                val db = CediLedgerDatabase.getInstance(context)
                val txDao = db.transactionDao()
                val ruleDao = db.parserRuleDao()
                val settingsDao = db.userSettingsDao()

                var rules = ruleDao.getEnabledRules(activeUid)
                if (rules.isEmpty()) {
                    rules = DefaultGhanaRules.buildDefaultRules(activeUid)
                }
                val settings = settingsDao.getSettings(activeUid)

                for ((sender, parts) in groupedBySender) {
                    val fullBody = parts.joinToString("") { it.displayMessageBody.orEmpty() }
                    val timestamp = parts.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
                    if (sender.isBlank() || fullBody.isBlank()) continue

                    val outcome = SmsParsingEngine.parseSms(
                        userId = activeUid,
                        sender = sender,
                        body = fullBody,
                        occurredAtMillis = timestamp,
                        source = TransactionSource.SMS_LIVE,
                        rules = rules,
                        settings = settings
                    )

                    when (outcome) {
                        is ParseOutcome.BlockedOtp -> {
                            Log.i(TAG, "Blocked OTP/auth SMS from $sender (keyword: ${outcome.matchedKeyword})")
                        }
                        is ParseOutcome.IgnoredByRule -> {
                            Log.i(TAG, "Ignored promotional/rule-matched SMS from $sender (rule: ${outcome.ruleUsed.patternName})")
                        }
                        is ParseOutcome.IgnoredNonFinancial -> Unit
                        is ParseOutcome.Matched -> {
                            val fp = outcome.principal.smsFingerprint
                            if (fp == null || txDao.countByFingerprint(activeUid, fp) == 0) {
                                txDao.upsertAll(outcome.allEntries)
                                Log.i(TAG, "Auto-captured ${outcome.allEntries.size} entries from $sender")
                            }
                        }
                        is ParseOutcome.NeedsReview -> {
                            val fp = outcome.draft.smsFingerprint
                            if (fp == null || txDao.countByFingerprint(activeUid, fp) == 0) {
                                txDao.upsert(outcome.draft)
                                Log.i(TAG, "Flagged unmatched financial SMS from $sender for review")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process incoming SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "CediLedgerSmsReceiver"
    }
}
