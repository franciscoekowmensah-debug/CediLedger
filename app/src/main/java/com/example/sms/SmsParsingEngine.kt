package com.example.sms

import com.example.data.local.ParserRuleEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.LedgerCategories
import com.example.data.model.MoneyFormatter
import com.example.data.model.RuleDirection
import com.example.data.model.SyncState
import com.example.data.model.TransactionSource
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import java.security.MessageDigest
import java.util.UUID
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class ParseTraceStep(
    val title: String,
    val detail: String,
    val passed: Boolean,
    val isWarning: Boolean = false
)

sealed interface ParseOutcome {
    data class Matched(
        val principal: TransactionEntity,
        val feeEntry: TransactionEntity?,
        val eLevyEntry: TransactionEntity?,
        val ruleUsed: ParserRuleEntity,
        val isSelfTransfer: Boolean,
        val extractedFields: Map<String, String>,
        val trace: List<ParseTraceStep>
    ) : ParseOutcome {
        val allEntries: List<TransactionEntity>
            get() = listOfNotNull(principal, feeEntry, eLevyEntry)
    }

    data class NeedsReview(
        val draft: TransactionEntity,
        val provider: FinancialProvider,
        val trace: List<ParseTraceStep>
    ) : ParseOutcome

    data class BlockedOtp(
        val matchedKeyword: String,
        val trace: List<ParseTraceStep>
    ) : ParseOutcome

    data class IgnoredByRule(
        val ruleUsed: ParserRuleEntity,
        val provider: FinancialProvider,
        val trace: List<ParseTraceStep>
    ) : ParseOutcome

    data class IgnoredNonFinancial(
        val sender: String,
        val trace: List<ParseTraceStep>
    ) : ParseOutcome
}

data class CompiledNamedPattern(
    val pattern: Pattern,
    val groupIndexByName: Map<String, Int>
)

object SmsParsingEngine {

    private val NAMED_GROUP_REGEX = Regex("\\(\\?<([a-zA-Z][a-zA-Z0-9]*)>")

    /**
     * Compiles a regex that may contain `(?<name>...)` named capturing groups into an
     * Android API 24+ safe Pattern by mapping group names to 1-based capture indices.
     */
    fun compileNamedPattern(rawRegex: String): CompiledNamedPattern {
        val names = mutableListOf<String>()
        val groupMap = mutableMapOf<String, Int>()
        val stripped = StringBuilder()

        var i = 0
        var groupIndex = 0
        var inCharClass = false
        while (i < rawRegex.length) {
            val ch = rawRegex[i]
            if (ch == '\\' && i + 1 < rawRegex.length) {
                stripped.append(ch).append(rawRegex[i + 1])
                i += 2
                continue
            }
            if (ch == '[') {
                inCharClass = true
                stripped.append(ch)
                i++
                continue
            }
            if (ch == ']') {
                inCharClass = false
                stripped.append(ch)
                i++
                continue
            }
            if (!inCharClass && ch == '(') {
                if (i + 2 < rawRegex.length && rawRegex[i + 1] == '?') {
                    // Check for named group (?<name>...)
                    if (rawRegex[i + 2] == '<' && i + 3 < rawRegex.length &&
                        rawRegex[i + 3] != '=' && rawRegex[i + 3] != '!'
                    ) {
                        val closeIdx = rawRegex.indexOf('>', i + 3)
                        if (closeIdx > i + 3) {
                            val name = rawRegex.substring(i + 3, closeIdx)
                            groupIndex++
                            groupMap[name.lowercase()] = groupIndex
                            names.add(name)
                            stripped.append('(')
                            i = closeIdx + 1
                            continue
                        }
                    }
                    // Non-capturing / lookaround / flag group like (?: (?! (?= (?i)
                    stripped.append(ch)
                    i++
                    continue
                } else {
                    groupIndex++
                    stripped.append(ch)
                    i++
                    continue
                }
            }
            stripped.append(ch)
            i++
        }

        val pattern = Pattern.compile(stripped.toString(), Pattern.DOTALL)
        return CompiledNamedPattern(pattern, groupMap)
    }

