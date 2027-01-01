package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.model.MoneyFormatter
import com.example.ui.BudgetStatus
import com.example.ui.LedgerUiState
import com.example.ui.ProviderBalance
import com.example.ui.components.ConfirmBatchDeleteDialog
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MultiSelectActionBar
import com.example.ui.components.ProviderBadge
import com.example.ui.components.SixMonthCashflowChart
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneyTextStyleLarge
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun OverviewScreen(
    state: LedgerUiState,
    smsPermissionGranted: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onScanInbox: () -> Unit,
    onOpenPasteTester: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onSyncCloud: () -> Unit,
    onOpenReviewQueue: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenAllActivity: () -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransactions: (Collection<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val totalCharges = state.monthFeesPesewas + state.monthELevyPesewas
    val recent = state.transactions.take(8)

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val validIds = remember(recent) { recent.map { it.id }.toSet() }
    val activeSelectedIds = remember(selectedIds, validIds) { selectedIds.intersect(validIds) }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelection(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    BackHandler(enabled = selectionMode) {
        exitSelection()
    }

    if (showDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        ConfirmBatchDeleteDialog(
            count = activeSelectedIds.size,
            onConfirm = {
                onDeleteTransactions(activeSelectedIds)
                showDeleteConfirm = false
                exitSelection()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Month Switcher + SMS Status Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPreviousMonth,
                        modifier = Modifier.testTag("overview_prev_month")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = MoneyFormatter.formatMonthLabel(state.selectedMonthKey),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("overview_next_month")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (smsPermissionGranted) ledgerColors.incomeContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (smsPermissionGranted) ledgerColors.income else MaterialTheme.colorScheme.secondary)
                        )
                        Text(
                            text = if (smsPermissionGranted) "Live SMS" else "Manual",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (smsPermissionGranted) ledgerColors.income else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Hero Net Cashflow Card (Deep Teal Gradient + Warm Gold Fees/E-Levy pill)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(ledgerColors.heroStart, ledgerColors.heroEnd)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NET CASH FLOW",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        if (state.pendingSyncCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${state.pendingSyncCount} pending sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ledgerColors.heroAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = MoneyFormatter.formatGhs(state.monthNetPesewas, showPlus = true),
                        style = MoneyTextStyleLarge,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Income vs Core Expenses
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroMetricTile(
                            label = "Income",
                            amount = MoneyFormatter.formatGhs(state.monthIncomePesewas, showPlus = true),
                            accent = Color(0xFF7BE8B9),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "Spending",
                            amount = MoneyFormatter.formatGhs(state.monthExpensePesewas),
                            accent = Color(0xFFFFB4A8),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dedicated Warm Gold Fees & E-Levy Pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ledgerColors.heroAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, ledgerColors.heroAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Fees and E-Levy",
                                    tint = ledgerColors.heroAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Fees & E-Levy",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Fee ${MoneyFormatter.formatGhs(state.monthFeesPesewas)} · Tax ${MoneyFormatter.formatGhs(state.monthELevyPesewas)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = MoneyFormatter.formatGhs(totalCharges),
                                    style = MoneyTextStyleSmall,
                                    color = ledgerColors.heroAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    icon = Icons.Rounded.DocumentScanner,
                    label = if (state.isScanning) "Scanning…" else "Scan Inbox",
                    loading = state.isScanning,
                    onClick = onScanInbox,
                    tag = "quick_scan_inbox",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Rounded.Science,
                    label = "Paste SMS",
                    onClick = onOpenPasteTester,
                    tag = "quick_paste_sms",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Rounded.Add,
                    label = "Manual",
                    onClick = onOpenManualEntry,
                    tag = "quick_manual_entry",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    icon = Icons.Rounded.CloudSync,
                    label = if (state.isSyncing) "Syncing…" else "Sync",
                    loading = state.isSyncing,
                    onClick = onSyncCloud,
                    tag = "quick_sync_cloud",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Needs Review Banner
        if (state.needsReviewCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenReviewQueue)
                        .testTag("overview_review_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PriorityHigh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.needsReviewCount} SMS alert${if (state.needsReviewCount == 1) "" else "s"} need review",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Sender recognized but template changed — tap to categorize or update regex.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open review queue",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Budget Alert Warning Banner
        if (state.budgetAlerts.isNotEmpty()) {
            item {
                val topAlert = state.budgetAlerts.maxByOrNull { it.ratio }!!
                val exceeded = topAlert.status == BudgetStatus.EXCEEDED
                val bg = if (exceeded) ledgerColors.expenseContainer else MaterialTheme.colorScheme.secondaryContainer
                val fg = if (exceeded) ledgerColors.expense else MaterialTheme.colorScheme.secondary
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenBudgets)
                        .testTag("overview_budget_alert"),
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Budget alert",
                            tint = fg,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val label = if (topAlert.budget.category == "OVERALL") "Overall budget" else topAlert.budget.category
                            Text(
                                text = if (exceeded) "$label exceeded (${(topAlert.ratio * 100).toInt()}%)" else "$label near limit (${(topAlert.ratio * 100).toInt()}%)",
                                style = MaterialTheme.typography.titleSmall,
                                color = fg
                            )
                            Text(
                                text = "${MoneyFormatter.formatGhs(topAlert.spentPesewas)} of ${MoneyFormatter.formatGhs(topAlert.budget.limitPesewas)}" +
                                    if (state.budgetAlerts.size > 1) " · +${state.budgetAlerts.size - 1} more alert(s)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Latest Provider Balances
        if (state.providerBalances.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Latest Parsed Balances",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.providerBalances.forEach { pb ->
                            ProviderBalanceChip(pb)
                        }
                    }
                }
            }
        }

        // 6-Month Cashflow Chart Card (only when user has activity)
        if (state.transactions.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "6-Month Cash Flow",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        SixMonthCashflowChart(points = state.sixMonthTrend)
                    }
                }
            }
        }

        // Recent Activity Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.transactions.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                if (selectionMode) exitSelection() else selectionMode = true
                            },
                            modifier = Modifier.testTag("overview_select_mode_button")
                        ) {
                            Text(if (selectionMode) "Done" else "Select")
                        }
                        TextButton(
                            onClick = onOpenAllActivity,
                            modifier = Modifier.testTag("overview_see_all_button")
                        ) {
                            Text("See all")
                        }
                    }
                }
            }
        }

        if (selectionMode && recent.isNotEmpty()) {
            item {
                val allSelected = activeSelectedIds.size == recent.size
                MultiSelectActionBar(
                    selectedCount = activeSelectedIds.size,
                    allSelected = allSelected,
                    onToggleSelectAll = {
                        selectedIds = if (allSelected) emptySet() else recent.map { it.id }.toSet()
                    },
                    onDelete = { showDeleteConfirm = true },
                    onCancel = { exitSelection() }
                )
            }
        }

        if (recent.isEmpty()) {
            item {
                EmptyLedgerCard(
                    title = "No transactions yet",
                    subtitle = "Scan your SMS inbox for Ghana bank & MoMo alerts, paste a message to test the parser, or log a manual entry.",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenPasteTester,
                                modifier = Modifier.testTag("empty_paste_sms_button")
                            ) {
                                Text("Test SMS Parser")
                            }
                        }
                    }
                )
            }
        } else {
            items(recent, key = { it.id }) { tx ->
                val isSelected = tx.id in activeSelectedIds
                TransactionRowCard(
                    tx = tx,
                    selectionMode = selectionMode,
                    isSelected = isSelected,
                    onClick = {
                        if (selectionMode) toggleSelection(tx.id) else onSelectTransaction(tx)
                    },
                    onLongClick = {
                        if (!selectionMode) {
                            selectionMode = true
                            selectedIds = setOf(tx.id)
                        } else {
                            toggleSelection(tx.id)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    amount: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.10f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = amount,
                style = MoneyTextStyleMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !loading, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProviderBalanceChip(balance: ProviderBalance) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProviderBadge(provider = balance.provider, size = 34.dp)
            Column {
                Text(
                    text = balance.provider.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyFormatter.formatGhs(balance.balancePesewas),
                    style = MoneyTextStyleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
