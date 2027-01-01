package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.TransactionEntity
import com.example.data.model.EntryKind
import com.example.data.model.FinancialProvider
import com.example.data.model.MoneyFormatter
import com.example.data.model.SyncState
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.MonthlyTrendPoint
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun ProviderBadge(
    provider: FinancialProvider,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(provider.badgeColor),
        contentAlignment = Alignment.Center
    ) {
        val label = when (provider) {
            FinancialProvider.MTN_MOMO -> "MM"
            FinancialProvider.TELECEL_CASH -> "TC"
            FinancialProvider.GTBANK -> "GT"
            FinancialProvider.GHANAPAY -> "GP"
            FinancialProvider.GCB -> "GCB"
            FinancialProvider.FIDELITY -> "FID"
            FinancialProvider.CALBANK -> "CAL"
            FinancialProvider.OTHER -> "₵"
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = provider.onBadgeColor,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val ledgerColors = LocalLedgerColors.current
    val isChildCharge = tx.entryKind == EntryKind.FEE || tx.entryKind == EntryKind.E_LEVY
    val isNeedsReview = tx.status == TransactionStatus.NEEDS_REVIEW

    val amountColor = when {
        isNeedsReview -> MaterialTheme.colorScheme.secondary
        isChildCharge -> ledgerColors.fee
        tx.type == TransactionType.CREDIT -> ledgerColors.income
        tx.type == TransactionType.TRANSFER -> ledgerColors.transfer
        else -> ledgerColors.expense
    }

    val amountPrefix = when {
        tx.type == TransactionType.CREDIT -> "+"
        tx.type == TransactionType.TRANSFER -> ""
        else -> "-"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isChildCharge) Modifier.padding(start = 20.dp) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("tx_card_${tx.id}"),
        shape = RoundedCornerShape(16.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            isChildCharge -> ledgerColors.feeContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected || isNeedsReview) 1.5.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isNeedsReview -> MaterialTheme.colorScheme.secondary
                isChildCharge -> ledgerColors.fee.copy(alpha = 0.25f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            if (isChildCharge) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ledgerColors.feeContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tx.entryKind == EntryKind.E_LEVY) Icons.Rounded.Bolt else Icons.Outlined.ReceiptLong,
                        contentDescription = tx.entryKind.name,
                        tint = ledgerColors.fee,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Box {
                    ProviderBadge(provider = tx.provider, size = 42.dp)
                    if (isNeedsReview) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PriorityHigh,
                                contentDescription = "Needs review",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tx.counterparty ?: tx.provider.displayName,
                        style = if (isChildCharge) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isChildCharge) {
                        MiniPill(
                            text = if (tx.entryKind == EntryKind.E_LEVY) "E-Levy" else "Fee",
                            bg = ledgerColors.feeContainer,
                            fg = ledgerColors.fee
                        )
                    } else if (tx.type == TransactionType.TRANSFER) {
                        MiniPill(
                            text = "Transfer",
                            bg = ledgerColors.transferContainer,
                            fg = ledgerColors.transfer
                        )
                    } else if (isNeedsReview) {
                        MiniPill(
                            text = "Review",
                            bg = MaterialTheme.colorScheme.secondaryContainer,
                            fg = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${tx.category} · ${MoneyFormatter.formatShortDate(tx.occurredAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = if (tx.syncState == SyncState.SYNCED) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                        contentDescription = if (tx.syncState == SyncState.SYNCED) "Backed up" else "Pending sync",
                        tint = if (tx.syncState == SyncState.SYNCED) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$amountPrefix${MoneyFormatter.formatGhs(tx.amountPesewas, showSign = false)}",
                    style = MoneyTextStyleSmall,
                    color = amountColor,
                    maxLines = 1
                )
                tx.balanceAfterPesewas?.let { bal ->
                    Text(
                        text = "Bal ${MoneyFormatter.formatGhs(bal)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPill(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
fun EmptyLedgerCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_ledger_1798705041172)
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = R.drawable.img_empty_ledger_1798705041172,
                contentDescription = "Empty ledger illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(180.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun SixMonthCashflowChart(
    points: List<MonthlyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = (points.maxOfOrNull { maxOf(it.incomePesewas, it.expensePesewas + it.feesPesewas) } ?: 1L)
        .coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotCount = points.size.coerceAtLeast(1)
            val slotWidth = w / slotCount
            val barWidth = (slotWidth * 0.28f).coerceAtMost(24.dp.toPx())
            val gap = 4.dp.toPx()

            // Horizontal baseline + midline
            drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
            drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.dp.toPx())

            points.forEachIndexed { idx, p ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val incH = (p.incomePesewas.toFloat() / maxVal) * (h - 10.dp.toPx())
                val expH = (p.expensePesewas.toFloat() / maxVal) * (h - 10.dp.toPx())
                val feeH = (p.feesPesewas.toFloat() / maxVal) * (h - 10.dp.toPx())

                if (incH > 0f) {
                    drawRoundRect(
                        color = ledgerColors.income,
                        topLeft = Offset(centerX - barWidth - gap / 2f, h - incH),
                        size = Size(barWidth, incH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                val totalExpH = expH + feeH
                if (expH > 0f) {
                    drawRoundRect(
                        color = ledgerColors.expense,
                        topLeft = Offset(centerX + gap / 2f, h - expH),
                        size = Size(barWidth, expH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                if (feeH > 0f) {
                    drawRoundRect(
                        color = ledgerColors.fee,
                        topLeft = Offset(centerX + gap / 2f, h - totalExpH),
                        size = Size(barWidth, feeH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { p ->
                Text(
                    text = p.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            LegendDot("Income", ledgerColors.income)
            LegendDot("Spending", ledgerColors.expense)
            LegendDot("Fees & E-Levy", ledgerColors.fee)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TypeIndicatorIcon(type: TransactionType, modifier: Modifier = Modifier) {
    val ledgerColors = LocalLedgerColors.current
    val (icon, tint, bg) = when (type) {
        TransactionType.CREDIT -> Triple(Icons.Rounded.ArrowDownward, ledgerColors.income, ledgerColors.incomeContainer)
        TransactionType.DEBIT -> Triple(Icons.Rounded.ArrowUpward, ledgerColors.expense, ledgerColors.expenseContainer)
        TransactionType.TRANSFER -> Triple(Icons.Outlined.SwapHoriz, ledgerColors.transfer, ledgerColors.transferContainer)
    }
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = type.name, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun MultiSelectActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("multiselect_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit selection",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onToggleSelectAll,
                modifier = Modifier.testTag("multiselect_select_all_button")
            ) {
                Text(if (allSelected) "None" else "All")
            }
            Button(
                onClick = onDelete,
                enabled = selectedCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("multiselect_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete")
            }
        }
    }
}

@Composable
fun ConfirmBatchDeleteDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Delete $count ${if (count == 1) "entry" else "entries"}?")
        },
        text = {
            Text("Selected transactions and any linked fee or E-Levy charges will be removed from your ledger and synced backup.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_batch_delete_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