    fun validateRegex(rawRegex: String): Result<Unit> = try {
        if (rawRegex.isBlank()) {
            Result.failure(IllegalArgumentException("Regex pattern cannot be empty."))
        } else {
            compileNamedPattern(rawRegex)
            Result.success(Unit)
        }
    } catch (e: PatternSyntaxException) {
        Result.failure(IllegalArgumentException("Invalid regex syntax: ${e.description}"))
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun computeFingerprint(sender: String, body: String, occurredAtMillis: Long): String {
        // Bucket timestamp to 1-minute windows to avoid duplicate entries across slightly shifted timestamps
        val minuteBucket = occurredAtMillis / 60_000L
        val normalized = "${sender.trim().lowercase()}|$minuteBucket|${body.trim().replace(Regex("\\s+"), " ").lowercase()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun normalizeGhanaPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("233") && digits.length >= 12 -> digits
            digits.startsWith("0") && digits.length == 10 -> "233${digits.substring(1)}"
            else -> digits
        }
    }

    fun detectProviderFromSender(sender: String, rules: List<ParserRuleEntity>): FinancialProvider? {
        val clean = sender.trim().lowercase()
        if (clean.isEmpty()) return null

        // Check active rule aliases first
        for (rule in rules) {
            if (rule.senderAliases.any { alias ->
                    val a = alias.lowercase()
                    clean == a || clean.contains(a) || a.contains(clean)
                }
            ) {
                return rule.provider
            }
        }

        // Fall back to built-in provider sender aliases
        for (provider in FinancialProvider.entries) {
            if (provider == FinancialProvider.OTHER) continue
            if (provider.defaultSenders.any { alias ->
                    val a = alias.lowercase()
                    clean == a || clean.contains(a)
                }
            ) {
                return provider
            }
        }
        return null
    }

    /**
     * Removes standard bank/MoMo anti-fraud boilerplate disclaimers (e.g. "Stay alert. Never share
     * your PIN or OTP with anyone...") strictly for OTP scanning so legitimate transaction alerts
     * are not falsely blocked. Any message with an actual code/digits near OTP/PIN/code remains intact.
     */
    internal fun stripSecurityDisclaimers(body: String): String {
        val disclaimerPatterns = listOf(
            Regex("(?i)stay\\s+alert[.!]?\\s*"),
            Regex("(?i)(?:never|do\\s+not|don't)\\s+share\\s+(?:your|this)?\\s*(?:pin|otp|password|passcode|code|credentials)(?:\\s+(?:or|and|/)\\s*(?:your|this)?\\s*(?:pin|otp|password|passcode|code|credentials))*\\s+(?:with|to)\\s+anyone[^.]*(?:\\.|$)"),
            Regex("(?i)protect\\s+your\\s+personal\\s+information[.!]?"),
            Regex("(?i)(?:or\\s+)?click\\s+(?:on\\s+)?unknown\\s+links[.!]?")
        )
        var cleaned = body
        for (p in disclaimerPatterns) {
            cleaned = p.replace(cleaned, " ")
        }
        return cleaned
    }

