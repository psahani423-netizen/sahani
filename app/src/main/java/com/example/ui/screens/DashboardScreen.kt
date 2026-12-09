package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.BusinessType
import com.example.data.model.DashboardMetrics
import com.example.data.model.MonthlyBreakdown
import com.example.data.util.Formatters
import com.example.ui.components.MetricKpiCard
import com.example.ui.theme.ExpenseCrimson
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.PendingAmber

@Composable
fun DashboardScreen(
    business: Business?,
    metrics: DashboardMetrics,
    onYearSelected: (Int) -> Unit,
    onMonthSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isParlour = business?.businessType == BusinessType.PARLOUR
    val periodLabel = if (metrics.selectedMonth == 0) {
        "Jan 1 – Dec 31, ${metrics.selectedYear}"
    } else {
        "${Formatters.MONTH_NAMES[metrics.selectedMonth]} ${metrics.selectedYear}"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Year (2026–2035) & Month Filter Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterDropdownChip(
                    label = "Year",
                    selectedText = metrics.selectedYear.toString(),
                    options = Formatters.SUPPORTED_YEARS.map { it.toString() },
                    onOptionSelected = { idx -> onYearSelected(Formatters.SUPPORTED_YEARS[idx]) },
                    modifier = Modifier
                        .weight(0.42f)
                        .testTag("dashboard_year_dropdown")
                )
                FilterDropdownChip(
                    label = "Month",
                    selectedText = Formatters.MONTH_NAMES[metrics.selectedMonth],
                    options = Formatters.MONTH_NAMES,
                    onOptionSelected = { idx -> onMonthSelected(idx) },
                    modifier = Modifier
                        .weight(0.58f)
                        .testTag("dashboard_month_dropdown")
                )
            }
        }

        // Hero Net Profit Banner
        item {
            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.85f), secondaryColor)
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
                                text = "NET PROFIT",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = periodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = Formatters.formatInr(metrics.netProfit),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isParlour) {
                                "Total Received (${Formatters.formatInr(metrics.totalReceivedFromClients)}) − Staff & Expenses (${Formatters.formatInr(metrics.totalPaidToVendors)})"
                            } else {
                                "Client Received (${Formatters.formatInr(metrics.totalReceivedFromClients)}) − Vendor Paid (${Formatters.formatInr(metrics.totalPaidToVendors)})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (metrics.excludedHoldOrCancelledCount > 0) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = "Excluded items info",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${metrics.excludedHoldOrCancelledCount} Hold / Cancelled item(s) excluded from totals",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary 2-column KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiCard(
                    title = "${metrics.selectedYear} Total Work Value",
                    amount = metrics.yearTotalWorkValue,
                    subtitle = if (isParlour) "Bookings, Schedule & Courses" else "Confirmed Full Year Value",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = if (metrics.selectedMonth == 0) "${metrics.selectedYear} Cash In" else "${Formatters.MONTH_SHORT_NAMES[metrics.selectedMonth - 1]} Income",
                    amount = metrics.selectedMonthIncome,
                    subtitle = if (metrics.selectedMonth == 0) "Confirmed Cash Received" else "Selected Month Received",
                    icon = Icons.Filled.AccountBalance,
                    accentColor = IncomeGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiCard(
                    title = if (isParlour) "Total Received" else "Received from Clients",
                    amount = metrics.totalReceivedFromClients,
                    subtitle = periodLabel,
                    icon = Icons.Filled.CheckCircle,
                    accentColor = IncomeGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = if (isParlour) "Pending Balances" else "Client Pending Due",
                    amount = metrics.totalClientPendingBalance,
                    subtitle = "Confirmed Receivable",
                    icon = Icons.Filled.HourglassTop,
                    accentColor = PendingAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiCard(
                    title = if (isParlour) "Staff & Expenses Paid" else "Paid to Vendors",
                    amount = metrics.totalPaidToVendors,
                    subtitle = "Outgoing Payouts",
                    icon = Icons.Filled.Payments,
                    accentColor = ExpenseCrimson,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = if (isParlour) "Total Billed" else "Vendor Balance Due",
                    amount = if (isParlour) {
                        (metrics.totalReceivedFromClients + metrics.totalClientPendingBalance)
                    } else {
                        metrics.totalVendorBalanceDue
                    },
                    subtitle = if (isParlour) "Confirmed (${metrics.selectedYear})" else "Payable to Vendors",
                    icon = if (isParlour) Icons.Filled.ReceiptLong else Icons.Filled.Wallet,
                    accentColor = if (isParlour) MaterialTheme.colorScheme.secondary else PendingAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Month-by-Month Bar Chart (Jan–Dec)
        item {
            MonthlyIncomeChartCard(
                year = metrics.selectedYear,
                selectedMonth = metrics.selectedMonth,
                breakdown = metrics.monthlyBreakdown,
                onSelectMonth = { m ->
                    onMonthSelected(if (metrics.selectedMonth == m) 0 else m)
                }
            )
        }

        // Month-by-Month Breakdown Table
        item {
            MonthlyBreakdownTableCard(
                year = metrics.selectedYear,
                selectedMonth = metrics.selectedMonth,
                breakdown = metrics.monthlyBreakdown,
                isParlour = isParlour,
                onSelectMonth = { m ->
                    onMonthSelected(if (metrics.selectedMonth == m) 0 else m)
                }
            )
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun FilterDropdownChip(
    label: String,
    selectedText: String,
    options: List<String>,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedText,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Expand $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onOptionSelected(index)
                    }
                )
            }
        }
    }
}

