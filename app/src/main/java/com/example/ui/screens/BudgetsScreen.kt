package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BudgetEntity
import com.example.data.model.LedgerCategories
import com.example.data.model.MoneyFormatter
import com.example.ui.BudgetProgress
import com.example.ui.BudgetStatus
import com.example.ui.LedgerUiState
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.MiniPill
import com.example.ui.components.ProviderBadge
import com.example.ui.components.SixMonthCashflowChart
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneyTextStyleLarge
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun BudgetsScreen(
    state: LedgerUiState,
    onAddBudget: () -> Unit,
    onEditBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val totalCharges = state.monthFeesPesewas + state.monthELevyPesewas

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Monthly Budgets",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = MoneyFormatter.formatMonthLabel(MoneyFormatter.currentMonthKey()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddBudget,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_budget_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Set Budget")
                }
            }
        }

        // Dedicated Fees & E-Levy Impact Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = ledgerColors.feeContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, ledgerColors.fee.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ledgerColors.fee.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = ledgerColors.fee
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fees & E-Levy Impact",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tracked separately from core spending",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = MoneyFormatter.formatGhs(totalCharges),
                        style = MoneyTextStyleLarge,
                        color = ledgerColors.fee
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Service Fees: ${MoneyFormatter.formatGhs(state.monthFeesPesewas)} · E-Levy / Tax: ${MoneyFormatter.formatGhs(state.monthELevyPesewas)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.feeBreakdownByProvider.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.feeBreakdownByProvider.forEach { (provider, amt) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ProviderBadge(provider = provider, size = 26.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = provider.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = MoneyFormatter.formatGhs(amt),
                                        style = MoneyTextStyleSmall,
                                        color = ledgerColors.fee
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Budgets list
        if (state.budgets.isEmpty()) {
            item {
                EmptyLedgerCard(
                    title = "No budgets configured",
                    subtitle = "Set monthly limits for Overall spending, Groceries, Transport, or even Fees & E-Levy to trigger threshold alerts."
                )
            }
        } else {
            items(state.budgets, key = { it.budget.id }) { progress ->
                BudgetProgressCard(
                    progress = progress,
                    onEdit = { onEditBudget(progress.budget) },
                    onDelete = { onDeleteBudget(progress.budget.id) }
                )
            }
        }

        // Category Spend Breakdown
        if (state.categorySpends.isNotEmpty()) {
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
                        Text(
                            text = "Spending by Category",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val maxSpend = (state.categorySpends.maxOfOrNull { it.amountPesewas } ?: 1L).coerceAtLeast(1L)
                        state.categorySpends.take(8).forEach { cat ->
                            val frac = (cat.amountPesewas.toFloat() / maxSpend.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cat.category,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = MoneyFormatter.formatGhs(cat.amountPesewas),
                                        style = MoneyTextStyleSmall,
                                        color = if (cat.category == LedgerCategories.FEES_AND_ELEVY) ledgerColors.fee else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (cat.category == LedgerCategories.FEES_AND_ELEVY) ledgerColors.fee else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6-Month Cash Flow Trend
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "6-Month Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SixMonthCashflowChart(points = state.sixMonthTrend)
                }
            }
        }
    }
}

@Composable
private fun BudgetProgressCard(
    progress: BudgetProgress,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    val animatedRatio by animateFloatAsState(
        targetValue = progress.ratio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "budget_bar"
    )
    val (barColor, pillBg, pillLabel) = when (progress.status) {
        BudgetStatus.EXCEEDED -> Triple(ledgerColors.expense, ledgerColors.expenseContainer, "Exceeded")
        BudgetStatus.NEAR_LIMIT -> Triple(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer, "Near Limit")
        BudgetStatus.ON_TRACK -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, "On Track")
    }

    val title = if (progress.budget.category == LedgerCategories.OVERALL) "Overall Monthly Budget" else progress.budget.category
    val remaining = progress.budget.limitPesewas - progress.spentPesewas

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_card_${progress.budget.category.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MiniPill(text = pillLabel, bg = pillBg, fg = barColor)
                    }
                    Text(
                        text = "Alert at ${progress.budget.alertThresholdPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit budget",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete budget",
                            tint = ledgerColors.expense,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { animatedRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${MoneyFormatter.formatGhs(progress.spentPesewas)} / ${MoneyFormatter.formatGhs(progress.budget.limitPesewas)}",
                    style = MoneyTextStyleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (remaining >= 0) "${MoneyFormatter.formatGhs(remaining)} left" else "${MoneyFormatter.formatGhs(-remaining)} over",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else ledgerColors.expense
                )
            }
        }
    }
}