    fun findOtpKeyword(body: String, keywords: List<String>): String? {
        val scanText = stripSecurityDisclaimers(body)
        val lower = scanText.lowercase()
        return keywords.firstOrNull { kw ->
            val clean = kw.trim().lowercase()
            if (clean.isEmpty()) return@firstOrNull false
            if (clean.length <= 4 && clean.all { it.isLetterOrDigit() }) {
                Regex("\\b${Regex.escape(clean)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(scanText)
            } else {
                lower.contains(clean)
            }
        }
    }

    fun detectSelfTransfer(
        body: String,
        counterparty: String?,
        settings: UserSettingsEntity?
    ): Boolean {
        if (settings == null) return false
        val haystack = "${body} ${counterparty.orEmpty()}".lowercase()
        val haystackDigits = haystack.filter { it.isDigit() }

        // Check phone numbers
        for (phone in settings.ownPhoneNumbers) {
            val norm = normalizeGhanaPhone(phone)
            val local = if (norm.startsWith("233") && norm.length == 12) "0${norm.substring(3)}" else norm
            if (norm.length >= 9 && (haystackDigits.contains(norm) || haystackDigits.contains(local))) {
                return true
            }
        }

        // Check account suffixes (e.g., 110, 5812)
        for (suffix in settings.ownAccountSuffixes) {
            val digits = suffix.filter { it.isDigit() }
            if (digits.length >= 3 && haystack.contains(digits)) {
                return true
            }
        }

        // Check own name aliases
        for (alias in settings.ownNameAliases) {
            if (alias.trim().length >= 3 && haystack.contains(alias.trim().lowercase())) {
                return true
            }
        }

        // Keyword fallback for explicit own-wallet transfers
        if (haystack.contains("self transfer") || haystack.contains("own account") || haystack.contains("bank to momo") || haystack.contains("momo to bank")) {
            return true
        }
        return false
    }

    fun inferCategory(
        type: TransactionType,
        counterparty: String?,
        reference: String?,
        body: String
    ): String {
        if (type == TransactionType.TRANSFER) return LedgerCategories.TRANSFERS
        val text = "${counterparty.orEmpty()} ${reference.orEmpty()} $body".lowercase()
        if (type == TransactionType.CREDIT) {
            return when {
                text.contains("salary") || text.contains("payroll") -> "Salary"
                text.contains("refund") || text.contains("reversal") -> "Refund"
                text.contains("interest") -> "Interest"
                text.contains("inv") || text.contains("invoice") || text.contains("client") || text.contains("epay") -> "Client Payment"
                text.contains("gift") || text.contains("contribution") -> "Gift"
                else -> "Business"
            }
        }
        return when {
            text.contains("melcom") || text.contains("shoprite") || text.contains("palace") ||
                text.contains("grocer") || text.contains("supermarket") || text.contains("market") -> "Groceries"
            text.contains("ecg") || text.contains("gwcl") || text.contains("water") ||
                text.contains("dstv") || text.contains("gotv") || text.contains("bill") ||
                text.contains("prepaid") -> "Bills & Utilities"
            text.contains("airtime") || text.contains("bundle") || text.contains("data") ||
                text.contains("mtn") && text.contains("top") -> "Airtime & Data"
            text.contains("uber") || text.contains("bolt") || text.contains("yango") ||
                text.contains("shell") || text.contains("total") || text.contains("goil") ||
                text.contains("fuel") || text.contains("transport") -> "Transport"
            text.contains("kfc") || text.contains("pizzaman") || text.contains("chickenman") ||
                text.contains("restaurant") || text.contains("cafe") || text.contains("lunch") ||
                text.contains("dinner") || text.contains("food") -> "Dining"
            text.contains("pharmacy") || text.contains("hospital") || text.contains("clinic") ||
                text.contains("health") || text.contains("ernest chemist") -> "Health"
            text.contains("rent") || text.contains("housing") -> "Rent & Housing"
            text.contains("school") || text.contains("tuition") || text.contains("university") -> "Education"
            else -> "Other"
        }
    }

    fun parseSms(
        userId: String,
        sender: String,
        body: String,
        occurredAtMillis: Long,
        source: TransactionSource,
        rules: List<ParserRuleEntity>,
        settings: UserSettingsEntity?
    ): ParseOutcome {
        val trace = mutableListOf<ParseTraceStep>()
        val activeRules = rules.filter { it.enabled }.sortedBy { it.priority }
        val otpKeywords = settings?.otpKeywords?.ifEmpty { LedgerCategories.defaultOtpKeywords }
            ?: LedgerCategories.defaultOtpKeywords

        // Step 1: OTP / Sensitive Auth Code Guard (ALWAYS runs BEFORE anything else!)
        val otpHit = findOtpKeyword(body, otpKeywords)
        if (otpHit != null) {
            trace.add(
                ParseTraceStep(
                    title = "OTP Safety Guard",
                    detail = "Blocked — detected sensitive keyword \"$otpHit\". Message is never saved or synced.",
                    passed = false
                )
            )
            return ParseOutcome.BlockedOtp(otpHit, trace)
        }
        trace.add(
            ParseTraceStep(
                title = "OTP Safety Guard",
                detail = "Clean — no OTP, PIN, or verification keywords found.",
                passed = true
            )
        )

        // Step 2: Financial Sender Recognition
        val provider = detectProviderFromSender(sender, activeRules)
        if (provider == null) {
            trace.add(
                ParseTraceStep(
                    title = "Sender Recognition",
                    detail = "Sender \"$sender\" did not match any known bank or MoMo alias.",
                    passed = false
                )
            )
            return ParseOutcome.IgnoredNonFinancial(sender, trace)
        }
        trace.add(
            ParseTraceStep(
                title = "Sender Recognition",
                detail = "Matched provider ${provider.displayName} (sender: \"$sender\").",
                passed = true
            )
        )

        // Step 3: Regex Matching (try matching provider rules first, then any enabled rule)
        val candidateRules = activeRules.filter { it.provider == provider }
        val fingerprint = computeFingerprint(sender, body, occurredAtMillis)

        for (rule in candidateRules) {
            val compiled = try {
                compileNamedPattern(rule.regexPattern)
            } catch (_: Exception) {
                trace.add(
                    ParseTraceStep(
                        title = "Rule \"${rule.patternName}\"",
                        detail = "Skipped due to invalid regex syntax.",
                        passed = false,
                        isWarning = true
                    )
                )
                continue
            }

            val matcher = compiled.pattern.matcher(body)
            if (!matcher.find()) continue

            if (rule.direction == RuleDirection.IGNORE) {
                trace.add(
                    ParseTraceStep(
                        title = "Ignore Rule Matched",
                        detail = "Ignored by \"${rule.patternName}\" — promotional or non-ledger SMS will not be saved or flagged for review.",
                        passed = true
                    )
                )
                return ParseOutcome.IgnoredByRule(
                    ruleUsed = rule,
                    provider = provider,
                    trace = trace
                )
            }

            fun group(name: String): String? {
                val idx = compiled.groupIndexByName[name.lowercase()] ?: return null
                return if (idx <= matcher.groupCount()) matcher.group(idx)?.trim()?.takeIf { it.isNotEmpty() } else null
            }

            val rawAmount = group("amount")
                ?: group("amount2")
                ?: (if (matcher.groupCount() >= 1) matcher.group(1)?.trim() else null)
            val amountPesewas = rawAmount?.let { MoneyFormatter.parseToPesewas(it) } ?: continue

            val rawFee = group("fee") ?: Regex(
                "(?i)(?:You\\s+were\\s+charged|Fee(?:\\s+charged)?|Charges?)\\s*:?\\s*(?:is\\s+)?(?:GHS|GH₵|₵)\\s?([\\d,]+(?:\\.\\d{1,2})?)"
            ).find(body)?.groupValues?.getOrNull(1)
            val feePesewas = rawFee?.let { MoneyFormatter.parseToPesewas(it) } ?: 0L

            val rawELevy = group("elevy") ?: Regex(
                "(?i)(?:Your\\s+)?(?:E-?Levy|Tax)(?:\\s+charge(?:d)?)?(?:\\s+is)?\\s*:?\\s*(?:GHS|GH₵|₵)\\s?([\\d,]+(?:\\.\\d{1,2})?)"
            ).find(body)?.groupValues?.getOrNull(1)
            val eLevyPesewas = rawELevy?.let { MoneyFormatter.parseToPesewas(it) } ?: 0L

            val rawBalance = group("balance") ?: Regex(
                "(?i)(?:Total\\s+)?(?:Current|Available|Avail|Wallet)?\\s*(?:Telecel\\s+Cash\\s+)?Bal(?:ance)?(?:\\(GHS\\))?(?:\\s+is)?\\s*:?\\s*(?:GHS|GH₵|₵)?\\s?([\\d,]+\\.\\d{2}|[\\d,]+)"
            ).find(body)?.groupValues?.getOrNull(1)
            val balancePesewas = rawBalance?.let { MoneyFormatter.parseToPesewas(it) }

            val counterparty = group("counterparty")
                ?.replace(Regex("\\s+successful$", RegexOption.IGNORE_CASE), "")
                ?.replace(Regex("\\s+"), " ")
                ?.replace(Regex("\\s+,"), ",")
                ?.trim()
                ?.take(150)

            val rawRef = group("ref")
                ?: Regex("(?i)(?:with\\s+transaction\\s+reference:|\\bRef(?:erence)?:)\\s*([^.]+?)(?=\\s+on\\s+\\d{4}-\\d{2}-\\d{2}|\\s*Avail(?:able)?\\s*Bal|\\s*Date:|\\.|$)")
                    .find(body)?.groupValues?.getOrNull(1)
                ?: Regex("(?i)_REF:\\s*([^\\s]+)").find(body)?.groupValues?.getOrNull(1)
            val reference = rawRef
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(150)

            val rawDirection = group("direction")?.uppercase()
            val resolvedType = when (rule.direction) {
                RuleDirection.DEBIT -> TransactionType.DEBIT
                RuleDirection.CREDIT -> TransactionType.CREDIT
                RuleDirection.IGNORE -> TransactionType.DEBIT // unreachable, returned above
                RuleDirection.AUTO -> when {
                    rawDirection in listOf("CREDITED", "CREDIT", "CR", "RECEIVED", "DEPOSIT") -> TransactionType.CREDIT
                    rawDirection in listOf("DEBITED", "DEBIT", "DR", "SENT", "TRANSFERRED", "PAID", "WITHDRAWAL") -> TransactionType.DEBIT
                    body.contains("received", ignoreCase = true) || body.contains("credited", ignoreCase = true) || body.contains("deposit", ignoreCase = true) -> TransactionType.CREDIT
                    else -> TransactionType.DEBIT
                }
            }

            val isSelfTransfer = detectSelfTransfer(body, counterparty, settings)
            val finalType = if (isSelfTransfer) TransactionType.TRANSFER else resolvedType

            trace.add(
                ParseTraceStep(
                    title = "Regex Matched",
                    detail = "Matched \"${rule.patternName}\" · Extracted GHS ${MoneyFormatter.formatPlainAmount(amountPesewas)}" +
                        (if (feePesewas > 0) " · Fee: ${MoneyFormatter.formatGhs(feePesewas)}" else "") +
                        (if (eLevyPesewas > 0) " · E-Levy: ${MoneyFormatter.formatGhs(eLevyPesewas)}" else ""),
                    passed = true
                )
            )

            if (isSelfTransfer) {
                trace.add(
                    ParseTraceStep(
                        title = "Self-Transfer Detection",
                        detail = "Matched your own phone/account/name — tagged as TRANSFER to prevent double-counting.",
                        passed = true,
                        isWarning = true
                    )
                )
            } else {
                trace.add(
                    ParseTraceStep(
                        title = "Self-Transfer Detection",
                        detail = "No match with your own identifiers — classified as ${finalType.name}.",
                        passed = true
                    )
                )
            }

            val now = System.currentTimeMillis()
            val parentId = UUID.randomUUID().toString()
            val category = inferCategory(finalType, counterparty, reference, body)
            val excerpt = body.trim().take(750)

            val principal = TransactionEntity(
                id = parentId,
                userId = userId,
                parentTransactionId = null,
                entryKind = EntryKind.PRINCIPAL,
                type = finalType,
                status = TransactionStatus.CONFIRMED,
                source = source,
                provider = provider,
                amountPesewas = amountPesewas,
                balanceAfterPesewas = balancePesewas,
                currency = "GHS",
                counterparty = counterparty ?: provider.displayName,
                category = category,
                reference = reference,
                note = null,
                smsSender = sender.take(75),
                sanitizedExcerpt = excerpt,
                smsFingerprint = fingerprint,
                occurredAtMillis = occurredAtMillis,
                updatedAtMillis = now,
                syncState = SyncState.PENDING,
                deletedFlag = false
            )

            val feeEntry = if (feePesewas > 0L) {
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    parentTransactionId = parentId,
                    entryKind = EntryKind.FEE,
                    type = TransactionType.DEBIT,
                    status = TransactionStatus.CONFIRMED,
                    source = source,
                    provider = provider,
                    amountPesewas = feePesewas,
                    balanceAfterPesewas = null,
                    currency = "GHS",
                    counterparty = "${provider.shortCode} Service Fee",
                    category = LedgerCategories.FEES_AND_ELEVY,
                    reference = reference,
                    note = "Auto-split from ${counterparty ?: provider.displayName}",
                    smsSender = sender.take(75),
                    sanitizedExcerpt = null,
                    smsFingerprint = "$fingerprint:fee",
                    occurredAtMillis = occurredAtMillis,
                    updatedAtMillis = now,
                    syncState = SyncState.PENDING,
                    deletedFlag = false
                )
            } else null

            val eLevyEntry = if (eLevyPesewas > 0L) {
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    parentTransactionId = parentId,
                    entryKind = EntryKind.E_LEVY,
                    type = TransactionType.DEBIT,
                    status = TransactionStatus.CONFIRMED,
                    source = source,
                    provider = provider,
                    amountPesewas = eLevyPesewas,
                    balanceAfterPesewas = null,
                    currency = "GHS",
                    counterparty = "E-Levy / Tax Charge",
                    category = LedgerCategories.FEES_AND_ELEVY,
                    reference = reference,
                    note = "Auto-split E-Levy from ${counterparty ?: provider.displayName}",
                    smsSender = sender.take(75),
                    sanitizedExcerpt = null,
                    smsFingerprint = "$fingerprint:elevy",
                    occurredAtMillis = occurredAtMillis,
                    updatedAtMillis = now,
                    syncState = SyncState.PENDING,
                    deletedFlag = false
                )
            } else null

            val extractedFields = buildMap {
                put("Provider", provider.displayName)
                put("Type", finalType.name)
                put("Amount", MoneyFormatter.formatGhs(amountPesewas))
                if (feePesewas > 0) put("Fee (Separate Entry)", MoneyFormatter.formatGhs(feePesewas))
                if (eLevyPesewas > 0) put("E-Levy (Separate Entry)", MoneyFormatter.formatGhs(eLevyPesewas))
                balancePesewas?.let { put("Balance After", MoneyFormatter.formatGhs(it)) }
                counterparty?.let { put("Counterparty", it) }
                reference?.let { put("Reference", it) }
                put("Category", category)
            }

            return ParseOutcome.Matched(
                principal = principal,
                feeEntry = feeEntry,
                eLevyEntry = eLevyEntry,
                ruleUsed = rule,
                isSelfTransfer = isSelfTransfer,
                extractedFields = extractedFields,
                trace = trace
            )
        }

