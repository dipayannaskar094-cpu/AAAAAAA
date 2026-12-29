package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminConfig
import com.example.data.BillingCycle
import com.example.data.PaymentRecord
import com.example.data.RentObligation
import com.example.data.RentStatus
import com.example.data.Room
import com.example.data.RoomOccupancyStatus
import com.example.data.Tenant
import com.example.data.TenantStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingView
import com.example.ui.components.StatusBadge
import com.example.ui.theme.RamBhavanTheme
import com.example.util.ContactIntents
import com.example.util.Formatters

@Composable
fun TenantsScreen(
    tenantsState: UiState<List<Tenant>>,
    roomsState: UiState<List<Room>>,
    obligationsState: UiState<List<RentObligation>>,
    paymentsState: UiState<List<PaymentRecord>>,
    preselectedRoomForAdd: Room?,
    triggerAddDialog: Boolean,
    onConsumeAddTrigger: () -> Unit,
    onAddTenant: (String, String, String, String, Room, Double, Double, String, Long, BillingCycle, String?, (Boolean) -> Unit) -> Unit,
    onUpdateTenant: (Tenant, String, String, String, String, Double, Double, String, Long, BillingCycle, String?, (Boolean) -> Unit) -> Unit,
    onArchiveTenant: (Tenant, String, (Boolean) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ACTIVE") }
    var showForm by remember { mutableStateOf(false) }
    var editingTenant by remember { mutableStateOf<Tenant?>(null) }
    var viewingTenant by remember { mutableStateOf<Tenant?>(null) }
    var archivingTenant by remember { mutableStateOf<Tenant?>(null) }

    if (triggerAddDialog && !showForm) {
        editingTenant = null
        showForm = true
        onConsumeAddTrigger()
    }

    val rooms = (roomsState as? UiState.Success)?.data ?: emptyList()
    val vacantRooms = rooms.filter { it.statusEnum == RoomOccupancyStatus.VACANT && it.currentTenantId.isNullOrBlank() }
    val obligations = (obligationsState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val today = Formatters.todayIso()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTenant = null
                    showForm = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_tenant_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Tenant")
            }
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, phone, or room…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ACTIVE" to "Active", "OVERDUE" to "Overdue", "ARCHIVED" to "Archived", "ALL" to "All")
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) },
                        )
                    }
            }

            when (tenantsState) {
                is UiState.Loading -> LoadingView("Loading tenants…")
                is UiState.Error -> EmptyStateCard(Icons.Filled.ErrorOutline, "Error loading tenants", tenantsState.message)
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = tenantsState.data.filter { t ->
                        val matchesQuery = q.isEmpty() ||
                            t.fullName.lowercase().contains(q) ||
                            t.phoneNumber.lowercase().contains(q) ||
                            t.roomNumber.lowercase().contains(q)
                        val tenantOverdue = obligations.any {
                            it.tenantId == t.id &&
                                Formatters.effectiveStatus(it.amountDue, it.amountPaid, it.dueDate, today) == RentStatus.OVERDUE
                        }
                        val matchesFilter = when (filterMode) {
                            "ACTIVE" -> t.statusEnum == TenantStatus.ACTIVE
                            "ARCHIVED" -> t.statusEnum == TenantStatus.ARCHIVED
                            "OVERDUE" -> tenantOverdue
                            else -> true
                        }
                        matchesQuery && matchesFilter
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Groups,
                            title = "No tenants match",
                            description = "Add a tenant and assign them to a vacant room using +.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { tenant ->
                                val tenantObs = obligations.filter { it.tenantId == tenant.id }
                                val dueObs = tenantObs.filter { it.remainingAmount > 0.01 }
                                val dueTotal = dueObs.sumOf { it.remainingAmount }
                                val hasOverdue = dueObs.any {
                                    Formatters.effectiveStatus(it.amountDue, it.amountPaid, it.dueDate, today) == RentStatus.OVERDUE
                                }
                                TenantCard(
                                    tenant = tenant,
                                    outstandingTotal = dueTotal,
                                    hasOverdue = hasOverdue,
                                    onClick = { viewingTenant = tenant },
                                    onCall = { ContactIntents.dialTenant(context, tenant.phoneNumber) },
                                    onWhatsApp = {
                                        val msg = Formatters.buildRentReminderMessage(tenant.fullName, dueObs)
                                        ContactIntents.sendWhatsAppReminder(context, tenant.phoneNumber, msg)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        TenantFormDialog(
            tenant = editingTenant,
            vacantRooms = vacantRooms,
            preselectedRoom = preselectedRoomForAdd,
            onDismiss = { showForm = false },
            onAdd = { name, phone, idType, aadhaar, room, rent, deposit, moveIn, dueDay, cycle, notes ->
                onAddTenant(name, phone, idType, aadhaar, room, rent, deposit, moveIn, dueDay, cycle, notes) { ok ->
                    if (ok) showForm = false
                }
            },
            onUpdate = { tenant, name, phone, idType, aadhaar, rent, deposit, moveIn, dueDay, cycle, notes ->
                onUpdateTenant(tenant, name, phone, idType, aadhaar, rent, deposit, moveIn, dueDay, cycle, notes) { ok ->
                    if (ok) showForm = false
                }
            },
        )
    }

    viewingTenant?.let { tenant ->
        val tenantObs = obligations.filter { it.tenantId == tenant.id && it.remainingAmount > 0.01 }
        val tenantPayments = payments.filter { it.tenantId == tenant.id }
        TenantProfileDialog(
            tenant = tenant,
            dueObligations = tenantObs,
            payments = tenantPayments,
            onDismiss = { viewingTenant = null },
            onEdit = {
                viewingTenant = null
                editingTenant = tenant
                showForm = true
            },
            onArchive = {
                viewingTenant = null
                archivingTenant = tenant
            },
            onCall = { ContactIntents.dialTenant(context, tenant.phoneNumber) },
            onWhatsApp = {
                val msg = Formatters.buildRentReminderMessage(tenant.fullName, tenantObs)
                ContactIntents.sendWhatsAppReminder(context, tenant.phoneNumber, msg)
            },
            onSms = {
                val msg = Formatters.buildRentReminderMessage(tenant.fullName, tenantObs)
                ContactIntents.sendSmsReminder(context, tenant.phoneNumber, msg)
            },
        )
    }

    archivingTenant?.let { tenant ->
        var moveOutDate by remember { mutableStateOf(Formatters.todayIso()) }
        AlertDialog(
            onDismissRequest = { archivingTenant = null },
            title = { Text("Archive ${tenant.fullName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Room ${tenant.roomNumber} will be marked VACANT. All historical payment records remain safely preserved.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = moveOutDate,
                        onValueChange = { moveOutDate = it },
                        label = { Text("Move-out Date (YYYY-MM-DD)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onArchiveTenant(tenant, moveOutDate) { archivingTenant = null } },
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                ) { Text("Archive Tenant") }
            },
            dismissButton = {
                TextButton(onClick = { archivingTenant = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun TenantCard(
    tenant: Tenant,
    outstandingTotal: Double,
    hasOverdue: Boolean,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
) {
    val s = RamBhavanTheme.status
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (hasOverdue) s.overdue.copy(alpha = 0.45f) else s.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tenant.fullName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tenant.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Room ${tenant.roomNumber} • ${Formatters.formatInr(tenant.monthlyRent)}/mo • ${tenant.billingCycleEnum.shortLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (outstandingTotal > 0.01) {
                    Text(
                        "Due: ${Formatters.formatInr(outstandingTotal)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasOverdue) s.overdue else s.pending,
                    )
                }
            }
            StatusBadge(
                label = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> "ARCHIVED"
                    hasOverdue -> "OVERDUE"
                    outstandingTotal > 0.01 -> "PENDING"
                    else -> "PAID"
                },
                containerColor = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant
                    hasOverdue -> s.overdueContainer
                    outstandingTotal > 0.01 -> s.pendingContainer
                    else -> s.paidContainer
                },
                contentColor = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
                    hasOverdue -> s.onOverdueContainer
                    outstandingTotal > 0.01 -> s.onPendingContainer
                    else -> s.onPaidContainer
                },
            )
        }
        if (tenant.statusEnum == TenantStatus.ACTIVE) {
            HorizontalDivider(color = s.borderSubtle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onCall) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                TextButton(onClick = onWhatsApp) {
                    Icon(Icons.Filled.Chat, contentDescription = null, tint = s.paid, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp", color = s.paid)
                }
            }
        }
    }
}

@Composable
private fun TenantProfileDialog(
    tenant: Tenant,
    dueObligations: List<RentObligation>,
    payments: List<PaymentRecord>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
) {
    val s = RamBhavanTheme.status
    val totalDue = dueObligations.sumOf { it.remainingAmount }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(tenant.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Room ${tenant.roomNumber} • ${tenant.statusEnum.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProfileRow("Phone", tenant.phoneNumber)
                ProfileRow("ID Type", tenant.idType)
                if (!tenant.maskedAadhaar.isNullOrBlank()) {
                    ProfileRow("Masked Aadhaar", "XXXX-XXXX-${tenant.maskedAadhaar}")
                }
                ProfileRow("Monthly Rent", Formatters.formatInr(tenant.monthlyRent))
                ProfileRow("Security Deposit", Formatters.formatInr(tenant.securityDeposit))
                ProfileRow("Move-in Date", Formatters.displayDate(tenant.moveInDate))
                ProfileRow("Billing Cycle", "${tenant.billingCycleEnum.shortLabel} (Day ${tenant.dueDay})")
                ProfileRow("Outstanding Balance", Formatters.formatInr(totalDue))
                if (!tenant.moveOutDate.isNullOrBlank()) {
                    ProfileRow("Move-out Date", Formatters.displayDate(tenant.moveOutDate))
                }
                if (!tenant.notes.isNullOrBlank()) {
                    ProfileRow("Notes", tenant.notes)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Contact & Reminders", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Opens your phone's dialer, WhatsApp, or SMS app with a pre-filled reminder. Reminders are never marked sent automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onCall, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onWhatsApp, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                        Icon(Icons.Filled.Chat, contentDescription = null, tint = s.paid, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WA", color = s.paid, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onSms, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SMS", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Payment History (${payments.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (payments.isEmpty()) {
                    Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    payments.take(6).forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${Formatters.monthLabel(p.billingMonth)} • ${p.methodEnum.label}", style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatInr(p.amountPaid), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = s.paid)
                        }
                    }
                }

                if (tenant.statusEnum == TenantStatus.ACTIVE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                        OutlinedButton(
                            onClick = onArchive,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = s.overdue),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TenantFormDialog(
    tenant: Tenant?,
    vacantRooms: List<Room>,
    preselectedRoom: Room?,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Room, Double, Double, String, Long, BillingCycle, String?) -> Unit,
    onUpdate: (Tenant, String, String, String, String, Double, Double, String, Long, BillingCycle, String?) -> Unit,
) {
    var fullName by remember { mutableStateOf(tenant?.fullName ?: "") }
    var phone by remember { mutableStateOf(tenant?.phoneNumber ?: "") }
    var idType by remember { mutableStateOf(tenant?.idType ?: "Aadhaar") }
    var maskedAadhaar by remember { mutableStateOf(tenant?.maskedAadhaar ?: "") }
    var selectedRoom by remember { mutableStateOf(preselectedRoom ?: vacantRooms.firstOrNull()) }
    var monthlyRent by remember {
        mutableStateOf(
            when {
                tenant != null -> tenant.monthlyRent.toLong().toString()
                selectedRoom != null && selectedRoom!!.monthlyRent > 0 -> selectedRoom!!.monthlyRent.toLong().toString()
                else -> ""
            }
        )
    }
    var securityDeposit by remember { mutableStateOf(if (tenant != null) tenant.securityDeposit.toLong().toString() else "0") }
    var moveInDate by remember { mutableStateOf(tenant?.moveInDate ?: Formatters.todayIso()) }
    var billingCycle by remember { mutableStateOf(tenant?.billingCycleEnum ?: BillingCycle.FIXED_DATE) }
    var dueDay by remember { mutableStateOf((tenant?.dueDay ?: 5L).toString()) }
    var notes by remember { mutableStateOf(tenant?.notes ?: "") }
    var roomMenuExpanded by remember { mutableStateOf(false) }
    var idMenuExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (tenant == null) "Add Tenant" else "Edit Tenant") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tenant_name_input"))
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())

                ExposedDropdownMenuBox(expanded = idMenuExpanded, onExpandedChange = { idMenuExpanded = it }) {
                    OutlinedTextField(
                        value = idType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ID Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(idMenuExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = idMenuExpanded, onDismissRequest = { idMenuExpanded = false }) {
                        AdminConfig.ID_TYPES.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { idType = t; idMenuExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = maskedAadhaar,
                    onValueChange = { maskedAadhaar = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Masked Aadhaar (last 4 digits only)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (tenant == null) {
                    if (vacantRooms.isEmpty()) {
                        Text(
                            "No vacant rooms available. Add a room in Rooms tab first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RamBhavanTheme.status.overdue,
                        )
                    } else {
                        ExposedDropdownMenuBox(expanded = roomMenuExpanded, onExpandedChange = { roomMenuExpanded = it }) {
                            OutlinedTextField(
                                value = selectedRoom?.let { "Room ${it.roomNumber} (Floor ${it.floor})" } ?: "Select Room",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Assign Vacant Room *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roomMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                            )
                            ExposedDropdownMenu(expanded = roomMenuExpanded, onDismissRequest = { roomMenuExpanded = false }) {
                                vacantRooms.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text("Room ${r.roomNumber} • ${Formatters.formatInr(r.monthlyRent)}") },
                                        onClick = {
                                            selectedRoom = r
                                            if (monthlyRent.isBlank()) monthlyRent = r.monthlyRent.toLong().toString()
                                            roomMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(monthlyRent, { monthlyRent = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly Rent (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(securityDeposit, { securityDeposit = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Security Deposit (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(moveInDate, { moveInDate = it }, label = { Text("Move-in Date (YYYY-MM-DD) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("Rent Billing Cycle", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillingCycle.entries.forEach { bc ->
                        FilterChip(
                            selected = billingCycle == bc,
                            onClick = { billingCycle = bc },
                            label = { Text(bc.shortLabel) },
                        )
                    }
                }

                if (billingCycle == BillingCycle.FIXED_DATE) {
                    OutlinedTextField(dueDay, { dueDay = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Fixed Due Day (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                OutlinedTextField(notes, { notes = it }, label = { Text("Additional Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.overdue) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rent = monthlyRent.toDoubleOrNull()
                    val deposit = securityDeposit.toDoubleOrNull() ?: 0.0
                    val dayVal = (dueDay.toLongOrNull() ?: 5L).coerceIn(1L, 31L)
                    when {
                        fullName.trim().isEmpty() -> error = "Full name is required."
                        phone.trim().length < 6 -> error = "Enter a valid phone number."
                        maskedAadhaar.isNotEmpty() && maskedAadhaar.length != 4 -> error = "Enter exactly 4 digits or leave Aadhaar blank."
                        tenant == null && selectedRoom == null -> error = "Please select a vacant room."
                        rent == null || rent <= 0 -> error = "Enter a valid monthly rent."
                        !Formatters.isValidIsoDate(moveInDate) -> error = "Use YYYY-MM-DD format for move-in date."
                        else -> {
                            val effectiveDueDay = if (billingCycle == BillingCycle.ANNIVERSARY) {
                                moveInDate.split("-").getOrNull(2)?.toLongOrNull() ?: dayVal
                            } else dayVal
                            if (tenant == null) {
                                onAdd(fullName, phone, idType, maskedAadhaar, selectedRoom!!, rent, deposit, moveInDate, effectiveDueDay, billingCycle, notes.ifBlank { null })
                            } else {
                                onUpdate(tenant, fullName, phone, idType, maskedAadhaar, rent, deposit, moveInDate, effectiveDueDay, billingCycle, notes.ifBlank { null })
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("save_tenant_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
