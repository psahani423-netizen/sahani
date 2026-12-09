package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.ClientRecord
import com.example.data.model.DomainPresets
import com.example.data.model.PaymentDirection
import com.example.data.model.PaymentMode
import com.example.data.model.PaymentPartyType
import com.example.data.model.WorkStatus
import com.example.data.util.Formatters
import com.example.data.util.WhatsAppHelper
import com.example.ui.components.AddExtraChargeDialog
import com.example.ui.components.CurrencyInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExtraItemsSummaryBanner
import com.example.ui.components.FinancialTripletRow
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.PresetDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppActionButton
import com.example.ui.components.WorkStatusBadge
import com.example.ui.components.WorkStatusSelectorRow
import com.example.ui.components.WorkTypeChip
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.PendingAmber

@Composable
fun ClientsScreen(
    business: Business?,
    clients: List<ClientRecord>,
    onSaveClient: (
        existingId: String?,
        name: String,
        phone: String,
        workType: String,
        workDescription: String,
        workDate: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        receivedAmount: Double,
        status: WorkStatus,
        onDone: () -> Unit
    ) -> Unit,
    onAddExtraWork: (client: ClientRecord, itemTitle: String, extraAmount: Double, onDone: () -> Unit) -> Unit,
    onUpdateStatus: (clientId: String, status: WorkStatus) -> Unit,
    onDeleteClient: (String) -> Unit,
    onQuickAddPayment: (
        direction: PaymentDirection,
        partyType: PaymentPartyType,
        partyId: String,
        partyName: String,
        projectRef: String,
        date: String,
        amount: Double,
        mode: PaymentMode,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    showAddDialogTrigger: Boolean,
    onConsumeAddDialogTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, CONFIRMED, PENDING, HOLD, CANCELLED
    var editingClient by remember { mutableStateOf<ClientRecord?>(null) }
    var showClientDialog by remember { mutableStateOf(false) }
    var extraWorkTarget by remember { mutableStateOf<ClientRecord?>(null) }
    var paymentTargetClient by remember { mutableStateOf<ClientRecord?>(null) }
    var deleteCandidate by remember { mutableStateOf<ClientRecord?>(null) }

    if (showAddDialogTrigger) {
        editingClient = null
        showClientDialog = true
        onConsumeAddDialogTrigger()
    }

    val filtered = remember(clients, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        clients.filter { client ->
            val matchesSearch = q.isEmpty() ||
                client.name.lowercase().contains(q) ||
                client.phone.contains(q) ||
                client.workType.lowercase().contains(q) ||
                client.workDescription.lowercase().contains(q) ||
                client.extraItemsSummary.lowercase().contains(q)
            val matchesFilter = when (filterMode) {
                "CONFIRMED" -> client.workStatus == WorkStatus.CONFIRMED
                "PENDING" -> client.workStatus == WorkStatus.CONFIRMED && client.balanceDue > 0.0
                "HOLD" -> client.workStatus == WorkStatus.HOLD
                "CANCELLED" -> client.workStatus == WorkStatus.CANCELLED
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    // Confirmed-only summary totals (Hold & Cancelled excluded)
    val confirmedClients = remember(clients) { clients.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val totalWork = remember(confirmedClients) { confirmedClients.sumOf { it.grandTotal } }
    val totalReceived = remember(confirmedClients) { confirmedClients.sumOf { it.receivedAmount } }
    val totalPending = remember(confirmedClients) { confirmedClients.sumOf { it.balanceDue } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Confirmed Work",
                leftValue = totalWork,
                midLabel = "Received",
                midValue = totalReceived,
                rightLabel = "Pending Due",
                rightValue = totalPending
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search client, phone, work type or extra work...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clients_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("All (${clients.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "CONFIRMED",
                        onClick = { filterMode = "CONFIRMED" },
                        label = { Text("Confirmed (${confirmedClients.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "PENDING",
                        onClick = { filterMode = "PENDING" },
                        label = { Text("Pending (${confirmedClients.count { it.balanceDue > 0.0 }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "HOLD",
                        onClick = { filterMode = "HOLD" },
                        label = { Text("Hold (${clients.count { it.workStatus == WorkStatus.HOLD }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "CANCELLED",
                        onClick = { filterMode = "CANCELLED" },
                        label = { Text("Cancelled (${clients.count { it.workStatus == WorkStatus.CANCELLED }})") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.People,
                    title = if (clients.isEmpty()) "No Clients Added Yet" else "No Matching Clients",
                    description = if (clients.isEmpty()) {
                        "Add your first interior project with Work Type, Extra Work items, Status, and WhatsApp reminders."
                    } else {
                        "Try clearing your search or status filter."
                    },
                    actionLabel = "+ Add Client",
                    onAction = {
                        editingClient = null
                        showClientDialog = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { client ->
                ClientItemCard(
                    client = client,
                    onEdit = {
                        editingClient = client
                        showClientDialog = true
                    },
                    onAddExtraWork = { extraWorkTarget = client },
                    onChangeStatus = { newStatus -> onUpdateStatus(client.id, newStatus) },
                    onDelete = { deleteCandidate = client },
                    onRecordPayment = { paymentTargetClient = client },
                    onWhatsAppReminder = {
                        if (business != null) {
                            WhatsAppHelper.sendClientPaymentReminder(context, business, client)
                        }
                    }
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showClientDialog) {
        ClientFormDialog(
            existing = editingClient,
            onDismiss = { showClientDialog = false },
            onSave = { name, phone, workType, workDesc, date, total, extraAmt, extraSum, received, status ->
                onSaveClient(
                    editingClient?.id, name, phone, workType, workDesc, date,
                    total, extraAmt, extraSum, received, status
                ) {
                    showClientDialog = false
                }
            }
        )
    }

    extraWorkTarget?.let { target ->
        AddExtraChargeDialog(
            title = "+ Add Extra Work (${target.name})",
            itemLabel = "Extra Work Description *",
            placeholder = "e.g. Cove lighting, Extra PVC wall panel",
            onDismiss = { extraWorkTarget = null },
            onConfirm = { itemTitle, amt ->
                onAddExtraWork(target, itemTitle, amt) {
                    extraWorkTarget = null
                }
            }
        )
    }

    paymentTargetClient?.let { target ->
        QuickReceivePaymentDialog(
            title = "Receive Payment from ${target.name}",
            subtitle = "${target.workType} • Current Pending: ${Formatters.formatInr(target.balanceDue)}",
            defaultAmount = target.balanceDue,
            onDismiss = { paymentTargetClient = null },
            onConfirm = { amount, mode, date, notes ->
                onQuickAddPayment(
                    PaymentDirection.INCOMING,
                    PaymentPartyType.CLIENT,
                    target.id,
                    target.name,
                    target.workDescription.ifBlank { target.workType },
                    date,
                    amount,
                    mode,
                    notes
                ) {
                    paymentTargetClient = null
                }
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Clean Delete Client?") },
            text = {
                Text(
                    "Permanently delete ${target.name} along with all linked vendor work allocations and payment records from the database? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClient(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ClientItemCard(
    client: ClientRecord,
    onEdit: () -> Unit,
    onAddExtraWork: () -> Unit,
    onChangeStatus: (WorkStatus) -> Unit,
    onDelete: () -> Unit,
    onRecordPayment: () -> Unit,
    onWhatsAppReminder: () -> Unit
) {
    val isExcluded = client.workStatus != WorkStatus.CONFIRMED

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isExcluded) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExcluded) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_card_${client.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = client.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WorkStatusBadge(
                            status = client.workStatus,
                            onChangeStatus = onChangeStatus,
                            modifier = Modifier.testTag("client_status_${client.id}")
                        )
                        WorkTypeChip(label = client.workType)
                        if (client.workStatus == WorkStatus.CONFIRMED) {
                            StatusPill(
                                text = if (client.balanceDue > 0.0) "Due" else "Settled",
                                isPositive = client.balanceDue <= 0.0,
                                isWarning = client.balanceDue > 0.0
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${client.phone} • ${Formatters.formatDisplayDate(client.workDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (client.workDescription.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = client.workDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit client", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete client",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (client.extraAmount > 0.0 || client.extraItemsSummary.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                ExtraItemsSummaryBanner(
                    extraAmount = client.extraAmount,
                    extraSummary = client.extraItemsSummary,
                    label = "Extra Work"
                )
            }

            Spacer(Modifier.height(10.dp))
            FinancialTripletRow(
                leftLabel = if (client.extraAmount > 0.0) "Total (+Extra)" else "Total Work",
                leftValue = client.grandTotal,
                midLabel = "Received",
                midValue = client.receivedAmount,
                rightLabel = "Balance Due",
                rightValue = client.balanceDue
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddExtraWork,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("client_add_extra_${client.id}")
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("+ Extra Work", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRecordPayment,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Receive Pay", maxLines = 1)
                }
            }

            Spacer(Modifier.height(8.dp))
            WhatsAppActionButton(
                label = "WhatsApp Payment Reminder",
                onClick = onWhatsAppReminder,
                modifier = Modifier.fillMaxWidth(),
                testTag = "client_whatsapp_${client.id}"
            )
        }
    }
}

@Composable
private fun ClientFormDialog(
    existing: ClientRecord?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phone: String,
        workType: String,
        workDescription: String,
        workDate: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        receivedAmount: Double,
        status: WorkStatus
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var workType by remember { mutableStateOf(existing?.workType?.ifBlank { "Interior Contracting" } ?: "Interior Contracting") }
    var workDesc by remember { mutableStateOf(existing?.workDescription ?: "") }
    var workDate by remember { mutableStateOf(existing?.workDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()) }
    var totalStr by remember { mutableStateOf(if (existing != null && existing.totalAmount > 0) existing.totalAmount.toLong().toString() else "") }
    var extraStr by remember { mutableStateOf(if (existing != null && existing.extraAmount > 0) existing.extraAmount.toLong().toString() else "") }
    var extraSummary by remember { mutableStateOf(existing?.extraItemsSummary ?: "") }
    var receivedStr by remember { mutableStateOf(if (existing != null && existing.receivedAmount > 0) existing.receivedAmount.toLong().toString() else "") }
    var status by remember { mutableStateOf(existing?.workStatus ?: WorkStatus.CONFIRMED) }
    var error by remember { mutableStateOf<String?>(null) }

    val baseVal = totalStr.toDoubleOrNull() ?: 0.0
    val extraVal = extraStr.toDoubleOrNull() ?: 0.0
    val receivedVal = receivedStr.toDoubleOrNull() ?: 0.0
    val grandTotal = baseVal + extraVal
    val autoBalance = (grandTotal - receivedVal).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add New Client" else "Edit Client") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15); error = null },
                    label = { Text("Phone Number (WhatsApp) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PresetDropdownField(
                    label = "Work Type *",
                    value = workType,
                    presets = DomainPresets.INTERIOR_WORK_TYPES,
                    onValueChange = { workType = it }
                )
                OutlinedTextField(
                    value = workDesc,
                    onValueChange = { workDesc = it },
                    label = { Text("Work Description (e.g. 3BHK False Ceiling + Wiring)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Project Date",
                    isoDate = workDate,
                    onDateSelected = { workDate = it }
                )
                WorkStatusSelectorRow(
                    selected = status,
                    onSelected = { status = it }
                )
                CurrencyInputField(
                    label = "Base Work Amount (₹) *",
                    value = totalStr,
                    onValueChange = { totalStr = it; error = null }
                )
                CurrencyInputField(
                    label = "Extra Work Amount (₹)",
                    value = extraStr,
                    onValueChange = { extraStr = it }
                )
                if (extraVal > 0.0 || extraSummary.isNotBlank()) {
                    OutlinedTextField(
                        value = extraSummary,
                        onValueChange = { extraSummary = it },
                        label = { Text("Extra Work Items Summary") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CurrencyInputField(
                    label = "Amount Received (₹)",
                    value = receivedStr,
                    onValueChange = { receivedStr = it }
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (autoBalance > 0) PendingAmber.copy(alpha = 0.12f) else IncomeGreen.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Grand Total (Base + Extra):", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatInr(grandTotal), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Auto-Calculated Balance Due:", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = Formatters.formatInr(autoBalance),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (autoBalance > 0) PendingAmber else IncomeGreen
                            )
                        }
                    }
                }
                if (!error.isNullOrBlank()) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().isEmpty() -> error = "Enter client name."
                        phone.length < 7 -> error = "Enter a valid phone number."
                        else -> onSave(
                            name.trim(), phone.trim(),
                            workType.trim().ifBlank { "Interior Contracting" },
                            workDesc.trim(), workDate,
                            baseVal, extraVal, extraSummary.trim(),
                            receivedVal, status
                        )
                    }
                }
            ) {
                Text(if (existing == null) "Save Client" else "Update Client")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun QuickReceivePaymentDialog(
    title: String,
    subtitle: String,
    defaultAmount: Double,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, mode: PaymentMode, date: String, notes: String) -> Unit
) {
    var amountStr by remember { mutableStateOf(if (defaultAmount > 0.0) defaultAmount.toLong().toString() else "") }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    var date by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CurrencyInputField(
                    label = "Payment Amount (₹) *",
                    value = amountStr,
                    onValueChange = { amountStr = it; error = null }
                )
                IsoDatePickerField(
                    label = "Payment Date",
                    isoDate = date,
                    onDateSelected = { date = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Reference (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        error = "Enter an amount greater than ₹0."
                    } else {
                        onConfirm(amt, mode, date, notes.trim())
                    }
                }
            ) { Text("Record Payment") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