        // Step 4: Fallback -> Financial sender recognized, but NO regex matched -> Needs Review!
        trace.add(
            ParseTraceStep(
                title = "Fallback Queue",
                detail = "No active regex matched this ${provider.displayName} alert. Flagged as Needs Review so nothing is dropped.",
                passed = false,
                isWarning = true
            )
        )

        // Best-effort amount hint for review triage
        val amountHint = Regex("(?i)(?:GHS|GH₵|₵)\\s?([\\d,]+(?:\\.\\d{1,2})?)")
            .find(body)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { MoneyFormatter.parseToPesewas(it) }
            ?: 0L

        val now = System.currentTimeMillis()
        val draft = TransactionEntity(
            id = UUID.randomUUID().toString(),
            userId = userId,
            parentTransactionId = null,
            entryKind = EntryKind.PRINCIPAL,
            type = if (body.contains("received", ignoreCase = true) || body.contains("credit", ignoreCase = true)) {
                TransactionType.CREDIT
            } else {
                TransactionType.DEBIT
            },
            status = TransactionStatus.NEEDS_REVIEW,
            source = source,
            provider = provider,
            amountPesewas = amountHint,
            balanceAfterPesewas = null,
            currency = "GHS",
            counterparty = provider.displayName,
            category = LedgerCategories.UNCATEGORIZED,
            reference = null,
            note = "Unmatched SMS format — tap to categorize or create a rule",
            smsSender = sender.take(75),
            sanitizedExcerpt = body.trim().take(750),
            smsFingerprint = fingerprint,
            occurredAtMillis = occurredAtMillis,
            updatedAtMillis = now,
            syncState = SyncState.PENDING,
            deletedFlag = false
        )

        return ParseOutcome.NeedsReview(draft = draft, provider = provider, trace = trace)
    }
}
