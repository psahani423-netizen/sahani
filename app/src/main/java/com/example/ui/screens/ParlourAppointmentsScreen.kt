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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Payments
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
import com.example.data.model.DomainPresets
import com.example.data.model.ParlourAppointment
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
fun ParlourAppointmentsScreen(
    business: Business?,
    appointments: List<ParlourAppointment>,
    onSaveAppointment: (
        existingId: String?,
        clientName: String,
        phone: String,
        serviceType: String,
        service: String,
        appointmentDate: String,
        appointmentDay: String,
        timeSlot: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onAddExtraService: (appt: ParlourAppointment, itemTitle: String, extraAmount: Double, onDone: () -> Unit) -> Unit,
    onUpdateStatus: (appointmentId: String, status: WorkStatus) -> Unit,
    onDeleteAppointment: (String) -> Unit,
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
    var filter by remember { mutableStateOf("ALL") }
    var editingAppt by remember { mutableStateOf<ParlourAppointment?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var extraTarget by remember { mutableStateOf<ParlourAppointment?>(null) }
    var paymentTarget by remember { mutableStateOf<ParlourAppointment?>(null) }
    var deleteCandidate by remember { mutableStateOf<ParlourAppointment?>(null) }

    if (showAddDialogTrigger) {
        editingAppt = null
        showDialog = true
        onConsumeAddDialogTrigger()
    }

    val filtered = remember(appointments, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        appointments.filter { a ->
            val matchesQ = q.isEmpty() ||
                a.clientName.lowercase().contains(q) ||
                a.phone.contains(q) ||
                a.serviceType.lowercase().contains(q) ||
                a.service.lowercase().contains(q) ||
                a.appointmentDay.lowercase().contains(q) ||
                a.timeSlot.lowercase().contains(q)
            val matchesF = when (filter) {
                "CONFIRMED" -> a.workStatus == WorkStatus.CONFIRMED
                "PENDING" -> a.workStatus == WorkStatus.CONFIRMED && a.balanceDue > 0.0
                "HOLD" -> a.workStatus == WorkStatus.HOLD
                "CANCELLED" -> a.workStatus == WorkStatus.CANCELLED
                else -> true
            }
            matchesQ && matchesF
        }
    }

    val confirmed = remember(appointments) { appointments.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val totalValue = remember(confirmed) { confirmed.sumOf { it.grandTotal } }
    val totalPaid = remember(confirmed) { confirmed.sumOf { it.paidAmount } }
    val totalPending = remember(confirmed) { confirmed.sumOf { it.balanceDue } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Confirmed Slots",
                leftValue = totalValue,
                midLabel = "Received",
                midValue = totalPaid,
                rightLabel = "Pending",
                rightValue = totalPending
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search client, day, time slot or service...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appointments_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == "ALL",
                        onClick = { filter = "ALL" },
                        label = { Text("All (${appointments.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "CONFIRMED",
                        onClick = { filter = "CONFIRMED" },
                        label = { Text("Confirmed (${confirmed.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "PENDING",
                        onClick = { filter = "PENDING" },
                        label = { Text("Pending (${confirmed.count { it.balanceDue > 0.0 }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "HOLD",
                        onClick = { filter = "HOLD" },
                        label = { Text("Hold (${appointments.count { it.workStatus == WorkStatus.HOLD }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "CANCELLED",
                        onClick = { filter = "CANCELLED" },
                        label = { Text("Cancelled (${appointments.count { it.workStatus == WorkStatus.CANCELLED }})") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.EventAvailable,
                    title = if (appointments.isEmpty()) "No Appointments Scheduled" else "No Matching Appointments",
                    description = "Schedule parlour appointments with Day, Date, Time Slot, Service Type, Extra Services, Status, and WhatsApp reminders.",
                    actionLabel = "+ Schedule Appointment",
                    onAction = {
                        editingAppt = null
                        showDialog = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { appt ->
                val isExcluded = appt.workStatus != WorkStatus.CONFIRMED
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appointment_card_${appt.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Day, Date & Time Slot Highlight Pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${appt.appointmentDay.ifBlank { Formatters.dayOfWeekFromIsoDate(appt.appointmentDate) }}, ${Formatters.formatDisplayDate(appt.appointmentDate)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = appt.timeSlot,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appt.clientName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WorkStatusBadge(
                                        status = appt.workStatus,
                                        onChangeStatus = { onUpdateStatus(appt.id, it) }
                                    )
                                    WorkTypeChip(label = appt.serviceType)
                                    if (appt.workStatus == WorkStatus.CONFIRMED) {
                                        StatusPill(
                                            text = if (appt.balanceDue > 0) "Due" else "Paid",
                                            isPositive = appt.balanceDue <= 0,
                                            isWarning = appt.balanceDue > 0
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = appt.service,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = appt.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (appt.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = appt.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { editingAppt = appt; showDialog = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit appointment", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteCandidate = appt },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete appointment", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (appt.extraAmount > 0.0 || appt.extraItemsSummary.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            ExtraItemsSummaryBanner(
                                extraAmount = appt.extraAmount,
                                extraSummary = appt.extraItemsSummary,
                                label = "Extra Services"
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        FinancialTripletRow(
                            leftLabel = if (appt.extraAmount > 0.0) "Total (+Extra)" else "Total",
                            leftValue = appt.grandTotal,
                            midLabel = "Paid",
                            midValue = appt.paidAmount,
                            rightLabel = "Balance",
                            rightValue = appt.balanceDue
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { extraTarget = appt },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("appointment_add_extra_${appt.id}")
                            ) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Extra Service", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { paymentTarget = appt },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pay", maxLines = 1)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        WhatsAppActionButton(
                            label = "WhatsApp Slot & Balance Reminder",
                            onClick = {
                                if (business != null) {
                                    WhatsAppHelper.sendParlourAppointmentReminder(context, business, appt)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "appointment_whatsapp_${appt.id}"
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showDialog) {
        AppointmentFormDialog(
            existing = editingAppt,
            onDismiss = { showDialog = false },
            onSave = { name, phone, serviceType, service, date, day, slot, total, extraAmt, extraSum, paid, status, notes ->
                onSaveAppointment(
                    editingAppt?.id, name, phone, serviceType, service,
                    date, day, slot, total, extraAmt, extraSum, paid, status, notes
                ) {
                    showDialog = false
                }
            }
        )
    }

    extraTarget?.let { appt ->
        AddExtraChargeDialog(
            title = "+ Add Extra Service (${appt.clientName})",
            itemLabel = "Extra Service Name *",
            placeholder = "e.g. Eyebrow Threading, Hair Spa, Mehndi",
            onDismiss = { extraTarget = null },
            onConfirm = { itemTitle, amt ->
                onAddExtraService(appt, itemTitle, amt) { extraTarget = null }
            }
        )
    }

    paymentTarget?.let { appt ->
        QuickReceivePaymentDialog(
            title = "Payment from ${appt.clientName}",
            subtitle = "${appt.appointmentDay} ${appt.timeSlot} • Pending: ${Formatters.formatInr(appt.balanceDue)}",
            defaultAmount = appt.balanceDue,
            onDismiss = { paymentTarget = null },
            onConfirm = { amt, mode, date, notes ->
                onQuickAddPayment(
                    PaymentDirection.INCOMING,
                    PaymentPartyType.APPOINTMENT,
                    appt.id,
                    appt.clientName,
                    "${appt.service} (${appt.timeSlot})",
                    date,
                    amt,
                    mode,
                    notes
                ) { paymentTarget = null }
            }
        )
    }

    deleteCandidate?.let { appt ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Clean Delete Appointment?") },
            text = { Text("Permanently remove appointment for ${appt.clientName} (${appt.appointmentDay}, ${appt.timeSlot}) and its linked payments from the database?") },
            confirmButton = {
                Button(
                    onClick = { onDeleteAppointment(appt.id); deleteCandidate = null },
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
private fun AppointmentFormDialog(
    existing: ParlourAppointment?,
    onDismiss: () -> Unit,
    onSave: (
        name: String, phone: String, serviceType: String, service: String,
        date: String, day: String, timeSlot: String,
        total: Double, extraAmt: Double, extraSum: String, paid: Double,
        status: WorkStatus, notes: String
    ) -> Unit
) {
    val initialDate = existing?.appointmentDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()
    var name by remember { mutableStateOf(existing?.clientName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var serviceType by remember { mutableStateOf(existing?.serviceType?.ifBlank { "Skin / Facial" } ?: "Skin / Facial") }
    var service by remember { mutableStateOf(existing?.service ?: "") }
    var date by remember { mutableStateOf(initialDate) }
    var day by remember { mutableStateOf(existing?.appointmentDay?.ifBlank { Formatters.dayOfWeekFromIsoDate(initialDate) } ?: Formatters.dayOfWeekFromIsoDate(initialDate)) }
    var timeSlot by remember { mutableStateOf(existing?.timeSlot?.ifBlank { "11:30 AM" } ?: "11:30 AM") }
    var totalStr by remember { mutableStateOf(if (existing != null && existing.totalAmount > 0) existing.totalAmount.toLong().toString() else "") }
    var extraStr by remember { mutableStateOf(if (existing != null && existing.extraAmount > 0) existing.extraAmount.toLong().toString() else "") }
    var extraSummary by remember { mutableStateOf(existing?.extraItemsSummary ?: "") }
    var paidStr by remember { mutableStateOf(if (existing != null && existing.paidAmount > 0) existing.paidAmount.toLong().toString() else "") }
    var status by remember { mutableStateOf(existing?.workStatus ?: WorkStatus.CONFIRMED) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val baseVal = totalStr.toDoubleOrNull() ?: 0.0
    val extraVal = extraStr.toDoubleOrNull() ?: 0.0
    val paidVal = paidStr.toDoubleOrNull() ?: 0.0
    val grandTotal = baseVal + extraVal
    val bal = (grandTotal - paidVal).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Schedule Appointment" else "Edit Appointment") },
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
                IsoDatePickerField(
                    label = "Appointment Date *",
                    isoDate = date,
                    onDateSelected = { picked ->
                        date = picked
                        day = Formatters.dayOfWeekFromIsoDate(picked)
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it },
                        label = { Text("Day") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f)
                    )
                    PresetDropdownField(
                        label = "Time Slot *",
                        value = timeSlot,
                        presets = DomainPresets.APPOINTMENT_TIME_SLOTS,
                        onValueChange = { timeSlot = it },
                        modifier = Modifier.weight(0.55f)
                    )
                }
                PresetDropdownField(
                    label = "Service Type *",
                    value = serviceType,
                    presets = DomainPresets.PARLOUR_SERVICE_TYPES,
                    onValueChange = { serviceType = it }
                )
                OutlinedTextField(
                    value = service,
                    onValueChange = { service = it; error = null },
                    label = { Text("Service Details (e.g. Gold Facial + Hair Cut) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                WorkStatusSelectorRow(selected = status, onSelected = { status = it })
                CurrencyInputField(label = "Base Amount (₹) *", value = totalStr, onValueChange = { totalStr = it })
                CurrencyInputField(label = "Extra Services Amount (₹)", value = extraStr, onValueChange = { extraStr = it })
                if (extraVal > 0.0 || extraSummary.isNotBlank()) {
                    OutlinedTextField(
                        value = extraSummary,
                        onValueChange = { extraSummary = it },
                        label = { Text("Extra Services Summary") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CurrencyInputField(label = "Advance / Paid Amount (₹)", value = paidStr, onValueChange = { paidStr = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (e.g. Artist assigned, preferences)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (bal > 0) PendingAmber.copy(alpha = 0.12f) else IncomeGreen.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Grand Total:", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatInr(grandTotal), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Balance Due:", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = Formatters.formatInr(bal),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (bal > 0) PendingAmber else IncomeGreen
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
            Button(onClick = {
                when {
                    name.trim().isEmpty() -> error = "Enter client name."
                    phone.length < 7 -> error = "Enter valid phone number."
                    service.trim().isEmpty() -> error = "Enter service details."
                    timeSlot.trim().isEmpty() -> error = "Select or enter a time slot."
                    else -> onSave(
                        name.trim(), phone.trim(),
                        serviceType.trim().ifBlank { "Skin / Facial" },
                        service.trim(), date,
                        day.trim().ifBlank { Formatters.dayOfWeekFromIsoDate(date) },
                        timeSlot.trim(), baseVal, extraVal, extraSummary.trim(),
                        paidVal, status, notes.trim()
                    )
                }
            }) { Text(if (existing == null) "Save Slot" else "Update Slot") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
