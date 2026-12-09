package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.ClientRecord
import com.example.data.model.DomainPresets
import com.example.data.model.PaymentDirection
import com.example.data.model.PaymentMode
import com.example.data.model.PaymentPartyType
import com.example.data.model.VendorProject
import com.example.data.model.VendorRecord
import com.example.data.model.WorkStatus
import com.example.data.util.Formatters
import com.example.data.util.WhatsAppHelper
import com.example.ui.components.CurrencyInputField
import com.example.ui.components.EmptyStateCard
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
fun VendorsScreen(
    business: Business?,
    vendors: List<VendorRecord>,
    vendorProjects: List<VendorProject>,
    clients: List<ClientRecord>,
    selectedVendorId: String?,
    onSelectVendor: (String?) -> Unit,
    onSaveVendor: (existingId: String?, name: String, phone: String, specialty: String, onDone: () -> Unit) -> Unit,
    onDeleteVendor: (vendorId: String) -> Unit,
    onSaveVendorProject: (
        existingId: String?,
        vendor: VendorRecord,
        clientId: String,
        clientName: String,
        workType: String,
        workNote: String,
        assignedDate: String,
        assignedValue: Double,
        paidAmount: Double,
        status: WorkStatus,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateProjectStatus: (projectId: String, status: WorkStatus) -> Unit,
    onDeleteVendorProject: (String) -> Unit,
    onQuickPayVendor: (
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
    val activeVendor = remember(vendors, selectedVendorId) {
        vendors.firstOrNull { it.id == selectedVendorId }
    }

    if (activeVendor != null) {
        VendorDetailScreen(
            business = business,
            vendor = activeVendor,
            projects = vendorProjects.filter { it.vendorId == activeVendor.id },
            clients = clients,
            onBack = { onSelectVendor(null) },
            onEditVendor = onSaveVendor,
            onSaveProject = onSaveVendorProject,
            onUpdateProjectStatus = onUpdateProjectStatus,
            onDeleteProject = onDeleteVendorProject,
            onQuickPayVendor = onQuickPayVendor,
            showAddProjectTrigger = showAddDialogTrigger,
            onConsumeAddProjectTrigger = onConsumeAddDialogTrigger,
            modifier = modifier
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var editingVendor by remember { mutableStateOf<VendorRecord?>(null) }
    var showVendorDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<VendorRecord?>(null) }

    if (showAddDialogTrigger) {
        editingVendor = null
        showVendorDialog = true
        onConsumeAddDialogTrigger()
    }

    val filteredVendors = remember(vendors, searchQuery) {
        val q = searchQuery.trim().lowercase()
        vendors.filter {
            q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.phone.contains(q) ||
                it.specialty.lowercase().contains(q) ||
                Formatters.shortDisplayId("VND", it.id).lowercase().contains(q)
        }
    }

    val confirmedProjects = remember(vendorProjects) { vendorProjects.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val overallAssigned = remember(confirmedProjects) { confirmedProjects.sumOf { it.assignedValue } }
    val overallPaid = remember(confirmedProjects) { confirmedProjects.sumOf { it.paidAmount } }
    val overallRemaining = remember(confirmedProjects) { confirmedProjects.sumOf { it.balanceRemaining } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinancialTripletRow(
                leftLabel = "Confirmed Work",
                leftValue = overallAssigned,
                midLabel = "Total Paid",
                midValue = overallPaid,
                rightLabel = "Vendor Due",
                rightValue = overallRemaining
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search vendor name, ID, phone or work type...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vendors_search_input")
            )
        }

        if (filteredVendors.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Handyman,
                    title = if (vendors.isEmpty()) "No Vendors Added Yet" else "No Matching Vendors",
                    description = "Add False Ceiling, PVC, Electrical, Carpentry, or Painting vendors and track client-wise allocations with Vendor IDs.",
                    actionLabel = "+ Add Vendor",
                    onAction = {
                        editingVendor = null
                        showVendorDialog = true
                    }
                )
            }
        } else {
            items(filteredVendors, key = { it.id }) { vendor ->
                val vProjects = vendorProjects.filter { it.vendorId == vendor.id }
                val vConfirmed = vProjects.filter { it.workStatus == WorkStatus.CONFIRMED }
                val assigned = vConfirmed.sumOf { it.assignedValue }
                val paid = vConfirmed.sumOf { it.paidAmount }
                val due = vConfirmed.sumOf { it.balanceRemaining }
                val vendorCode = Formatters.shortDisplayId("VND", vendor.id)

                Card(
                    onClick = { onSelectVendor(vendor.id) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vendor_card_${vendor.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Handyman,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vendor.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "ID: $vendorCode",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (vendor.specialty.isNotBlank()) {
                                        WorkTypeChip(label = vendor.specialty)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = vendor.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { editingVendor = vendor; showVendorDialog = true }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit vendor", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleteCandidate = vendor }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete vendor", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        FinancialTripletRow(
                            leftLabel = "Work (${vConfirmed.size}/${vProjects.size})",
                            leftValue = assigned,
                            midLabel = "Paid",
                            midValue = paid,
                            rightLabel = "Balance",
                            rightValue = due
                        )

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "View Client Projects & Receipts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open vendor details",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showVendorDialog) {
        VendorFormDialog(
            existing = editingVendor,
            onDismiss = { showVendorDialog = false },
            onSave = { name, phone, specialty ->
                onSaveVendor(editingVendor?.id, name, phone, specialty) {
                    showVendorDialog = false
                }
            }
        )
    }

    deleteCandidate?.let { target ->
        val linkedCount = vendorProjects.count { it.vendorId == target.id }
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Clean Delete Vendor?") },
            text = {
                Text(
                    "Permanently delete ${target.name} (${Formatters.shortDisplayId("VND", target.id)}), their $linkedCount client work allocation(s), and all linked vendor payout entries from the database?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVendor(target.id)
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
private fun VendorDetailScreen(
    business: Business?,
    vendor: VendorRecord,
    projects: List<VendorProject>,
    clients: List<ClientRecord>,
    onBack: () -> Unit,
    onEditVendor: (existingId: String?, name: String, phone: String, specialty: String, onDone: () -> Unit) -> Unit,
    onSaveProject: (
        existingId: String?,
        vendor: VendorRecord,
        clientId: String,
        clientName: String,
        workType: String,
        workNote: String,
        assignedDate: String,
        assignedValue: Double,
        paidAmount: Double,
        status: WorkStatus,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateProjectStatus: (projectId: String, status: WorkStatus) -> Unit,
    onDeleteProject: (String) -> Unit,
    onQuickPayVendor: (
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
    showAddProjectTrigger: Boolean,
    onConsumeAddProjectTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var editingProject by remember { mutableStateOf<VendorProject?>(null) }
    var showProjectDialog by remember { mutableStateOf(false) }
    var showEditVendorDialog by remember { mutableStateOf(false) }
    var payTargetProject by remember { mutableStateOf<VendorProject?>(null) }
    var deleteProjectCandidate by remember { mutableStateOf<VendorProject?>(null) }

    if (showAddProjectTrigger) {
        editingProject = null
        showProjectDialog = true
        onConsumeAddProjectTrigger()
    }

    val confirmedProjects = remember(projects) { projects.filter { it.workStatus == WorkStatus.CONFIRMED } }
    val totalAssigned = remember(confirmedProjects) { confirmedProjects.sumOf { it.assignedValue } }
    val totalPaid = remember(confirmedProjects) { confirmedProjects.sumOf { it.paidAmount } }
    val totalRemaining = remember(confirmedProjects) { confirmedProjects.sumOf { it.balanceRemaining } }
    val vendorCode = Formatters.shortDisplayId("VND", vendor.id)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("vendor_detail_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to vendors")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = vendor.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append("ID: $vendorCode • ${vendor.phone}")
                            if (vendor.specialty.isNotBlank()) append(" • ${vendor.specialty}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showEditVendorDialog = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit vendor info")
                }
            }
        }

        // Overall Vendor Totals (Confirmed projects)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "OVERALL VENDOR TOTALS (${confirmedProjects.size} CONFIRMED / ${projects.size} TOTAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    FinancialTripletRow(
                        leftLabel = "Total Work",
                        leftValue = totalAssigned,
                        midLabel = "Total Paid",
                        midValue = totalPaid,
                        rightLabel = "Total Due",
                        rightValue = totalRemaining
                    )
                }
            }
        }

        // Prominent "+ Add Another Client Work" button under this vendor
        item {
            Button(
                onClick = {
                    editingProject = null
                    showProjectDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("add_another_client_work_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("+ Add Another Client Work", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (projects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Handyman,
                    title = "No Client Work Assigned Yet",
                    description = "Tap '+ Add Another Client Work' to assign a client site/project under ${vendor.name} and send WhatsApp payment receipts.",
                    actionLabel = "+ Assign Client Work",
                    onAction = {
                        editingProject = null
                        showProjectDialog = true
                    }
                )
            }
        } else {
            items(projects, key = { it.id }) { proj ->
                val isExcluded = proj.workStatus != WorkStatus.CONFIRMED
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
                        .testTag("vendor_project_card_${proj.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Client: ${proj.clientName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WorkStatusBadge(
                                        status = proj.workStatus,
                                        onChangeStatus = { onUpdateProjectStatus(proj.id, it) }
                                    )
                                    WorkTypeChip(label = proj.workType)
                                    if (proj.workStatus == WorkStatus.CONFIRMED) {
                                        StatusPill(
                                            text = if (proj.balanceRemaining > 0) "Due" else "Paid",
                                            isPositive = proj.balanceRemaining <= 0,
                                            isWarning = proj.balanceRemaining > 0
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = Formatters.formatDisplayDate(proj.assignedDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (proj.workNote.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(proj.workNote, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { editingProject = proj; showProjectDialog = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit work", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteProjectCandidate = proj },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete work", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        FinancialTripletRow(
                            leftLabel = "Assigned",
                            leftValue = proj.assignedValue,
                            midLabel = "Paid",
                            midValue = proj.paidAmount,
                            rightLabel = "Remaining",
                            rightValue = proj.balanceRemaining
                        )

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { payTargetProject = proj },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.4f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pay", maxLines = 1)
                            }
                            WhatsAppActionButton(
                                label = "WhatsApp Receipt",
                                onClick = {
                                    if (business != null) {
                                        WhatsAppHelper.sendVendorPaymentReceipt(context, business, proj)
                                    }
                                },
                                modifier = Modifier.weight(0.6f),
                                testTag = "vendor_receipt_whatsapp_${proj.id}"
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showProjectDialog) {
        VendorProjectFormDialog(
            vendor = vendor,
            existing = editingProject,
            clients = clients,
            onDismiss = { showProjectDialog = false },
            onSave = { clientId, clientName, workType, note, date, assigned, paid, status ->
                onSaveProject(
                    editingProject?.id, vendor, clientId, clientName,
                    workType, note, date, assigned, paid, status
                ) {
                    showProjectDialog = false
                }
            }
        )
    }

    if (showEditVendorDialog) {
        VendorFormDialog(
            existing = vendor,
            onDismiss = { showEditVendorDialog = false },
            onSave = { name, phone, specialty ->
                onEditVendor(vendor.id, name, phone, specialty) {
                    showEditVendorDialog = false
                }
            }
        )
    }

    payTargetProject?.let { proj ->
        QuickReceivePaymentDialog(
            title = "Pay ${vendor.name}",
            subtitle = "Client Site: ${proj.clientName} • Remaining: ${Formatters.formatInr(proj.balanceRemaining)}",
            defaultAmount = proj.balanceRemaining,
            onDismiss = { payTargetProject = null },
            onConfirm = { amount, mode, date, notes ->
                onQuickPayVendor(
                    PaymentDirection.OUTGOING,
                    PaymentPartyType.VENDOR,
                    proj.id,
                    vendor.name,
                    proj.clientName,
                    date,
                    amount,
                    mode,
                    notes
                ) {
                    payTargetProject = null
                }
            }
        )
    }

    deleteProjectCandidate?.let { proj ->
        AlertDialog(
            onDismissRequest = { deleteProjectCandidate = null },
            title = { Text("Clean Delete Assigned Work?") },
            text = {
                Text("Permanently remove '${proj.clientName}' allocation and its linked payout entries from ${vendor.name}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(proj.id)
                        deleteProjectCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { deleteProjectCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VendorFormDialog(
    existing: VendorRecord?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, specialty: String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var specialty by remember { mutableStateOf(existing?.specialty?.ifBlank { "False Ceiling" } ?: "False Ceiling") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add New Vendor" else "Edit Vendor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Vendor Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15); error = null },
                    label = { Text("Vendor Phone (WhatsApp) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PresetDropdownField(
                    label = "Vendor Work Type *",
                    value = specialty,
                    presets = DomainPresets.INTERIOR_WORK_TYPES,
                    onValueChange = { specialty = it }
                )
                if (!error.isNullOrBlank()) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().isEmpty() -> error = "Enter vendor name."
                        phone.length < 7 -> error = "Enter a valid vendor phone."
                        else -> onSave(name.trim(), phone.trim(), specialty.trim().ifBlank { "Interior Contracting" })
                    }
                }
            ) { Text(if (existing == null) "Save Vendor" else "Update Vendor") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun VendorProjectFormDialog(
    vendor: VendorRecord,
    existing: VendorProject?,
    clients: List<ClientRecord>,
    onDismiss: () -> Unit,
    onSave: (
        clientId: String,
        clientName: String,
        workType: String,
        workNote: String,
        assignedDate: String,
        assignedValue: Double,
        paidAmount: Double,
        status: WorkStatus
    ) -> Unit
) {
    var selectedClientId by remember { mutableStateOf(existing?.clientId ?: "") }
    var clientName by remember { mutableStateOf(existing?.clientName ?: "") }
    var workType by remember {
        mutableStateOf(
            existing?.workType?.ifBlank { vendor.specialty.ifBlank { "Interior Contracting" } }
                ?: vendor.specialty.ifBlank { "Interior Contracting" }
        )
    }
    var workNote by remember { mutableStateOf(existing?.workNote ?: "") }
    var assignedDate by remember { mutableStateOf(existing?.assignedDate?.ifBlank { Formatters.todayIsoDate() } ?: Formatters.todayIsoDate()) }
    var assignedStr by remember { mutableStateOf(if (existing != null && existing.assignedValue > 0) existing.assignedValue.toLong().toString() else "") }
    var paidStr by remember { mutableStateOf(if (existing != null && existing.paidAmount > 0) existing.paidAmount.toLong().toString() else "") }
    var status by remember { mutableStateOf(existing?.workStatus ?: WorkStatus.CONFIRMED) }
    var clientDropdownExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val assignedVal = assignedStr.toDoubleOrNull() ?: 0.0
    val paidVal = paidStr.toDoubleOrNull() ?: 0.0
    val rem = (assignedVal - paidVal).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Assign Client Work to ${vendor.name}" else "Edit Assigned Work") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (clients.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { clientDropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (selectedClientId.isNotBlank()) "Client: $clientName" else "Pick Existing Client (Optional)",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = clientDropdownExpanded,
                            onDismissRequest = { clientDropdownExpanded = false }
                        ) {
                            clients.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} — ${c.workType}") },
                                    onClick = {
                                        selectedClientId = c.id
                                        clientName = c.name
                                        if (c.workType.isNotBlank()) workType = c.workType
                                        if (workNote.isBlank()) workNote = c.workDescription
                                        clientDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it; error = null },
                    label = { Text("Client / Site Name *") },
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
                    value = workNote,
                    onValueChange = { workNote = it },
                    label = { Text("Work Scope / Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                IsoDatePickerField(
                    label = "Work Assigned Date",
                    isoDate = assignedDate,
                    onDateSelected = { assignedDate = it }
                )
                WorkStatusSelectorRow(
                    selected = status,
                    onSelected = { status = it }
                )
                CurrencyInputField(
                    label = "Assigned Work Value (₹) *",
                    value = assignedStr,
                    onValueChange = { assignedStr = it }
                )
                CurrencyInputField(
                    label = "Paid Amount (₹)",
                    value = paidStr,
                    onValueChange = { paidStr = it }
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (rem > 0) PendingAmber.copy(alpha = 0.12f) else IncomeGreen.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Balance Remaining:", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = Formatters.formatInr(rem),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (rem > 0) PendingAmber else IncomeGreen
                        )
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
                    if (clientName.trim().isEmpty()) {
                        error = "Enter a client name."
                    } else {
                        onSave(
                            selectedClientId, clientName.trim(),
                            workType.trim().ifBlank { "Interior Contracting" },
                            workNote.trim(), assignedDate, assignedVal, paidVal, status
                        )
                    }
                }
            ) { Text(if (existing == null) "Assign Work" else "Update Work") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
