package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.WorkStatus
import com.example.data.util.Formatters
import com.example.ui.theme.ExpenseCrimson
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.PendingAmber

@Composable
fun workStatusColor(status: WorkStatus): Color = when (status) {
    WorkStatus.CONFIRMED -> IncomeGreen
    WorkStatus.HOLD -> PendingAmber
    WorkStatus.CANCELLED -> ExpenseCrimson
}

@Composable
fun WorkStatusBadge(
    status: WorkStatus,
    onChangeStatus: ((WorkStatus) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val tint = workStatusColor(status)
    val icon = when (status) {
        WorkStatus.CONFIRMED -> Icons.Filled.CheckCircle
        WorkStatus.HOLD -> Icons.Filled.PauseCircle
        WorkStatus.CANCELLED -> Icons.Filled.Cancel
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = tint.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
            modifier = if (onChangeStatus != null) {
                Modifier.clickable { expanded = true }
            } else {
                Modifier
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = status.label,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Bold
                )
                if (onChangeStatus != null) {
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Change status",
                        tint = tint,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (onChangeStatus != null) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                WorkStatus.entries.forEach { option ->
                    val optionColor = workStatusColor(option)
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = option.label,
                                    color = optionColor,
                                    fontWeight = if (option == status) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = if (option == WorkStatus.CONFIRMED) "Counted in Dashboard" else "Excluded from Dashboard",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            if (option != status) onChangeStatus(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun WorkStatusSelectorRow(
    selected: WorkStatus,
    onSelected: (WorkStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Status",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            WorkStatus.entries.forEach { st ->
                FilterChip(
                    selected = selected == st,
                    onClick = { onSelected(st) },
                    label = {
                        Text(
                            text = st.label,
                            color = if (selected == st) workStatusColor(st) else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected == st) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }
        if (selected != WorkStatus.CONFIRMED) {
            Text(
                text = "Hold & Cancelled entries are automatically excluded from Dashboard totals.",
                style = MaterialTheme.typography.labelSmall,
                color = PendingAmber
            )
        }
    }
}

@Composable
fun WorkTypeChip(
    label: String,
    modifier: Modifier = Modifier
) {
    if (label.isBlank()) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ExtraItemsSummaryBanner(
    extraAmount: Double,
    extraSummary: String,
    label: String,
    modifier: Modifier = Modifier
) {
    if (extraAmount <= 0.0 && extraSummary.isBlank()) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.AddCircleOutline,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = buildString {
                    append("$label: +${Formatters.formatInr(extraAmount)}")
                    if (extraSummary.isNotBlank()) append(" • $extraSummary")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PresetDropdownField(
    label: String,
    value: String,
    presets: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Choose $label"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            presets.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(preset) },
                    onClick = {
                        onValueChange(preset)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun AddExtraChargeDialog(
    title: String,
    itemLabel: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (itemTitle: String, amount: Double) -> Unit
) {
    var itemTitle by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = itemTitle,
                    onValueChange = { itemTitle = it; error = null },
                    label = { Text(itemLabel) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CurrencyInputField(
                    label = "Extra Amount (₹) *",
                    value = amountStr,
                    onValueChange = { amountStr = it; error = null }
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    when {
                        itemTitle.trim().isEmpty() -> error = "Enter extra item description."
                        amt <= 0.0 -> error = "Enter an amount greater than ₹0."
                        else -> onConfirm(itemTitle.trim(), amt)
                    }
                }
            ) {
                Text("Add Extra")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
