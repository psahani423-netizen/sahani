package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.BusinessType
import com.example.data.model.ClientRecord
import com.example.data.model.ParlourAppointment
import com.example.data.model.ParlourBooking
import com.example.data.model.ParlourStudent
import com.example.data.model.PaymentDirection
import com.example.data.model.PaymentMode
import com.example.data.model.PaymentPartyType
import com.example.data.model.PaymentRecord
import com.example.data.model.VendorProject
import com.example.data.model.VendorRecord
import com.example.data.util.Formatters
import com.example.data.util.WhatsAppHelper
import com.example.ui.components.CurrencyInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialTripletRow
import com.example.ui.components.IsoDatePickerField
import com.example.ui.theme.ExpenseCrimson
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WhatsAppGreen

@Composable
fun PaymentsScreen(
    business: Business?,
    payments: List<PaymentRecord>,
    clients: List<ClientRecord>,
    vendors: List<VendorRecord>,
    vendorProjects: List<VendorProject>,
    bookings: List<ParlourBooking>,
    appointments: List<ParlourAppointment>,
    students: List<ParlourStudent>,
    onAddPayment: (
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
    onUpdatePayment: (
        original: PaymentRecord,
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
    onDeletePayment: (PaymentRecord) -> Unit,
    showAddDialogTrigger: Boolean,
    onConsumeAddDialogTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isParlour = business?.businessType == BusinessType.PARLOUR
    var searchQuery by remember { mutableStateOf("") }
    var directionFilter by remember { mutableStateOf("ALL") } // ALL, INCOMING, OUTGOING, STAFF_EXP
    var editingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<PaymentRecord?>(null) }

    if (showAddDialogTrigger) {
        editingPayment = null
        showPaymentDialog = true
        onConsumeAddDialogTrigger()
    }

    val filtered = remember(payments, searchQuery, directionFilter) {
        payments.filter { p ->
            val q = searchQuery.trim().lowercase()
            val matchesQ = q.isEmpty() ||
                p.partyName.lowercase().contains(q) ||
                p.projectRef.lowercase().contains(q) ||
                p.paymentMode.lowercase().contains(q) ||
                p.paymentPartyType.label.lowercase().contains(q) ||
                p.notes.lowercase().contains(q)
            val matchesDir = when (directionFilter) {
                "INCOMING" -> p.paymentDirection == PaymentDirection.INCOMING
                "OUTGOING" -> p.paymentDirection == PaymentDirection.OUTGOING
                "STAFF_EXP" -> p.paymentPartyType == PaymentPartyType.STAFF || p.paymentPartyType == PaymentPartyType.EXPENSE
                else -> true
            }
            matchesQ && matchesDir
        }
    }

    val totalIn = remember(payments) {
        payments.filter { it.paymentDirection == PaymentDirection.INCOMING }.sumOf { it.amount }
    }
    val totalOut = remember(payments) {
        payments.filter { it.paymentDirection == PaymentDirection.OUTGOING }.sumOf { it.amount }
    }

    fun resolvePhoneForPayment(p: PaymentRecord): String? {
        if (p.partyId.isBlank()) return null
        return when (p.paymentPartyType) {
            PaymentPartyType.CLIENT -> clients.firstOrNull { it.id == p.partyId }?.phone
            PaymentPartyType.VENDOR -> vendorProjects.firstOrNull { it.id == p.partyId }?.vendorPhone
                ?: vendors.firstOrNull { it.name.equals(p.partyName, ignoreCase = true) }?.phone
            PaymentPartyType.BOOKING -> bookings.firstOrNull { it.id == p.partyId }?.phone
            PaymentPartyType.APPOINTMENT -> appointments.firstOrNull { it.id == p.partyId }?.phone
            PaymentPartyType.STUDENT -> students.firstOrNull { it.id == p.partyId }?.phone
            else -> null
        }?.takeIf { it.length >= 7 }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Net Flow",
                leftValue = totalIn - totalOut,
                midLabel = "Total In",
                midValue = totalIn,
                rightLabel = "Total Out",
                rightValue = totalOut
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search party, project, staff, UPI/Cash/Bank...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payments_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = directionFilter == "ALL",
                        onClick = { directionFilter = "ALL" },
                        label = { Text("All (${payments.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = directionFilter == "INCOMING",
                        onClick = { directionFilter = "INCOMING" },
                        label = { Text("Incoming") }
                    )
                }
                item {
                    FilterChip(
                        selected = directionFilter == "OUTGOING",
                        onClick = { directionFilter = "OUTGOING" },
                        label = { Text("Outgoing") }
                    )
                }
                item {
                    FilterChip(
                        selected = directionFilter == "STAFF_EXP",
                        onClick = { directionFilter = "STAFF_EXP" },
                        label = { Text("Staff & Expenses") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "No Payments Logged Yet",
                    description = if (isParlour) {
                        "Record booking/appointment payments, student fees, staff payouts, and parlour expenses. Linked balances automatically update."
                    } else {
                        "Record incoming client receipts, outgoing vendor payouts, staff payouts, and expenses. Linked balances automatically update."
                    },
                    actionLabel = "+ Add Payment",
                    onAction = {
                        editingPayment = null
                        showPaymentDialog = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { payment ->
                val phone = resolvePhoneForPayment(payment)
                PaymentLedgerCard(
                    payment = payment,
                    canSendReceipt = phone != null && business != null,
                    onWhatsAppReceipt = {
                        if (phone != null && business != null) {
                            WhatsAppHelper.sendPaymentReceipt(context, business, payment, phone)
                        }
                    },
                    onEdit = {
                        editingPayment = payment
                        showPaymentDialog = true
                    },
                    onDelete = { deleteCandidate = payment }
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showPaymentDialog) {
        PaymentFormDialog(
            isParlour = isParlour,
            existing = editingPayment,
            clients = clients,
            vendorProjects = vendorProjects,
            bookings = bookings,
            appointments = appointments,
            students = students,
            onDismiss = { showPaymentDialog = false },
            onSave = { dir, pType, pId, pName, projRef, date, amt, mode, notes ->
                val orig = editingPayment
                if (orig == null) {
                    onAddPayment(dir, pType, pId, pName, projRef, date, amt, mode, notes) {
                        showPaymentDialog = false
                    }
                } else {
                    onUpdatePayment(orig, dir, pType, pId, pName, projRef, date, amt, mode, notes) {
                        showPaymentDialog = false
                    }
                }
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Payment Entry?") },
            text = {
                Text(
                    "Deleting this ${Formatters.formatInr(target.amount)} entry for ${target.partyName} will automatically reverse its balance adjustment."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePayment(target)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PaymentLedgerCard(
    payment: PaymentRecord,
    canSendReceipt: Boolean,
    onWhatsAppReceipt: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncoming = payment.paymentDirection == PaymentDirection.INCOMING
    val accent = if (isIncoming) IncomeGreen else ExpenseCrimson

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_card_${payment.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncoming) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = payment.paymentDirection.label,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = payment.partyName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (payment.projectRef.isNotBlank()) {
                    Text(
                        text = payment.projectRef,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = Formatters.formatDisplayDate(payment.paymentDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = payment.mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = payment.paymentPartyType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (payment.notes.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = payment.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isIncoming) "+" else "−"}${Formatters.formatInr(payment.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    if (canSendReceipt) {
                        IconButton(onClick = onWhatsAppReceipt, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "WhatsApp Payment Receipt",
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit payment", modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete payment",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentFormDialog(
    isParlour: Boolean,
    existing: PaymentRecord?,
    clients: List<ClientRecord>,
    vendorProjects: List<VendorProject>,
    bookings: List<ParlourBooking>,
    appointments: List<ParlourAppointment>,
    students: List<ParlourStudent>,
    onDismiss: () -> Unit,
    onSave: (
        direction: PaymentDirection,
        partyType: PaymentPartyType,
        partyId: String,
        partyName: String,
        projectRef: String,
        paymentDate: String,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String
    ) -> Unit
) {
    val availableTypes = if (isParlour) {
        listOf(
            PaymentPartyType.BOOKING,
            PaymentPartyType.APPOINTMENT,
            PaymentPartyType.STUDENT,
            PaymentPartyType.STAFF,
            PaymentPartyType.EXPENSE
        )
    } else {
        listOf(
            PaymentPartyType.CLIENT,
            PaymentPartyType.VENDOR,
            PaymentPartyType.STAFF,
            PaymentPartyType.EXPENSE
        )
    }

    var partyType by remember {
        mutableStateOf(
            existing?.paymentPartyType?.takeIf { it in availableTypes } ?: availableTypes.first()
        )
    }
    var direction by remember(partyType) {
        mutableStateOf(
            existing?.paymentDirection ?: when (partyType) {
                PaymentPartyType.VENDOR, PaymentPartyType.STAFF, PaymentPartyType.EXPENSE -> PaymentDirection.OUTGOING
                else -> PaymentDirection.INCOMING
            }
        )
    }
    var selectedPartyId by remember { mutableStateOf(existing?.partyId ?: "") }
    var partyName by remember { mutableStateOf(existing?.partyName ?: "") }
    var projectRef by remember { mutableStateOf(existing?.projectRef ?: "") }
    var paymentDate by remember { mutableStateOf(existing?.paymentDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()) }
    var amountStr by remember { mutableStateOf(if (existing != null && existing.amount > 0) existing.amount.toLong().toString() else "") }
    var paymentMode by remember { mutableStateOf(existing?.mode ?: PaymentMode.UPI) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Record Payment" else "Edit Payment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Payment Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableTypes) { pt ->
                        FilterChip(
                            selected = partyType == pt,
                            onClick = {
                                partyType = pt
                                direction = when (pt) {
                                    PaymentPartyType.VENDOR, PaymentPartyType.STAFF, PaymentPartyType.EXPENSE -> PaymentDirection.OUTGOING
                                    else -> PaymentDirection.INCOMING
                                }
                                selectedPartyId = ""
                            },
                            label = {
                                Text(
                                    when (pt) {
                                        PaymentPartyType.CLIENT -> "Client In"
                                        PaymentPartyType.VENDOR -> "Vendor Out"
                                        PaymentPartyType.BOOKING -> "Booking In"
                                        PaymentPartyType.APPOINTMENT -> "Appt In"
                                        PaymentPartyType.STUDENT -> "Student Fee"
                                        PaymentPartyType.STAFF -> "Staff Payout"
                                        PaymentPartyType.EXPENSE -> "Expense"
                                    }
                                )
                            }
                        )
                    }
                }

                // Linked Entity Picker (auto-updates linked record balances)
                if (partyType != PaymentPartyType.EXPENSE && partyType != PaymentPartyType.STAFF) {
                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = when {
                                    selectedPartyId.isNotBlank() -> "Linked: $partyName ($projectRef)"
                                    partyType == PaymentPartyType.CLIENT -> "Link to Existing Client"
                                    partyType == PaymentPartyType.VENDOR -> "Link to Vendor Project"
                                    partyType == PaymentPartyType.BOOKING -> "Link to Parlour Booking"
                                    partyType == PaymentPartyType.APPOINTMENT -> "Link to Appointment"
                                    else -> "Link to Student"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            when (partyType) {
                                PaymentPartyType.CLIENT -> {
                                    if (clients.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No clients yet — type manually below") }, onClick = { dropdownExpanded = false })
                                    } else {
                                        clients.forEach { c ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("${c.name} (${c.workStatus.label})", fontWeight = FontWeight.SemiBold)
                                                        Text("Due: ${Formatters.formatInr(c.balanceDue)} • ${c.workType}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                },
                                                onClick = {
                                                    selectedPartyId = c.id
                                                    partyName = c.name
                                                    projectRef = c.workDescription.ifBlank { c.workType }
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                PaymentPartyType.VENDOR -> {
                                    if (vendorProjects.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No vendor projects yet — type manually below") }, onClick = { dropdownExpanded = false })
                                    } else {
                                        vendorProjects.forEach { vp ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("${vp.vendorName} → ${vp.clientName}", fontWeight = FontWeight.SemiBold)
                                                        Text("Remaining: ${Formatters.formatInr(vp.balanceRemaining)} • ${vp.workType}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                },
                                                onClick = {
                                                    selectedPartyId = vp.id
                                                    partyName = vp.vendorName
                                                    projectRef = vp.clientName
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                PaymentPartyType.BOOKING -> {
                                    if (bookings.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No bookings yet — type manually below") }, onClick = { dropdownExpanded = false })
                                    } else {
                                        bookings.forEach { b ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("${b.clientName} • ${b.service}", fontWeight = FontWeight.SemiBold)
                                                        Text("Due: ${Formatters.formatInr(b.balanceDue)}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                },
                                                onClick = {
                                                    selectedPartyId = b.id
                                                    partyName = b.clientName
                                                    projectRef = b.service
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                PaymentPartyType.APPOINTMENT -> {
                                    if (appointments.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No appointments yet — type manually below") }, onClick = { dropdownExpanded = false })
                                    } else {
                                        appointments.forEach { a ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("${a.clientName} • ${a.appointmentDay} ${a.timeSlot}", fontWeight = FontWeight.SemiBold)
                                                        Text("Due: ${Formatters.formatInr(a.balanceDue)} • ${a.service}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                },
                                                onClick = {
                                                    selectedPartyId = a.id
                                                    partyName = a.clientName
                                                    projectRef = "${a.service} (${a.timeSlot})"
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                PaymentPartyType.STUDENT -> {
                                    if (students.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No students yet — type manually below") }, onClick = { dropdownExpanded = false })
                                    } else {
                                        students.forEach { s ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("${s.studentName} • ${s.course}", fontWeight = FontWeight.SemiBold)
                                                        Text("Fee Due: ${Formatters.formatInr(s.balanceDue)}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                },
                                                onClick = {
                                                    selectedPartyId = s.id
                                                    partyName = s.studentName
                                                    projectRef = s.course
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                PaymentPartyType.STAFF, PaymentPartyType.EXPENSE -> Unit
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it; error = null },
                    label = {
                        Text(
                            when (partyType) {
                                PaymentPartyType.STAFF -> "Staff / Beautician / Worker Name *"
                                PaymentPartyType.EXPENSE -> "Expense Title / Vendor *"
                                else -> "Party Name *"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = projectRef,
                    onValueChange = { projectRef = it },
                    label = {
                        Text(
                            when (partyType) {
                                PaymentPartyType.STAFF -> "Salary / Commission / Shift Ref"
                                PaymentPartyType.EXPENSE -> "Products / Rent / Utility Ref"
                                else -> if (isParlour) "Service / Slot / Course Ref" else "Client Project Reference"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CurrencyInputField(
                    label = "Amount (₹) *",
                    value = amountStr,
                    onValueChange = { amountStr = it; error = null }
                )
                IsoDatePickerField(
                    label = "Payment Date",
                    isoDate = paymentDate,
                    onDateSelected = { paymentDate = it }
                )
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMode.entries.forEach { m ->
                        FilterChip(
                            selected = paymentMode == m,
                            onClick = { paymentMode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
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
                    when {
                        partyName.trim().isEmpty() -> error = "Enter party name."
                        amt <= 0.0 -> error = "Enter an amount greater than ₹0."
                        else -> onSave(
                            direction,
                            partyType,
                            selectedPartyId,
                            partyName.trim(),
                            projectRef.trim(),
                            paymentDate,
                            amt,
                            paymentMode,
                            notes.trim()
                        )
                    }
                }
            ) {
                Text(if (existing == null) "Save Payment" else "Update Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
