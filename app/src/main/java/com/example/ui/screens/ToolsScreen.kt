package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ParserRuleEntity
import com.example.data.model.LedgerCategories
import com.example.data.model.MoneyFormatter
import com.example.data.model.RuleDirection
import com.example.sms.DefaultGhanaRules
import com.example.sms.ParseOutcome
import com.example.sms.ParseTraceStep
import com.example.ui.LedgerUiState
import com.example.ui.components.MiniPill
import com.example.ui.components.ProviderBadge
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors

@Composable
fun ToolsScreen(
    state: LedgerUiState,
    userEmail: String?,
    smsPermissionGranted: Boolean,
    initialTab: Int = 0,
    onRequestSmsPermission: () -> Unit,
    onScanInbox: (Int?) -> Unit,
    onTestSms: (String, String) -> Unit,
    onSaveParsedOutcome: () -> Unit,
    onClearParsePreview: () -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (ParserRuleEntity) -> Unit,
    onToggleRule: (ParserRuleEntity, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onResetDefaultRules: () -> Unit,
    onSaveSettings: (List<String>, List<String>, List<String>, List<String>) -> Unit,
    onSyncCloud: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onShareWebDashboard: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val tabs = listOf("Tester", "Rules", "Safety & Sync")

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("tools_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> SmsPasteTesterTab(
                lastOutcome = state.lastParseOutcome,
                onTestSms = onTestSms,
                onSaveParsed = onSaveParsedOutcome,
                onClearPreview = onClearParsePreview
            )
            1 -> RegexRulesTab(
                rules = state.rules,
                onAddRule = onAddRule,
                onEditRule = onEditRule,
                onToggleRule = onToggleRule,
                onDeleteRule = onDeleteRule,
                onResetDefaults = onResetDefaultRules
            )
            2 -> SafetyAndSyncTab(
                state = state,
                userEmail = userEmail,
                smsPermissionGranted = smsPermissionGranted,
                onRequestSmsPermission = onRequestSmsPermission,
                onScanInbox = onScanInbox,
                onSaveSettings = onSaveSettings,
                onSyncCloud = onSyncCloud,
                onExportCsv = onExportCsv,
                onExportJson = onExportJson,
                onShareWebDashboard = onShareWebDashboard,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun SmsPasteTesterTab(
    lastOutcome: ParseOutcome?,
    onTestSms: (String, String) -> Unit,
    onSaveParsed: () -> Unit,
    onClearPreview: () -> Unit
) {
    var sender by remember { mutableStateOf("MobileMoney") }
    var body by remember { mutableStateOf("") }
    val ledgerColors = LocalLedgerColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SMS Paste Tester",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Test real Ghana bank/MoMo alerts against your OTP guard, regex rules, fee splitter, and self-transfer rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Realistic Sample Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tap a realistic sample alert:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DefaultGhanaRules.sampleMessages.forEach { sample ->
                        AssistChip(
                            onClick = {
                                sender = sample.sender
                                body = sample.body
                                onTestSms(sample.sender, sample.body)
                            },
                            label = { Text(sample.label, maxLines = 1) },
                            modifier = Modifier.testTag("sample_${sample.label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text("Sender ID") },
                placeholder = { Text("MobileMoney, GTBank, TelecelCash, GCB…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tester_sender_input")
            )
        }

        item {
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Raw SMS Message") },
                placeholder = { Text("Paste a bank or Mobile Money SMS alert here…") },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tester_body_input")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onTestSms(sender, body) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tester_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Parser")
                }
                if (body.isNotEmpty() || lastOutcome != null) {
                    OutlinedButton(
                        onClick = {
                            body = ""
                            onClearPreview()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // Result Trace Card
        if (lastOutcome != null) {
            item {
                AnimatedVisibility(visible = true) {
                    val (headerTitle, headerBg, headerFg) = when (lastOutcome) {
                        is ParseOutcome.Matched -> Triple(
                            if (lastOutcome.isSelfTransfer) "Matched · Self-Transfer" else "Matched · Ready to Save",
                            ledgerColors.incomeContainer,
                            ledgerColors.income
                        )
                        is ParseOutcome.NeedsReview -> Triple(
                            "Needs Review (Fallback)",
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.secondary
                        )
                        is ParseOutcome.BlockedOtp -> Triple(
                            "Blocked by OTP Safety Guard",
                            ledgerColors.expenseContainer,
                            ledgerColors.expense
                        )
                        is ParseOutcome.IgnoredByRule -> Triple(
                            "Ignored · Rule \"${lastOutcome.ruleUsed.patternName}\"",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        is ParseOutcome.IgnoredNonFinancial -> Triple(
                            "Ignored · Non-Financial Sender",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tester_result_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, headerFg.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = headerBg
                            ) {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = headerFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            // Step-by-step trace
                            val trace = when (lastOutcome) {
                                is ParseOutcome.Matched -> lastOutcome.trace
                                is ParseOutcome.NeedsReview -> lastOutcome.trace
                                is ParseOutcome.BlockedOtp -> lastOutcome.trace
                                is ParseOutcome.IgnoredByRule -> lastOutcome.trace
                                is ParseOutcome.IgnoredNonFinancial -> lastOutcome.trace
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                trace.forEach { step -> TraceRow(step) }
                            }

                            // Extracted fields
                            if (lastOutcome is ParseOutcome.Matched) {
                                HorizontalDivider()
                                Text(
                                    text = "Extracted Ledger Fields (${lastOutcome.allEntries.size} ${if (lastOutcome.allEntries.size == 1) "entry" else "entries"})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    lastOutcome.extractedFields.forEach { (k, v) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = k,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = v,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = JetBrainsMono
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (lastOutcome is ParseOutcome.Matched || lastOutcome is ParseOutcome.NeedsReview) {
                                Button(
                                    onClick = onSaveParsed,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tester_save_to_ledger_button")
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (lastOutcome is ParseOutcome.Matched) {
                                            "Save ${lastOutcome.allEntries.size} ${if (lastOutcome.allEntries.size == 1) "Entry" else "Entries"} to Ledger"
                                        } else {
                                            "Save to Needs Review Queue"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TraceRow(step: ParseTraceStep) {
    val ledgerColors = LocalLedgerColors.current
    val (icon, tint) = when {
        step.isWarning -> Icons.Rounded.WarningAmber to MaterialTheme.colorScheme.secondary
        step.passed -> Icons.Rounded.CheckCircle to ledgerColors.income
        else -> Icons.Rounded.ErrorOutline to ledgerColors.expense
    }
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp).padding(top = 1.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = step.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = step.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RegexRulesTab(
    rules: List<ParserRuleEntity>,
    onAddRule: () -> Unit,
    onEditRule: (ParserRuleEntity) -> Unit,
    onToggleRule: (ParserRuleEntity, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onResetDefaults: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Regex Rules (${rules.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Supports named groups: amount, fee, elevy, balance, counterparty, ref, direction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddRule,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rules_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Rule")
                }
                OutlinedButton(
                    onClick = onResetDefaults,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("rules_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Defaults")
                }
            }
        }

        items(rules, key = { it.id }) { rule ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProviderBadge(provider = rule.provider, size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = rule.patternName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                MiniPill(
                                    text = rule.direction.name,
                                    bg = if (rule.direction == RuleDirection.IGNORE) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    fg = if (rule.direction == RuleDirection.IGNORE) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            Text(
                                text = "Senders: ${rule.senderAliases.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleRule(rule, it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = rule.regexPattern,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { onEditRule(rule) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                        if (!rule.builtIn) {
                            TextButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyAndSyncTab(
    state: LedgerUiState,
    userEmail: String?,
    smsPermissionGranted: Boolean,
    onRequestSmsPermission: () -> Unit,
    onScanInbox: (Int?) -> Unit,
    onSaveSettings: (List<String>, List<String>, List<String>, List<String>) -> Unit,
    onSyncCloud: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onShareWebDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    val settings = state.settings

    var phonesText by remember(settings?.userId, settings?.ownPhoneNumbersPipe) {
        mutableStateOf(settings?.ownPhoneNumbers?.joinToString(", ").orEmpty())
    }
    var accountsText by remember(settings?.userId, settings?.ownAccountSuffixesPipe) {
        mutableStateOf(settings?.ownAccountSuffixes?.joinToString(", ").orEmpty())
    }
    var namesText by remember(settings?.userId, settings?.ownNameAliasesPipe) {
        mutableStateOf(settings?.ownNameAliases?.joinToString(", ").orEmpty())
    }
    var otpText by remember(settings?.userId, settings?.otpKeywordsPipe) {
        mutableStateOf(
            settings?.otpKeywords?.ifEmpty { LedgerCategories.defaultOtpKeywords }?.joinToString(", ")
                ?: LedgerCategories.defaultOtpKeywords.joinToString(", ")
        )
    }
    var lookbackDays by remember { mutableStateOf<Int?>(30) }

    LaunchedEffect(Unit) { /* keep inputs reactive */ }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // SMS Permissions & Historical Inbox Backfill
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SMS Capture & Inbox Backfill",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (smsPermissionGranted) "Live listener & inbox access granted" else "Permission needed for automatic SMS reading",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (!smsPermissionGranted) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onRequestSmsPermission,
                                modifier = Modifier.testTag("grant_sms_permission_button")
                            ) {
                                Text("Grant")
                            }
                        } else {
                            MiniPill("Active", ledgerColors.incomeContainer, ledgerColors.income)
                        }
                    }

                    Text(
                        text = "Backfill lookback window:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 to "7d", 30 to "30d", 90 to "90d", null to "All").forEach { (days, label) ->
                            FilterChip(
                                selected = lookbackDays == days,
                                onClick = { lookbackDays = days },
                                label = { Text(label) }
                            )
                        }
                    }
                    Button(
                        onClick = { onScanInbox(lookbackDays) },
                        enabled = !state.isScanning,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_scan_inbox_button")
                    ) {
                        if (state.isScanning) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan SMS Inbox Now")
                        }
                    }
                    Text(
                        text = "Last scanned: ${MoneyFormatter.formatRelativeTime(settings?.lastInboxScanMillis ?: 0L)} · Duplicates skipped automatically via SHA-256 hash.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Self-Transfer Identifiers
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Self-Transfer Detection",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Prevents double-counting when moving money between your own GTBank account and MoMo wallet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = phonesText,
                        onValueChange = { phonesText = it },
                        label = { Text("Own Phone Numbers (comma-separated)") },
                        placeholder = { Text("0241234567, 233201234567") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accountsText,
                        onValueChange = { accountsText = it },
                        label = { Text("Own Account Suffixes") },
                        placeholder = { Text("110, 5812, 402") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = namesText,
                        onValueChange = { namesText = it },
                        label = { Text("Own Name Aliases") },
                        placeholder = { Text("Kwame Mensah, K. Mensah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // OTP Safety Filter
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = ledgerColors.income)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OTP & Auth Code Safety Guard",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Any SMS containing these keywords is discarded immediately and never stored locally or synced.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = otpText,
                        onValueChange = { otpText = it },
                        label = { Text("Blocked Keywords (comma-separated)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveSettings(
                                phonesText.split(","),
                                accountsText.split(","),
                                namesText.split(","),
                                otpText.split(",")
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_safety_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Self-Transfer & OTP Rules")
                    }
                }
            }
        }

        // Cloud Backup, Export & Account
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Cloud Backup",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${userEmail ?: "Signed in"} · Last sync: ${MoneyFormatter.formatRelativeTime(settings?.lastCloudSyncMillis ?: 0L)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onSyncCloud,
                        enabled = !state.isSyncing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sync_cloud_button")
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (state.pendingSyncCount > 0) "Sync Now (${state.pendingSyncCount} pending)" else "Sync Cloud Backup"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                        OutlinedButton(
                            onClick = onExportJson,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                    }

                    OutlinedButton(
                        onClick = onShareWebDashboard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_web_dashboard_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Laptop Web Dashboard (.html)")
                    }

                    HorizontalDivider()

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ledgerColors.expense.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = ledgerColors.expense,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out", color = ledgerColors.expense)
                    }
                }
            }
        }
    }
}
