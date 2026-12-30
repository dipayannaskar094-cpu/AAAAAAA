package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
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
import com.example.util.PdfAndCsvExporter

@Composable
fun TenantsScreen(
    tenantsState: UiState<List<Tenant>>,
    roomsState: UiState<List<Room>>,
    obligationsState: UiState<List<RentObligation>>,
    paymentsState: UiState<List<PaymentRecord>>,
    preselectedRoomForAdd: Room?,
    triggerAddDialog: Boolean,
    onConsumeAddTrigger: () -> Unit,
    onAddTenant: (
        String, String, String, String, Room, Double, Double, String, Long, BillingCycle, String?, Int, Double?, (Boolean) -> Unit
    ) -> Unit,
    onUpdateTenant: (Tenant, String, String, String, String, Double, Double, String, Long, BillingCycle, String?, (Boolean) -> Unit) -> Unit,
    onArchiveTenant: (Tenant, String, (Boolean) -> Unit) -> Unit,
    onDeleteTenant: (Tenant, List<String>, (Boolean) -> Unit) -> Unit,
    isPrimaryOwner: Boolean = false,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ACTIVE") }
    var showForm by remember { mutableStateOf(false) }
    var editingTenant by remember { mutableStateOf<Tenant?>(null) }
    var viewingTenant by remember { mutableStateOf<Tenant?>(null) }
    var archivingTenant by remember { mutableStateOf<Tenant?>(null) }
    var deletingTenant by remember { mutableStateOf<Tenant?>(null) }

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

    fun exportTenantPdf(tenant: Tenant) {
        try {
            val tenantObs = obligations.filter { it.tenantId == tenant.id }
            val tenantPayments = payments.filter { it.tenantId == tenant.id }
            val file = PdfAndCsvExporter.generateTenantFullReportPdf(context, tenant, tenantObs, tenantPayments)
            val kb = (file.length() / 1024L).coerceAtLeast(1L)
            Toast.makeText(context, "Lightweight PDF ready (${kb} KB)", Toast.LENGTH_SHORT).show()
            PdfAndCsvExporter.shareFile(context, file, "application/pdf", "Save or Share ${tenant.fullName} PDF")
        } catch (e: Exception) {
            Toast.makeText(context, "Could not create PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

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
                                it.remainingAmount > 0.01 &&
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
                                val overdueObs = dueObs.filter {
                                    Formatters.effectiveStatus(it.amountDue, it.amountPaid, it.dueDate, today) == RentStatus.OVERDUE
                                }
                                val overdueTotal = overdueObs.sumOf { it.remainingAmount }
                                val nextUpcomingDueDate = dueObs
                                    .filter { it !in overdueObs }
                                    .minByOrNull { it.dueDate }
                                    ?.dueDate
                                TenantCard(
                                    tenant = tenant,
                                    overdueTotal = overdueTotal,
                                    overdueMonthCount = overdueObs.size,
                                    nextUpcomingDueDate = nextUpcomingDueDate,
                                    onClick = { viewingTenant = tenant },
                                    onCall = { ContactIntents.dialTenant(context, tenant.phoneNumber) },
                                    onWhatsApp = {
                                        val reminderList = if (overdueObs.isNotEmpty()) overdueObs else dueObs
                                        val msg = Formatters.buildRentReminderMessage(tenant.fullName, reminderList)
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
            onAdd = { name, phone, idType, aadhaar, room, rent, deposit, moveIn, dueDay, cycle, notes, arrearsMonths, arrearsPerMonth ->
                onAddTenant(
                    name, phone, idType, aadhaar, room, rent, deposit, moveIn, dueDay, cycle, notes,
                    arrearsMonths, arrearsPerMonth,
                ) { ok ->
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
        val tenantAllObs = obligations.filter { it.tenantId == tenant.id }
        val tenantDueObs = tenantAllObs.filter { it.remainingAmount > 0.01 }
        val tenantPayments = payments.filter { it.tenantId == tenant.id }
        TenantProfileDialog(
            tenant = tenant,
            allObligations = tenantAllObs,
            payments = tenantPayments,
            onDismiss = { viewingTenant = null },
            onDownloadPdf = { exportTenantPdf(tenant) },
            onEdit = {
                viewingTenant = null
                editingTenant = tenant
                showForm = true
            },
            onArchive = {
                viewingTenant = null
                archivingTenant = tenant
            },
            onDelete = {
                viewingTenant = null
                deletingTenant = tenant
            },
            onCall = { ContactIntents.dialTenant(context, tenant.phoneNumber) },
            onWhatsApp = {
                val msg = Formatters.buildRentReminderMessage(tenant.fullName, tenantDueObs)
                ContactIntents.sendWhatsAppReminder(context, tenant.phoneNumber, msg)
            },
            onSms = {
                val msg = Formatters.buildRentReminderMessage(tenant.fullName, tenantDueObs)
                ContactIntents.sendSmsReminder(context, tenant.phoneNumber, msg)
            },
            canDelete = isPrimaryOwner,
        )
    }

    archivingTenant?.let { tenant ->
        ArchiveTenantDialog(
            tenant = tenant,
            onConfirm = { moveOutDate ->
                onArchiveTenant(tenant, moveOutDate) { archivingTenant = null }
            },
            onDismiss = { archivingTenant = null },
        )
    }

    deletingTenant?.let { tenant ->
        val tenantObs = obligations.filter { it.tenantId == tenant.id }
        val tenantPayments = payments.filter { it.tenantId == tenant.id }
        DeleteTenantDialog(
            tenant = tenant,
            obligationCount = tenantObs.size,
            paymentCount = tenantPayments.size,
            onDownloadPdf = { exportTenantPdf(tenant) },
            onArchiveInstead = if (tenant.statusEnum == TenantStatus.ACTIVE) {
                {
                    deletingTenant = null
                    archivingTenant = tenant
                }
            } else null,
            onConfirmDelete = {
                onDeleteTenant(tenant, tenantObs.map { it.id }) { ok ->
                    if (ok) deletingTenant = null
                }
            },
            onDismiss = { deletingTenant = null },
        )
    }
}

@Composable
private fun TenantCard(
    tenant: Tenant,
    overdueTotal: Double,
    overdueMonthCount: Int,
    nextUpcomingDueDate: String?,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
) {
    val s = RamBhavanTheme.status
    val hasOverdue = overdueTotal > 0.01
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
                when {
                    hasOverdue -> {
                        val monthNote = if (overdueMonthCount > 1) " ($overdueMonthCount mo)" else ""
                        Text(
                            "Overdue: ${Formatters.formatInr(overdueTotal)}$monthNote",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = s.overdue,
                        )
                    }
                    tenant.statusEnum == TenantStatus.ACTIVE && nextUpcomingDueDate != null -> {
                        Text(
                            "Next due: ${Formatters.displayDate(nextUpcomingDueDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = s.pending,
                        )
                    }
                }
            }
            StatusBadge(
                label = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> "ARCHIVED"
                    hasOverdue -> "OVERDUE"
                    nextUpcomingDueDate != null -> "UPCOMING"
                    else -> "PAID"
                },
                containerColor = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant
                    hasOverdue -> s.overdueContainer
                    nextUpcomingDueDate != null -> s.pendingContainer
                    else -> s.paidContainer
                },
                contentColor = when {
                    tenant.statusEnum == TenantStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
                    hasOverdue -> s.onOverdueContainer
                    nextUpcomingDueDate != null -> s.onPendingContainer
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
