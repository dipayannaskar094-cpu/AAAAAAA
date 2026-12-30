package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.Tenant
import com.example.data.TenantStatus
import com.example.ui.theme.RamBhavanTheme
import com.example.util.Formatters

@Composable
internal fun TenantProfileDialog(
    tenant: Tenant,
    allObligations: List<RentObligation>,
    payments: List<PaymentRecord>,
    onDismiss: () -> Unit,
    onDownloadPdf: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
    canDelete: Boolean = false,
) {
    val s = RamBhavanTheme.status
    val today = Formatters.todayIso()
    val overdueObs = allObligations.filter {
        it.remainingAmount > 0.01 &&
            Formatters.effectiveStatus(it.amountDue, it.amountPaid, it.dueDate, today) == RentStatus.OVERDUE
    }
    val overdueTotal = overdueObs.sumOf { it.remainingAmount }
    val upcomingTotal = allObligations
        .filter { it.remainingAmount > 0.01 && it !in overdueObs }
        .sumOf { it.remainingAmount }
    val formattedId = Formatters.formatIdNumber(tenant.idType, tenant.maskedAadhaar)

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
                if (formattedId.isNotBlank()) {
                    ProfileRow(
                        if (tenant.idType.equals("Aadhaar", ignoreCase = true)) "Aadhaar No." else "ID Number",
                        formattedId,
                    )
                }
                ProfileRow("Monthly Rent", Formatters.formatInr(tenant.monthlyRent))
                ProfileRow("Security Deposit", Formatters.formatInr(tenant.securityDeposit))
                ProfileRow("Move-in Date", Formatters.displayDate(tenant.moveInDate))
                ProfileRow("Billing Cycle", "${tenant.billingCycleEnum.shortLabel} (Day ${tenant.dueDay})")
                ProfileRow(
                    "Overdue Balance",
                    if (overdueObs.isEmpty()) "₹0" else "${Formatters.formatInr(overdueTotal)} (${overdueObs.size} mo)",
                    valueColor = if (overdueTotal > 0.01) s.overdue else s.paid,
                )
                if (upcomingTotal > 0.01) {
                    ProfileRow("Upcoming Cycle", Formatters.formatInr(upcomingTotal), valueColor = s.pending)
                }
                if (!tenant.moveOutDate.isNullOrBlank()) {
                    ProfileRow("Move-out Date", Formatters.displayDate(tenant.moveOutDate))
                }
                if (!tenant.notes.isNullOrBlank()) {
                    ProfileRow("Notes", tenant.notes)
                }

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onDownloadPdf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_tenant_pdf_button"),
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download Full Data (Light PDF)")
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

                Spacer(modifier = Modifier.height(8.dp))
                if (tenant.statusEnum == TenantStatus.ACTIVE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                        OutlinedButton(
                            onClick = onArchive,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = s.pending),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Archive")
                        }
                    }
                }
                if (canDelete) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = s.overdue),
                        border = BorderStroke(1.dp, s.overdue.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_tenant_button"),
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Tenant Permanently")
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
internal fun DeleteTenantDialog(
    tenant: Tenant,
    obligationCount: Int,
    paymentCount: Int,
    onDownloadPdf: () -> Unit,
    onArchiveInstead: (() -> Unit)?,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = RamBhavanTheme.status
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = s.overdue) },
        title = { Text("Delete ${tenant.fullName}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Do you want to download this tenant's full data as a lightweight PDF before deleting?\n" +
                        "(ডিলিট করার আগে এর পুরো ডেটা হালকা PDF-এ ডাউনলোড করতে চান?)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "• Tenant profile & $obligationCount rent ledger record(s) will be removed.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (tenant.statusEnum == TenantStatus.ACTIVE) {
                            Text("• Room ${tenant.roomNumber} will be marked VACANT.", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "• $paymentCount payment receipt(s) stay safely in the audit log.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "• PDF is compact vector text (only a few KB).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onDownloadPdf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_dialog_download_pdf_button"),
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download Full Data PDF First")
                }
                if (onArchiveInstead != null) {
                    TextButton(
                        onClick = onArchiveInstead,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Archive Instead (Keep Record in App)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = s.overdue),
                modifier = Modifier.testTag("confirm_delete_tenant_button"),
            ) {
                Text("Delete Permanently")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
internal fun ArchiveTenantDialog(
    tenant: Tenant,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var moveOutDate by remember { mutableStateOf(Formatters.todayIso()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Archive ${tenant.fullName}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Room ${tenant.roomNumber} will be marked VACANT. All historical payment records remain safely preserved.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                CalendarDateField(
                    label = "Move-out Date",
                    isoDate = moveOutDate,
                    onOpenPicker = { showDatePicker = true },
                    testTag = "move_out_date_picker_button",
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(moveOutDate) },
                colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.pending),
            ) { Text("Archive Tenant") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showDatePicker) {
        IsoDatePickerModal(
            initialIsoDate = moveOutDate,
            onDateSelected = {
                moveOutDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TenantFormDialog(
    tenant: Tenant?,
    vacantRooms: List<Room>,
    preselectedRoom: Room?,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Room, Double, Double, String, Long, BillingCycle, String?, Int, Double?) -> Unit,
    onUpdate: (Tenant, String, String, String, String, Double, Double, String, Long, BillingCycle, String?) -> Unit,
) {
    val s = RamBhavanTheme.status
    var fullName by remember { mutableStateOf(tenant?.fullName ?: "") }
    var phone by remember { mutableStateOf(tenant?.phoneNumber ?: "") }
    var idType by remember { mutableStateOf(tenant?.idType ?: "Aadhaar") }
    var idNumber by remember { mutableStateOf(tenant?.maskedAadhaar ?: "") }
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
    // Default new tenants to ANNIVERSARY so rent is due exactly 1 month after move-in
    var billingCycle by remember { mutableStateOf(tenant?.billingCycleEnum ?: BillingCycle.ANNIVERSARY) }
    var dueDay by remember { mutableStateOf((tenant?.dueDay ?: 5L).toString()) }
    var notes by remember { mutableStateOf(tenant?.notes ?: "") }
    var openingPendingMonthsText by remember { mutableStateOf("0") }
    var openingPendingAmountText by remember { mutableStateOf("") }
    var roomMenuExpanded by remember { mutableStateOf(false) }
    var idMenuExpanded by remember { mutableStateOf(false) }
    var showMoveInPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val isAadhaar = idType.equals("Aadhaar", ignoreCase = true)
    val effectiveDayVal = (dueDay.toIntOrNull() ?: 5).coerceIn(1, 31)
    val (previewFirstMonth, previewFirstDueDate) = remember(moveInDate, billingCycle, effectiveDayVal) {
        Formatters.computeFirstDueDate(moveInDate, billingCycle, effectiveDayVal)
    }
    val openingPendingMonths = (openingPendingMonthsText.toIntOrNull() ?: 0).coerceIn(0, 24)
    val parsedRent = monthlyRent.toDoubleOrNull() ?: 0.0
    val parsedArrearPerMonth = openingPendingAmountText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: parsedRent
    val previewPastMonths = remember(openingPendingMonths, previewFirstMonth) {
        if (openingPendingMonths <= 0) {
            emptyList()
        } else {
            val monthBeforeFirst = Formatters.shiftMonth(previewFirstMonth, -1)
            val currentMonth = Formatters.currentMonthKey()
            val anchorMonth = if (currentMonth < monthBeforeFirst) currentMonth else monthBeforeFirst
            (openingPendingMonths - 1 downTo 0).map { offset ->
                Formatters.monthLabel(Formatters.shiftMonth(anchorMonth, -offset))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (tenant == null) "Add Tenant" else "Edit Tenant") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    fullName,
                    { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_name_input"),
                )
                OutlinedTextField(
                    phone,
                    { phone = it },
                    label = { Text("Phone Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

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
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = {
                                    idType = t
                                    if (t.equals("Aadhaar", ignoreCase = true)) {
                                        idNumber = idNumber.filter { it.isDigit() }.take(12)
                                    }
                                    idMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = idNumber,
                    onValueChange = { raw ->
                        idNumber = if (isAadhaar) {
                            raw.filter { it.isDigit() }.take(12)
                        } else {
                            raw.filter { it.isLetterOrDigit() || it == '-' || it == ' ' }.take(20)
                        }
                    },
                    label = {
                        Text(
                            if (isAadhaar) "Aadhaar Number (12 digits or last 4)"
                            else "$idType Number (optional)",
                        )
                    },
                    supportingText = {
                        if (isAadhaar && idNumber.length == 12) {
                            Text("Preview: ${Formatters.formatIdNumber("Aadhaar", idNumber)}")
                        } else if (isAadhaar) {
                            Text("${idNumber.length}/12 digits (leave blank or enter 4 or 12 digits)")
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isAadhaar) KeyboardType.Number else KeyboardType.Text,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tenant_aadhaar_input"),
                )

                if (tenant == null) {
                    if (vacantRooms.isEmpty()) {
                        Text(
                            "No vacant rooms available. Add a room in Rooms tab first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = s.overdue,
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

                OutlinedTextField(
                    monthlyRent,
                    { monthlyRent = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Monthly Rent (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    securityDeposit,
                    { securityDeposit = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Security Deposit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                CalendarDateField(
                    label = "Move-in / Entry Date *",
                    isoDate = moveInDate,
                    onOpenPicker = { showMoveInPicker = true },
                    testTag = "move_in_date_picker_button",
                )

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
                    OutlinedTextField(
                        dueDay,
                        { dueDay = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Fixed Due Day (1–31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Clear live preview of the first rent due date (1 month after entry)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = "First rent due: ${Formatters.displayDate(previewFirstDueDate)} (1 month after entry — will not show overdue today).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                // Opening Arrears section for already-staying tenants/students
                if (tenant == null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = s.overdueContainer.copy(alpha = 0.35f)),
                        border = BorderStroke(1.dp, if (openingPendingMonths > 0) s.overdue.copy(alpha = 0.45f) else s.borderSubtle),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Previous Pending Rent (আগের বাকি ভাড়া)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Already staying and owes 2–3 previous months? Add them as opening overdue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(0 to "0", 1 to "1 mo", 2 to "2 mo", 3 to "3 mo").forEach { (count, label) ->
                                    FilterChip(
                                        selected = openingPendingMonths == count,
                                        onClick = { openingPendingMonthsText = count.toString() },
                                        label = { Text(label) },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = openingPendingMonthsText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(2)
                                        openingPendingMonthsText = digits
                                    },
                                    label = { Text("Months (0–24)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("opening_pending_months_input"),
                                )
                                OutlinedTextField(
                                    value = openingPendingAmountText,
                                    onValueChange = { raw ->
                                        openingPendingAmountText = raw.filter { it.isDigit() || it == '.' }
                                    },
                                    label = { Text("₹/mo (opt.)") },
                                    placeholder = { Text(if (parsedRent > 0) parsedRent.toLong().toString() else "Rent") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (openingPendingMonths > 0) {
                                val totalArrear = parsedArrearPerMonth * openingPendingMonths
                                Text(
                                    text = "Will mark overdue: ${previewPastMonths.joinToString(", ")} • Total: ${Formatters.formatInr(totalArrear)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = s.overdue,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    notes,
                    { notes = it },
                    label = { Text("Additional Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = s.overdue) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rent = monthlyRent.toDoubleOrNull()
                    val deposit = securityDeposit.toDoubleOrNull() ?: 0.0
                    val dayVal = (dueDay.toLongOrNull() ?: 5L).coerceIn(1L, 31L)
                    val trimmedId = idNumber.trim()
                    val idInvalid = when {
                        trimmedId.isEmpty() -> false
                        isAadhaar -> trimmedId.length != 4 && trimmedId.length != 12
                        else -> trimmedId.length !in 4..20
                    }
                    val arrearMonths = openingPendingMonthsText.toIntOrNull() ?: 0
                    val arrearPerMonth = openingPendingAmountText.toDoubleOrNull()
                    when {
                        fullName.trim().isEmpty() -> error = "Full name is required."
                        phone.trim().length < 6 -> error = "Enter a valid phone number."
                        idInvalid -> error = if (isAadhaar) {
                            "Enter full 12-digit Aadhaar, last 4 digits, or leave blank."
                        } else {
                            "ID number must be 4–20 characters or leave blank."
                        }
                        tenant == null && selectedRoom == null -> error = "Please select a vacant room."
                        rent == null || rent <= 0 -> error = "Enter a valid monthly rent."
                        !Formatters.isValidIsoDate(moveInDate) -> error = "Please pick a valid move-in date."
                        tenant == null && arrearMonths !in 0..24 -> error = "Pending months must be between 0 and 24."
                        tenant == null && openingPendingAmountText.isNotBlank() && (arrearPerMonth == null || arrearPerMonth < 0) -> {
                            error = "Enter a valid pending rent amount per month."
                        }
                        else -> {
                            val effectiveDueDay = if (billingCycle == BillingCycle.ANNIVERSARY) {
                                moveInDate.split("-").getOrNull(2)?.toLongOrNull() ?: dayVal
                            } else dayVal
                            if (tenant == null) {
                                onAdd(
                                    fullName, phone, idType, trimmedId, selectedRoom!!,
                                    rent, deposit, moveInDate, effectiveDueDay, billingCycle,
                                    notes.ifBlank { null }, arrearMonths, arrearPerMonth?.takeIf { it > 0.0 },
                                )
                            } else {
                                onUpdate(
                                    tenant, fullName, phone, idType, trimmedId,
                                    rent, deposit, moveInDate, effectiveDueDay, billingCycle,
                                    notes.ifBlank { null },
                                )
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

    if (showMoveInPicker) {
        IsoDatePickerModal(
            initialIsoDate = moveInDate,
            onDateSelected = {
                moveInDate = it
                showMoveInPicker = false
            },
            onDismiss = { showMoveInPicker = false },
        )
    }
}

@Composable
internal fun CalendarDateField(
    label: String,
    isoDate: String,
    onOpenPicker: () -> Unit,
    testTag: String,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = "${Formatters.displayDate(isoDate)} ($isoDate)",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Open Calendar")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClick = onOpenPicker)
                .testTag(testTag),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IsoDatePickerModal(
    initialIsoDate: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialMillis = remember(initialIsoDate) {
        Formatters.isoToEpochMillis(initialIsoDate)
            ?: Formatters.isoToEpochMillis(Formatters.todayIso())
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        onDateSelected(Formatters.epochMillisToIso(millis))
                    } else {
                        onDismiss()
                    }
                },
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun ProfileRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
