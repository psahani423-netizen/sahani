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
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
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
import com.example.data.model.ParlourBooking
import com.example.data.model.ParlourStudent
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
fun ParlourBookingsScreen(
    business: Business?,
    bookings: List<ParlourBooking>,
    onSaveBooking: (
        existingId: String?,
        clientName: String,
        phone: String,
        serviceType: String,
        service: String,
        bookingDate: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus,
        onDone: () -> Unit
    ) -> Unit,
    onAddExtraService: (booking: ParlourBooking, itemTitle: String, extraAmount: Double, onDone: () -> Unit) -> Unit,
    onUpdateStatus: (bookingId: String, status: WorkStatus) -> Unit,
    onDeleteBooking: (String) -> Unit,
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
    var editingBooking by remember { mutableStateOf<ParlourBooking?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var extraTarget by remember { mutableStateOf<ParlourBooking?>(null) }
    var paymentTarget by remember { mutableStateOf<ParlourBooking?>(null) }
    var deleteCandidate by remember { mutableStateOf<ParlourBooking?>(null) }

    if (showAddDialogTrigger) {
        editingBooking = null
        showDialog = true
        onConsumeAddDialogTrigger()
    }

    val filtered = remember(bookings, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        bookings.filter { b ->
            val matchesQ = q.isEmpty() ||
                b.clientName.lowercase().contains(q) ||
                b.phone.contains(q) ||
                b.serviceType.lowercase().contains(q) ||
                b.service.lowercase().contains(q) ||
                b.extraItemsSummary.lowercase().contains(q)
            val matchesF = when (filter) {
                "CONFIRMED" -> b.workStatus == WorkStatus.CONFIRMED
                "PENDING" -> b.workStatus == WorkStatus.CONFIRMED && b.balanceDue > 0.0
                "HOLD" -> b.workStatus == WorkStatus.HOLD
                "CANCELLED" -> b.workStatus == WorkStatus.CANCELLED
                else -> true
            }
            matchesQ && matchesF
        }
    }

    val confirmed = remember(bookings) { bookings.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val totalAmount = remember(confirmed) { confirmed.sumOf { it.grandTotal } }
    val totalPaid = remember(confirmed) { confirmed.sumOf { it.paidAmount } }
    val totalPending = remember(confirmed) { confirmed.sumOf { it.balanceDue } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Confirmed",
                leftValue = totalAmount,
                midLabel = "Paid",
                midValue = totalPaid,
                rightLabel = "Pending",
                rightValue = totalPending
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search client, phone, makeup/hair/mehndi service...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bookings_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == "ALL",
                        onClick = { filter = "ALL" },
                        label = { Text("All (${bookings.size})") }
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
                        label = { Text("Hold (${bookings.count { it.workStatus == WorkStatus.HOLD }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "CANCELLED",
                        onClick = { filter = "CANCELLED" },
                        label = { Text("Cancelled (${bookings.count { it.workStatus == WorkStatus.CANCELLED }})") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Spa,
                    title = if (bookings.isEmpty()) "No Parlour Bookings Yet" else "No Matching Bookings",
                    description = "Add Bridal/Party Makeup, Hair, Skin/Facial, Mehndi, or Nail Art bookings with Extra Services, Status, and WhatsApp reminders.",
                    actionLabel = "+ Add Booking",
                    onAction = {
                        editingBooking = null
                        showDialog = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { booking ->
                val isExcluded = booking.workStatus != WorkStatus.CONFIRMED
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
                        .testTag("booking_card_${booking.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = booking.clientName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WorkStatusBadge(
                                        status = booking.workStatus,
                                        onChangeStatus = { onUpdateStatus(booking.id, it) }
                                    )
                                    WorkTypeChip(label = booking.serviceType)
                                    if (booking.workStatus == WorkStatus.CONFIRMED) {
                                        StatusPill(
                                            text = if (booking.balanceDue > 0) "Due" else "Paid",
                                            isPositive = booking.balanceDue <= 0,
                                            isWarning = booking.balanceDue > 0
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = booking.service,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${booking.phone} • ${Formatters.formatDisplayDate(booking.bookingDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { editingBooking = booking; showDialog = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit booking", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteCandidate = booking },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete booking", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (booking.extraAmount > 0.0 || booking.extraItemsSummary.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            ExtraItemsSummaryBanner(
                                extraAmount = booking.extraAmount,
                                extraSummary = booking.extraItemsSummary,
                                label = "Extra Services"
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        FinancialTripletRow(
                            leftLabel = if (booking.extraAmount > 0.0) "Total (+Extra)" else "Total",
                            leftValue = booking.grandTotal,
                            midLabel = "Paid",
                            midValue = booking.paidAmount,
                            rightLabel = "Balance",
                            rightValue = booking.balanceDue
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { extraTarget = booking },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("booking_add_extra_${booking.id}")
                            ) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Extra Service", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { paymentTarget = booking },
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
                            label = "WhatsApp Payment Reminder",
                            onClick = {
                                if (business != null) {
                                    WhatsAppHelper.sendParlourBookingReminder(context, business, booking)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "booking_whatsapp_${booking.id}"
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showDialog) {
        BookingFormDialog(
            existing = editingBooking,
            onDismiss = { showDialog = false },
            onSave = { name, phone, serviceType, service, date, total, extraAmt, extraSum, paid, status ->
                onSaveBooking(
                    editingBooking?.id, name, phone, serviceType, service, date,
                    total, extraAmt, extraSum, paid, status
                ) {
                    showDialog = false
                }
            }
        )
    }

    extraTarget?.let { b ->
        AddExtraChargeDialog(
            title = "+ Add Extra Service (${b.clientName})",
            itemLabel = "Extra Service Name *",
            placeholder = "e.g. Hair Extensions, Saree Draping, Nail Art",
            onDismiss = { extraTarget = null },
            onConfirm = { itemTitle, amt ->
                onAddExtraService(b, itemTitle, amt) { extraTarget = null }
            }
        )
    }

    paymentTarget?.let { b ->
        QuickReceivePaymentDialog(
            title = "Payment from ${b.clientName}",
            subtitle = "${b.serviceType}: ${b.service} • Pending: ${Formatters.formatInr(b.balanceDue)}",
            defaultAmount = b.balanceDue,
            onDismiss = { paymentTarget = null },
            onConfirm = { amt, mode, date, notes ->
                onQuickAddPayment(
                    PaymentDirection.INCOMING,
                    PaymentPartyType.BOOKING,
                    b.id,
                    b.clientName,
                    b.service,
                    date,
                    amt,
                    mode,
                    notes
                ) { paymentTarget = null }
            }
        )
    }

    deleteCandidate?.let { b ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Clean Delete Booking?") },
            text = { Text("Permanently delete booking for ${b.clientName} (${b.service}) and its linked payment records from the database?") },
            confirmButton = {
                Button(
                    onClick = { onDeleteBooking(b.id); deleteCandidate = null },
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
private fun BookingFormDialog(
    existing: ParlourBooking?,
    onDismiss: () -> Unit,
    onSave: (
        name: String, phone: String, serviceType: String, service: String,
        date: String, total: Double, extraAmt: Double, extraSum: String, paid: Double, status: WorkStatus
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.clientName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var serviceType by remember { mutableStateOf(existing?.serviceType?.ifBlank { "Bridal Makeup" } ?: "Bridal Makeup") }
    var service by remember { mutableStateOf(existing?.service ?: "") }
    var date by remember { mutableStateOf(existing?.bookingDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()) }
    var totalStr by remember { mutableStateOf(if (existing != null && existing.totalAmount > 0) existing.totalAmount.toLong().toString() else "") }
    var extraStr by remember { mutableStateOf(if (existing != null && existing.extraAmount > 0) existing.extraAmount.toLong().toString() else "") }
    var extraSummary by remember { mutableStateOf(existing?.extraItemsSummary ?: "") }
    var paidStr by remember { mutableStateOf(if (existing != null && existing.paidAmount > 0) existing.paidAmount.toLong().toString() else "") }
    var status by remember { mutableStateOf(existing?.workStatus ?: WorkStatus.CONFIRMED) }
    var error by remember { mutableStateOf<String?>(null) }

    val baseVal = totalStr.toDoubleOrNull() ?: 0.0
    val extraVal = extraStr.toDoubleOrNull() ?: 0.0
    val paidVal = paidStr.toDoubleOrNull() ?: 0.0
    val grandTotal = baseVal + extraVal
    val bal = (grandTotal - paidVal).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Parlour Booking" else "Edit Booking") },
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
                    label = "Service Type *",
                    value = serviceType,
                    presets = DomainPresets.PARLOUR_SERVICE_TYPES,
                    onValueChange = { serviceType = it }
                )
                OutlinedTextField(
                    value = service,
                    onValueChange = { service = it; error = null },
                    label = { Text("Service Details (e.g. HD Bridal Package) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Booking Date",
                    isoDate = date,
                    onDateSelected = { date = it }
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
                CurrencyInputField(label = "Paid Amount (₹)", value = paidStr, onValueChange = { paidStr = it })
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
                    else -> onSave(
                        name.trim(), phone.trim(),
                        serviceType.trim().ifBlank { "Bridal Makeup" },
                        service.trim(), date, baseVal, extraVal, extraSummary.trim(), paidVal, status
                    )
                }
            }) { Text(if (existing == null) "Save Booking" else "Update Booking") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ParlourStudentsScreen(
    business: Business?,
    students: List<ParlourStudent>,
    onSaveStudent: (
        existingId: String?,
        studentName: String,
        phone: String,
        courseType: String,
        course: String,
        enrollmentDate: String,
        totalFee: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus,
        onDone: () -> Unit
    ) -> Unit,
    onAddExtraCourseFee: (student: ParlourStudent, itemTitle: String, extraAmount: Double, onDone: () -> Unit) -> Unit,
    onUpdateStatus: (studentId: String, status: WorkStatus) -> Unit,
    onDeleteStudent: (String) -> Unit,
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
    var editingStudent by remember { mutableStateOf<ParlourStudent?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var extraFeeTarget by remember { mutableStateOf<ParlourStudent?>(null) }
    var paymentTarget by remember { mutableStateOf<ParlourStudent?>(null) }
    var deleteCandidate by remember { mutableStateOf<ParlourStudent?>(null) }

    if (showAddDialogTrigger) {
        editingStudent = null
        showDialog = true
        onConsumeAddDialogTrigger()
    }

    val filtered = remember(students, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        students.filter { s ->
            val matchesQ = q.isEmpty() ||
                s.studentName.lowercase().contains(q) ||
                s.phone.contains(q) ||
                s.courseType.lowercase().contains(q) ||
                s.course.lowercase().contains(q) ||
                s.extraItemsSummary.lowercase().contains(q)
            val matchesF = when (filter) {
                "CONFIRMED" -> s.workStatus == WorkStatus.CONFIRMED
                "PENDING" -> s.workStatus == WorkStatus.CONFIRMED && s.balanceDue > 0.0
                "HOLD" -> s.workStatus == WorkStatus.HOLD
                "CANCELLED" -> s.workStatus == WorkStatus.CANCELLED
                else -> true
            }
            matchesQ && matchesF
        }
    }

    val confirmed = remember(students) { students.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val totalFees = remember(confirmed) { confirmed.sumOf { it.grandTotal } }
    val totalPaid = remember(confirmed) { confirmed.sumOf { it.paidAmount } }
    val totalDue = remember(confirmed) { confirmed.sumOf { it.balanceDue } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Confirmed Fees",
                leftValue = totalFees,
                midLabel = "Paid",
                midValue = totalPaid,
                rightLabel = "Fee Due",
                rightValue = totalDue
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search student, phone or beauty/makeup course...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("students_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == "ALL",
                        onClick = { filter = "ALL" },
                        label = { Text("All (${students.size})") }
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
                        label = { Text("Fee Due (${confirmed.count { it.balanceDue > 0.0 }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "HOLD",
                        onClick = { filter = "HOLD" },
                        label = { Text("Hold (${students.count { it.workStatus == WorkStatus.HOLD }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == "CANCELLED",
                        onClick = { filter = "CANCELLED" },
                        label = { Text("Cancelled (${students.count { it.workStatus == WorkStatus.CANCELLED }})") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.School,
                    title = if (students.isEmpty()) "No Training Students Enrolled" else "No Matching Students",
                    description = "Enroll Beauty, Makeup, Hair, Skin, Nail, or Mehndi training students with Extra Course Fees, Status, and WhatsApp fee reminders.",
                    actionLabel = "+ Enroll Student",
                    onAction = {
                        editingStudent = null
                        showDialog = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { student ->
                val isExcluded = student.workStatus != WorkStatus.CONFIRMED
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
                        .testTag("student_card_${student.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.studentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WorkStatusBadge(
                                        status = student.workStatus,
                                        onChangeStatus = { onUpdateStatus(student.id, it) }
                                    )
                                    WorkTypeChip(label = student.courseType)
                                    if (student.workStatus == WorkStatus.CONFIRMED) {
                                        StatusPill(
                                            text = if (student.balanceDue > 0) "Fee Due" else "Paid",
                                            isPositive = student.balanceDue <= 0,
                                            isWarning = student.balanceDue > 0
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = student.course,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${student.phone} • Enrolled ${Formatters.formatDisplayDate(student.enrollmentDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { editingStudent = student; showDialog = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit student", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteCandidate = student },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete student", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (student.extraAmount > 0.0 || student.extraItemsSummary.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            ExtraItemsSummaryBanner(
                                extraAmount = student.extraAmount,
                                extraSummary = student.extraItemsSummary,
                                label = "Extra Course Fee"
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        FinancialTripletRow(
                            leftLabel = if (student.extraAmount > 0.0) "Total (+Extra)" else "Total Fee",
                            leftValue = student.grandTotal,
                            midLabel = "Paid",
                            midValue = student.paidAmount,
                            rightLabel = "Balance",
                            rightValue = student.balanceDue
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { extraFeeTarget = student },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("student_add_extra_${student.id}")
                            ) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+ Extra Fee", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { paymentTarget = student },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pay Fee", maxLines = 1)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        WhatsAppActionButton(
                            label = "WhatsApp Fee Reminder",
                            onClick = {
                                if (business != null) {
                                    WhatsAppHelper.sendParlourStudentReminder(context, business, student)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "student_whatsapp_${student.id}"
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showDialog) {
        StudentFormDialog(
            existing = editingStudent,
            onDismiss = { showDialog = false },
            onSave = { name, phone, courseType, course, date, totalFee, extraAmt, extraSum, paid, status ->
                onSaveStudent(
                    editingStudent?.id, name, phone, courseType, course, date,
                    totalFee, extraAmt, extraSum, paid, status
                ) {
                    showDialog = false
                }
            }
        )
    }

    extraFeeTarget?.let { s ->
        AddExtraChargeDialog(
            title = "+ Add Extra Course Fee (${s.studentName})",
            itemLabel = "Extra Kit / Module / Certificate *",
            placeholder = "e.g. Makeup Practice Kit, Exam Fee, Extra Module",
            onDismiss = { extraFeeTarget = null },
            onConfirm = { itemTitle, amt ->
                onAddExtraCourseFee(s, itemTitle, amt) { extraFeeTarget = null }
            }
        )
    }

    paymentTarget?.let { s ->
        QuickReceivePaymentDialog(
            title = "Fee Payment from ${s.studentName}",
            subtitle = "${s.courseType}: ${s.course} • Balance Due: ${Formatters.formatInr(s.balanceDue)}",
            defaultAmount = s.balanceDue,
            onDismiss = { paymentTarget = null },
            onConfirm = { amt, mode, date, notes ->
                onQuickAddPayment(
                    PaymentDirection.INCOMING,
                    PaymentPartyType.STUDENT,
                    s.id,
                    s.studentName,
                    s.course,
                    date,
                    amt,
                    mode,
                    notes
                ) { paymentTarget = null }
            }
        )
    }

    deleteCandidate?.let { s ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Clean Delete Student?") },
            text = { Text("Permanently remove ${s.studentName} (${s.course}) and all linked fee payment records from the database?") },
            confirmButton = {
                Button(
                    onClick = { onDeleteStudent(s.id); deleteCandidate = null },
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
private fun StudentFormDialog(
    existing: ParlourStudent?,
    onDismiss: () -> Unit,
    onSave: (
        name: String, phone: String, courseType: String, course: String,
        date: String, totalFee: Double, extraAmt: Double, extraSum: String, paid: Double, status: WorkStatus
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.studentName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var courseType by remember { mutableStateOf(existing?.courseType?.ifBlank { "Beauty Training Course" } ?: "Beauty Training Course") }
    var course by remember { mutableStateOf(existing?.course ?: "") }
    var date by remember { mutableStateOf(existing?.enrollmentDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()) }
    var totalStr by remember { mutableStateOf(if (existing != null && existing.totalFee > 0) existing.totalFee.toLong().toString() else "") }
    var extraStr by remember { mutableStateOf(if (existing != null && existing.extraAmount > 0) existing.extraAmount.toLong().toString() else "") }
    var extraSummary by remember { mutableStateOf(existing?.extraItemsSummary ?: "") }
    var paidStr by remember { mutableStateOf(if (existing != null && existing.paidAmount > 0) existing.paidAmount.toLong().toString() else "") }
    var status by remember { mutableStateOf(existing?.workStatus ?: WorkStatus.CONFIRMED) }
    var error by remember { mutableStateOf<String?>(null) }

    val baseVal = totalStr.toDoubleOrNull() ?: 0.0
    val extraVal = extraStr.toDoubleOrNull() ?: 0.0
    val paidVal = paidStr.toDoubleOrNull() ?: 0.0
    val grandTotal = baseVal + extraVal
    val bal = (grandTotal - paidVal).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Enroll Training Student" else "Edit Student") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Student Name *") },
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
                    label = "Course Category *",
                    value = courseType,
                    presets = DomainPresets.PARLOUR_COURSE_TYPES,
                    onValueChange = { courseType = it }
                )
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it; error = null },
                    label = { Text("Course Batch / Details (e.g. 3-Month Bridal Batch) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Enrollment Date",
                    isoDate = date,
                    onDateSelected = { date = it }
                )
                WorkStatusSelectorRow(selected = status, onSelected = { status = it })
                CurrencyInputField(label = "Base Course Fee (₹) *", value = totalStr, onValueChange = { totalStr = it })
                CurrencyInputField(label = "Extra Course Fee / Kit (₹)", value = extraStr, onValueChange = { extraStr = it })
                if (extraVal > 0.0 || extraSummary.isNotBlank()) {
                    OutlinedTextField(
                        value = extraSummary,
                        onValueChange = { extraSummary = it },
                        label = { Text("Extra Fee Items Summary") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                CurrencyInputField(label = "Paid Fee (₹)", value = paidStr, onValueChange = { paidStr = it })
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (bal > 0) PendingAmber.copy(alpha = 0.12f) else IncomeGreen.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Grand Total Fee:", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatInr(grandTotal), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Balance Fee Due:", style = MaterialTheme.typography.labelMedium)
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
                    name.trim().isEmpty() -> error = "Enter student name."
                    phone.length < 7 -> error = "Enter valid phone number."
                    course.trim().isEmpty() -> error = "Enter course details."
                    else -> onSave(
                        name.trim(), phone.trim(),
                        courseType.trim().ifBlank { "Beauty Training Course" },
                        course.trim(), date, baseVal, extraVal, extraSummary.trim(), paidVal, status
                    )
                }
            }) { Text(if (existing == null) "Enroll Student" else "Update Student") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