@Composable
private fun MonthlyIncomeChartCard(
    year: Int,
    selectedMonth: Int,
    breakdown: List<MonthlyBreakdown>,
    onSelectMonth: (Int) -> Unit
) {
    val maxVal = remember(breakdown) {
        breakdown.maxOfOrNull { maxOf(it.receivedAmount, it.workValue, it.paidOutAmount) }
            ?.coerceAtLeast(1.0) ?: 1.0
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$year Monthly Income Chart",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any month below to filter • Green = Received, Coral = Paid Out",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            ) {
                val count = breakdown.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barPairWidth = slotWidth * 0.62f
                val singleBarW = (barPairWidth / 2f).coerceAtLeast(4f)
                val chartHeight = size.height - 8f

                breakdown.forEachIndexed { idx, item ->
                    val centerX = idx * slotWidth + slotWidth / 2f
                    val isHighlighted = selectedMonth == 0 || selectedMonth == item.monthNumber
                    val alpha = if (isHighlighted) 1f else 0.28f

                    // Track background
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.55f),
                        topLeft = Offset(centerX - barPairWidth / 2f, 0f),
                        size = Size(barPairWidth, chartHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    // Incoming Received Bar
                    val inH = ((item.receivedAmount / maxVal).toFloat() * chartHeight).coerceIn(
                        if (item.receivedAmount > 0) 8f else 0f,
                        chartHeight
                    )
                    if (inH > 0f) {
                        drawRoundRect(
                            color = IncomeGreen.copy(alpha = alpha),
                            topLeft = Offset(centerX - singleBarW, chartHeight - inH),
                            size = Size(singleBarW - 2f, inH),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }

                    // Outgoing Bar
                    val outH = ((item.paidOutAmount / maxVal).toFloat() * chartHeight).coerceIn(
                        if (item.paidOutAmount > 0) 8f else 0f,
                        chartHeight
                    )
                    if (outH > 0f) {
                        drawRoundRect(
                            color = ExpenseCrimson.copy(alpha = alpha * 0.85f),
                            topLeft = Offset(centerX + 2f, chartHeight - outH),
                            size = Size(singleBarW - 2f, outH),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                breakdown.forEach { item ->
                    val active = selectedMonth == item.monthNumber
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) primaryColor else Color.Transparent)
                            .clickable { onSelectMonth(item.monthNumber) }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.shortName.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyBreakdownTableCard(
    year: Int,
    selectedMonth: Int,
    breakdown: List<MonthlyBreakdown>,
    isParlour: Boolean,
    onSelectMonth: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Month-by-Month Breakdown ($year)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            // Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("Month", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                Text(if (isParlour) "Billed" else "Work", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Received", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Net", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }

            breakdown.forEach { row ->
                val isSelected = selectedMonth == row.monthNumber
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else Color.Transparent
                        )
                        .clickable { onSelectMonth(row.monthNumber) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.shortName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.9f)
                    )
                    Text(
                        text = Formatters.formatCompactInr(row.workValue),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Formatters.formatCompactInr(row.receivedAmount),
                        style = MaterialTheme.typography.bodySmall,
                        color = IncomeGreen,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Formatters.formatCompactInr(row.netProfit),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (row.netProfit >= 0) MaterialTheme.colorScheme.primary else ExpenseCrimson,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.monthNumber < 12) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            }
        }
    }
}
