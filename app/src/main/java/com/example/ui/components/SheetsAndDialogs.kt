package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BudgetEntity
import com.example.data.local.ParserRuleEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.LedgerCategories
import com.example.data.model.MoneyFormatter
import com.example.data.model.RuleDirection
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneyTextStyleLarge
import com.example.ui.theme.MoneyTextStyleSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntrySheet(
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        provider: FinancialProvider,
        amountPesewas: Long,
        feePesewas: Long,
        eLevyPesewas: Long,
        counterparty: String,
        category: String,
        reference: String?,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(TransactionType.DEBIT) }
    var provider by remember { mutableStateOf(FinancialProvider.MTN_MOMO) }
    var amountText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var eLevyText by remember { mutableStateOf("") }
    var counterparty by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LedgerCategories.expenseCategories.first()) }
    var reference by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableCategories = when (type) {
        TransactionType.CREDIT -> LedgerCategories.incomeCategories
        TransactionType.TRANSFER -> listOf(LedgerCategories.TRANSFERS)
        TransactionType.DEBIT -> LedgerCategories.expenseCategories
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Manual Entry",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Type selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TransactionType.DEBIT to "Expense",
                    TransactionType.CREDIT to "Income",
                    TransactionType.TRANSFER to "Self-Transfer"
                ).forEach { (t, label) ->
                    FilterChip(
                        selected = type == t,
                        onClick = {
                            type = t
                            category = when (t) {
                                TransactionType.CREDIT -> LedgerCategories.incomeCategories.first()
                                TransactionType.TRANSFER -> LedgerCategories.TRANSFERS
                                TransactionType.DEBIT -> LedgerCategories.expenseCategories.first()
                            }
                        },
                        label = { Text(label) },
                        modifier = Modifier.testTag("manual_type_${t.name.lowercase()}")
                    )
                }
            }

            // Provider picker
            Text("Account / Wallet", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinancialProvider.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = { provider = p },
                        label = { Text(p.shortCode) }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorText = null },
                label = { Text("Principal Amount (GHS)") },
                placeholder = { Text("100.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_amount_input")
            )

            // Separate Fee & E-Levy inputs
            if (type != TransactionType.CREDIT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Fee (GHS)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_fee_input")
                    )
                    OutlinedTextField(
                        value = eLevyText,
                        onValueChange = { eLevyText = it },
                        label = { Text("E-Levy / Tax (GHS)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_elevy_input")
                    )
                }
                Text(
                    text = "Non-zero fees and E-Levy are saved as separate linked entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = counterparty,
                onValueChange = { counterparty = it },
                label = { Text(if (type == TransactionType.CREDIT) "From / Sender" else "Merchant / Recipient") },
                placeholder = { Text("e.g., Melcom Osu") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_counterparty_input")
            )

            // Category picker
            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedTextField(
                value = reference,
                onValueChange = { reference = it },
                label = { Text("Reference (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            errorText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val amountPesewas = MoneyFormatter.parseToPesewas(amountText)
                    if (amountPesewas == null || amountPesewas <= 0L) {
                        errorText = "Enter a valid amount greater than ₵0.00."
                        return@Button
                    }
                    val feePesewas = if (feeText.isBlank()) 0L else (MoneyFormatter.parseToPesewas(feeText) ?: 0L)
                    val eLevyPesewas = if (eLevyText.isBlank()) 0L else (MoneyFormatter.parseToPesewas(eLevyText) ?: 0L)
                    onSave(
                        type,
                        provider,
                        amountPesewas,
                        feePesewas,
                        eLevyPesewas,
                        counterparty.trim(),
                        category,
                        reference.trim().takeIf { it.isNotEmpty() },
                        note.trim().takeIf { it.isNotEmpty() }
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("manual_save_button")
            ) {
                Text("Save Entry", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    tx: TransactionEntity,
    linkedChildren: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onUpdate: (TransactionEntity) -> Unit,
    onDelete: (String) -> Unit,
    onCreateRuleFromSms: (TransactionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ledgerColors = LocalLedgerColors.current

    var editedCategory by remember(tx.id) { mutableStateOf(tx.category) }
    var editedType by remember(tx.id) { mutableStateOf(tx.type) }
    var editedNote by remember(tx.id) { mutableStateOf(tx.note.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    val categories = when {
        tx.entryKind != EntryKind.PRINCIPAL -> listOf(LedgerCategories.FEES_AND_ELEVY)
        editedType == TransactionType.CREDIT -> LedgerCategories.incomeCategories
        editedType == TransactionType.TRANSFER -> listOf(LedgerCategories.TRANSFERS)
        else -> LedgerCategories.expenseCategories
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProviderBadge(provider = tx.provider, size = 46.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.counterparty ?: tx.provider.displayName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${tx.provider.displayName} · ${MoneyFormatter.formatDateTime(tx.occurredAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = MoneyFormatter.formatGhs(tx.amountPesewas),
                style = MoneyTextStyleLarge,
                color = when {
                    tx.entryKind != EntryKind.PRINCIPAL -> ledgerColors.fee
                    editedType == TransactionType.CREDIT -> ledgerColors.income
                    editedType == TransactionType.TRANSFER -> ledgerColors.transfer
                    else -> ledgerColors.expense
                }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniPill(tx.entryKind.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                MiniPill(tx.source.name.replace("_", " "), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                if (tx.status == TransactionStatus.NEEDS_REVIEW) {
                    MiniPill("Needs Review", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary)
                }
            }

            if (linkedChildren.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ledgerColors.feeContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ledgerColors.fee.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Linked Charges (Tracked Separately)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ledgerColors.fee
                        )
                        linkedChildren.forEach { child ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (child.entryKind == EntryKind.E_LEVY) "E-Levy / Tax" else "Service Fee",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = MoneyFormatter.formatGhs(child.amountPesewas),
                                    style = MoneyTextStyleSmall,
                                    color = ledgerColors.fee
                                )
                            }
                        }
                    }
                }
            }

            if (tx.entryKind == EntryKind.PRINCIPAL) {
                Text("Classification", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TransactionType.DEBIT to "Expense",
                        TransactionType.CREDIT to "Income",
                        TransactionType.TRANSFER to "Self-Transfer"
                    ).forEach { (t, label) ->
                        FilterChip(
                            selected = editedType == t,
                            onClick = {
                                editedType = t
                                if (t == TransactionType.TRANSFER) editedCategory = LedgerCategories.TRANSFERS
                            },
                            label = { Text(label) },
                            leadingIcon = if (t == TransactionType.TRANSFER) {
                                { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = editedCategory == cat,
                        onClick = { editedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedTextField(
                value = editedNote,
                onValueChange = { editedNote = it },
                label = { Text("Note") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            tx.sanitizedExcerpt?.let { excerpt ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Alert Excerpt (${tx.smsSender ?: "SMS"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = excerpt,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (tx.status == TransactionStatus.NEEDS_REVIEW) {
                OutlinedButton(
                    onClick = { onCreateRuleFromSms(tx) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Rule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Regex Rule for ${tx.provider.shortCode}")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ledgerColors.expense.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("detail_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ledgerColors.expense, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = ledgerColors.expense)
                }
                Button(
                    onClick = {
                        onUpdate(
                            tx.copy(
                                type = editedType,
                                category = editedCategory,
                                note = editedNote.trim().takeIf { it.isNotEmpty() },
                                status = TransactionStatus.CONFIRMED
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_save_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (tx.status == TransactionStatus.NEEDS_REVIEW) "Approve & Save" else "Save Changes")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = {
                Text(
                    if (linkedChildren.isNotEmpty()) {
                        "This will also remove its ${linkedChildren.size} linked fee/E-Levy ${if (linkedChildren.size == 1) "entry" else "entries"}."
                    } else {
                        "This entry will be removed from your ledger and synced backup."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(tx.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ledgerColors.expense)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorSheet(
    existingRule: ParserRuleEntity?,
    prefillProvider: FinancialProvider? = null,
    prefillSample: String? = null,
    prefillSender: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        provider: FinancialProvider,
        aliases: List<String>,
        patternName: String,
        regex: String,
        direction: RuleDirection,
        sampleSms: String?,
        enabled: Boolean,
        builtIn: Boolean,
        priority: Int,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var provider by remember { mutableStateOf(existingRule?.provider ?: prefillProvider ?: FinancialProvider.MTN_MOMO) }
    var name by remember { mutableStateOf(existingRule?.patternName.orEmpty()) }
    var aliasesText by remember {
        mutableStateOf(
            existingRule?.senderAliases?.joinToString(", ")
                ?: prefillSender
                ?: provider.defaultSenders.joinToString(", ")
        )
    }
    var regexText by remember { mutableStateOf(existingRule?.regexPattern.orEmpty()) }
    var direction by remember { mutableStateOf(existingRule?.direction ?: RuleDirection.AUTO) }
    var sampleSms by remember { mutableStateOf(existingRule?.sampleSms ?: prefillSample.orEmpty()) }
    var enabled by remember { mutableStateOf(existingRule?.enabled ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingRule == null) "New Regex Rule" else "Edit Regex Rule",
                style = MaterialTheme.typography.headlineMedium
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinancialProvider.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = { provider = p },
                        label = { Text(p.shortCode) }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rule Name") },
                placeholder = { Text("e.g., GTBank POS Debit") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = aliasesText,
                onValueChange = { aliasesText = it },
                label = { Text("Sender Aliases (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RuleDirection.entries.forEach { dir ->
                    FilterChip(
                        selected = direction == dir,
                        onClick = { direction = dir },
                        label = { Text(dir.name) },
                        modifier = Modifier.testTag("rule_direction_${dir.name.lowercase()}")
                    )
                }
            }

            if (direction == RuleDirection.IGNORE) {
                Text(
                    text = "Matching promotional or noise SMS will be skipped completely (not saved or flagged for review). No (?<amount>...) group is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = regexText,
                onValueChange = { regexText = it; errorText = null },
                label = { Text("Regex Pattern") },
                placeholder = { Text("(?i)GHS\\s?(?<amount>[\\d,.]+)") },
                minLines = 3,
                maxLines = 6,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = sampleSms,
                onValueChange = { sampleSms = it },
                label = { Text("Sample SMS (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Rule Enabled", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            errorText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val aliases = aliasesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .ifEmpty { provider.defaultSenders }
                    onSave(
                        existingRule?.id,
                        provider,
                        aliases,
                        name,
                        regexText,
                        direction,
                        sampleSms.takeIf { it.isNotBlank() },
                        enabled,
                        existingRule?.builtIn ?: false,
                        existingRule?.priority ?: if (direction == RuleDirection.IGNORE) 5 else 80
                    ) { result ->
                        if (result.isSuccess) onDismiss()
                        else errorText = result.exceptionOrNull()?.localizedMessage ?: "Invalid regex."
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Save Rule")
            }
        }
    }
}

@Composable
fun BudgetEditorDialog(
    existing: BudgetEntity?,
    onDismiss: () -> Unit,
    onSave: (category: String, limitPesewas: Long, alertThresholdPercent: Int) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(existing?.category ?: LedgerCategories.OVERALL) }
    var limitText by remember {
        mutableStateOf(existing?.let { MoneyFormatter.formatPlainAmount(it.limitPesewas) }.orEmpty())
    }
    var threshold by remember { mutableFloatStateOf((existing?.alertThresholdPercent ?: 80).toFloat()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Set Monthly Budget" else "Edit Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerCategories.allBudgetCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(if (cat == LedgerCategories.OVERALL) "Overall" else cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it; errorText = null },
                    label = { Text("Monthly Limit (GHS)") },
                    placeholder = { Text("1500.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )
                Column {
                    Text(
                        text = "Alert Threshold: ${threshold.toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Slider(
                        value = threshold,
                        onValueChange = { threshold = it },
                        valueRange = 50f..100f,
                        steps = 9
                    )
                }
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pesewas = MoneyFormatter.parseToPesewas(limitText)
                    if (pesewas == null || pesewas <= 0L) {
                        errorText = "Enter a valid limit above ₵0.00."
                        return@Button
                    }
                    onSave(selectedCategory, pesewas, threshold.toInt())
                },
                modifier = Modifier.testTag("budget_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
