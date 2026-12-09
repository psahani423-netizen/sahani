package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.model.BusinessType
import com.example.data.model.UserProfile
import com.example.data.util.SupabaseSchemaReference
import com.example.ui.theme.IncomeGreen

@Composable
fun WorkspaceSettingsScreen(
    business: Business?,
    profile: UserProfile?,
    googleEmail: String,
    onBack: () -> Unit,
    onUpdateBusiness: (
        businessId: String,
        name: String,
        type: BusinessType,
        address: String,
        phone: String,
        email: String,
        tagline: String,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateSecurity: (phone: String, email: String, newPin: String?, onDone: () -> Unit) -> Unit,
    onOpenWorkspaceSelector: () -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showEditBusinessDialog by remember { mutableStateOf(false) }
    var showEditSecurityDialog by remember { mutableStateOf(false) }
    var showSchemaModal by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Workspace & Cloud Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Active Business Card
        if (business != null) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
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
                            Text("Active Business Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showEditBusinessDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Business")
                            }
                        }
                        Text(business.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(business.businessType.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (business.address.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Address: ${business.address}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (business.phone.isNotBlank()) {
                            Text("Phone: ${business.phone}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (business.email.isNotBlank()) {
                            Text("Email: ${business.email}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onOpenWorkspaceSelector,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open All Workspaces Welcome Screen")
                        }
                    }
                }
            }
        }

        // Cloud Sync & Device Loss Protection
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = IncomeGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Live Cloud Sync & Offline Cache", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Signed in as: ${googleEmail.ifBlank { "Google Account Connected" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "All businesses, clients, vendors, payments, bookings, and students sync automatically to your encrypted cloud database with offline persistence. Reinstalling on a new phone immediately restores 100% of your records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showSchemaModal = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_sql_schema_modal_button")
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SQL Schema & Supabase Export Reference")
                    }
                }
            }
        }

        // PIN & Recovery Settings
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("PIN & Recovery Protection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Registered Mobile: ${profile?.phoneNumber ?: "Not set"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Recovery Email: ${profile?.recoveryEmail ?: "Not set"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditSecurityDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Change PIN / Email")
                        }
                        Button(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock Now")
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out of Cloud Account")
            }
        }

        item { Spacer(Modifier.height(60.dp)) }
    }

    if (showEditBusinessDialog && business != null) {
        AddOrEditBusinessDialog(
            initialBusiness = business,
            onDismiss = { showEditBusinessDialog = false },
            onSave = { name, type, address, phone, email, tagline ->
                onUpdateBusiness(business.id, name, type, address, phone, email, tagline) {
                    showEditBusinessDialog = false
                }
            }
        )
    }

    if (showEditSecurityDialog && profile != null) {
        UpdateSecurityDialog(
            profile = profile,
            onDismiss = { showEditSecurityDialog = false },
            onSave = { phone, email, newPin ->
                onUpdateSecurity(phone, email, newPin) {
                    showEditSecurityDialog = false
                }
            }
        )
    }

    if (showSchemaModal) {
        SqlSchemaReferenceModal(onDismiss = { showSchemaModal = false })
    }
}

@Composable
private fun UpdateSecurityDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (phone: String, email: String, newPin: String?) -> Unit
) {
    var phone by remember { mutableStateOf(profile.phoneNumber) }
    var email by remember { mutableStateOf(profile.recoveryEmail) }
    var newPin by remember { mutableStateOf("") }
    var pinLen by remember { mutableStateOf(profile.pinLength.toInt().let { if (it == 6) 6 else 4 }) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Security & PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() }.take(15) },
                    label = { Text("Registered Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Recovery Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pinLen == 4, onClick = { pinLen = 4; newPin = newPin.take(4) }, label = { Text("4-Digit") })
                    FilterChip(selected = pinLen == 6, onClick = { pinLen = 6 }, label = { Text("6-Digit") })
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(pinLen); error = null },
                    label = { Text("New ${pinLen}-Digit PIN (Leave blank to keep)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    phone.length < 10 -> error = "Enter valid 10-digit mobile number."
                    !email.contains("@") -> error = "Enter valid recovery email."
                    newPin.isNotEmpty() && newPin.length != pinLen -> error = "New PIN must be $pinLen digits."
                    else -> onSave(phone, email, newPin.ifBlank { null })
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SqlSchemaReferenceModal(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var showClientSnippet by remember { mutableStateOf(false) }
    val activeCode = if (showClientSnippet) {
        SupabaseSchemaReference.SUPABASE_CLIENT_SNIPPET
    } else {
        SupabaseSchemaReference.COMPLETE_SQL_SCHEMA
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Database SQL Schema & Export Guide") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This Android app runs on live Firebase Firestore with automatic offline cache out of the box. Below is the complete PostgreSQL/Supabase schema (with indexes & RLS policies) for backup or web migration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showClientSnippet,
                        onClick = { showClientSnippet = false },
                        label = { Text("SQL Schema & RLS") }
                    )
                    FilterChip(
                        selected = showClientSnippet,
                        onClick = { showClientSnippet = true },
                        label = { Text("supabaseClient.js") }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    Text(
                        text = activeCode,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("BizLedger Schema", activeCode))
                    Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy Code")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
