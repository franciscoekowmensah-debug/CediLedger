package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.MoneyFormatter
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.ActivityFilter
import com.example.ui.LedgerUiState
import com.example.ui.components.ConfirmBatchDeleteDialog
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MultiSelectActionBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun ActivityScreen(
    state: LedgerUiState,
    initialFilter: ActivityFilter = ActivityFilter.ALL,
    onSelectTransaction: (TransactionEntity) -> Unit,
    onDeleteTransactions: (Collection<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var selectedProvider by remember { mutableStateOf<FinancialProvider?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val filtered = remember(state.transactions, searchQuery, selectedFilter, selectedProvider) {
        state.transactions.filter { tx ->
            val matchFilter = when (selectedFilter) {
                ActivityFilter.ALL -> true
                ActivityFilter.EXPENSES -> tx.entryKind == EntryKind.PRINCIPAL && tx.type == TransactionType.DEBIT
                ActivityFilter.INCOME -> tx.entryKind == EntryKind.PRINCIPAL && tx.type == TransactionType.CREDIT
                ActivityFilter.FEES -> tx.entryKind == EntryKind.FEE || tx.entryKind == EntryKind.E_LEVY
                ActivityFilter.TRANSFERS -> tx.type == TransactionType.TRANSFER
                ActivityFilter.REVIEW -> tx.status == TransactionStatus.NEEDS_REVIEW
            }
            val matchProvider = selectedProvider == null || tx.provider == selectedProvider
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                tx.counterparty.orEmpty().lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.provider.displayName.lowercase().contains(q) ||
                tx.reference.orEmpty().lowercase().contains(q) ||
                tx.note.orEmpty().lowercase().contains(q)
            matchFilter && matchProvider && matchQuery
        }
    }

    val filteredSum = remember(filtered) {
        filtered.sumOf { tx ->
            when {
                tx.type == TransactionType.CREDIT -> tx.amountPesewas
                tx.type == TransactionType.TRANSFER -> 0L
                else -> -tx.amountPesewas
            }
        }
    }

    val filteredIds = remember(filtered) { filtered.map { it.id }.toSet() }
    val activeSelectedIds = remember(selectedIds, filteredIds) { selectedIds.intersect(filteredIds) }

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

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search merchant, category, ref…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_search_input")
            )

            // Type / Status Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityFilter.entries.forEach { filter ->
                    val countSuffix = if (filter == ActivityFilter.REVIEW && state.needsReviewCount > 0) {
                        " (${state.needsReviewCount})"
                    } else ""
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label}$countSuffix") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            // Provider Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedProvider == null,
                    onClick = { selectedProvider = null },
                    label = { Text("All Providers") }
                )
                FinancialProvider.entries
                    .filter { it != FinancialProvider.OTHER }
                    .forEach { provider ->
                        FilterChip(
                            selected = selectedProvider == provider,
                            onClick = {
                                selectedProvider = if (selectedProvider == provider) null else provider
                            },
                            label = { Text(provider.shortCode) }
                        )
                    }
            }

            // Summary Row + Select Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Net: ${MoneyFormatter.formatGhs(filteredSum, showPlus = true)}",
                        style = MoneyTextStyleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (filtered.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                if (selectionMode) exitSelection() else selectionMode = true
                            },
                            modifier = Modifier.testTag("activity_select_mode_button")
                        ) {
                            Text(if (selectionMode) "Done" else "Select")
                        }
                    }
                }
            }

            if (selectionMode && filtered.isNotEmpty()) {
                val allSelected = activeSelectedIds.size == filtered.size
                MultiSelectActionBar(
                    selectedCount = activeSelectedIds.size,
                    allSelected = allSelected,
                    onToggleSelectAll = {
                        selectedIds = if (allSelected) emptySet() else filtered.map { it.id }.toSet()
                    },
                    onDelete = { showDeleteConfirm = true },
                    onCancel = { exitSelection() }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    EmptyLedgerCard(
                        title = if (selectedFilter == ActivityFilter.REVIEW) "Review queue is clear" else "No matching entries",
                        subtitle = if (selectedFilter == ActivityFilter.REVIEW) {
                            "Every recognized financial SMS matched a parsing rule cleanly."
                        } else {
                            "Try clearing filters or add a transaction using the + button."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tx ->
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
}
