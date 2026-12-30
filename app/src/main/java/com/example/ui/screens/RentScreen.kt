package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.AdminConfig
import com.example.data.AppSettings
import com.example.data.PaymentMethod
import com.example.data.PaymentRecord
import com.example.data.RentObligation
import com.example.data.RentStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingView
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.RentStatusBadge
import com.example.ui.theme.RamBhavanTheme
import com.example.util.Formatters
import com.example.util.PdfAndCsvExporter
import java.util.UUID

@Composable
fun RentScreen(
    obligationsState: UiState<List<RentObligation>>,
    paymentsState: UiState<List<PaymentRecord>>,
    settings: AppSettings?,
    selectedMonth: String,
    ownerDisplayName: String,
    isPrimaryOwner: Boolean = false,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSyncLedger: () -> Unit,
    onRecordPayment: (RentObligation, Double, String, PaymentMethod, String?, String?, String, (PaymentRecord) -> Unit) -> Unit,
    onCorrectPayment: (PaymentRecord, PaymentMethod, String, String, String, (Boolean) -> Unit) -> Unit,
    onDeletePayment: (PaymentRecord, (Boolean) -> Unit) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Ledger, 1 = Payment History
    var statusFilter by remember { mutableStateOf<RentStatus?>(null) }
    var showAllMonthsDue by remember { mutableStateOf(false) }
    var paymentSearch by remember { mutableStateOf("") }
    var paymentMethodFilter by remember { mutableStateOf<PaymentMethod?>(null) }

    var collectingObligation by remember { mutableStateOf<RentObligation?>(null) }
    var correctingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var deletingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var receiptToPreview by remember { mutableStateOf<PaymentRecord?>(null) }
    val today = Formatters.todayIso()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("rent_tab_ledger"),
            ) { Text("Rent Ledger") }
            SegmentedButton(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("rent_tab_history"),
            ) { Text("Payment History") }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (tabIndex == 0) {
            MonthSelectorBar(selectedMonth, onPrevMonth, onNextMonth)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onSyncLedger,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("sync_ledger_button"),
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync Dues", style = MaterialTheme.typography.labelMedium)
                }
                FilterChip(
                    selected = showAllMonthsDue,
                    onClick = { showAllMonthsDue = !showAllMonthsDue },
                    label = { Text("All Overdue") },
                )
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All") },
                )
                RentStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.label) },
                    )
                }
            }

            when (obligationsState) {
                is UiState.Loading -> LoadingView("Loading rent ledger…")
                is UiState.Error -> EmptyStateCard(Icons.Filled.ErrorOutline, "Error", obligationsState.message)
                is UiState.Success -> {
                    val base = if (showAllMonthsDue) {
                        obligationsState.data.filter { it.remainingAmount > 0.01 }
                    } else {
                        obligationsState.data.filter { it.billingMonth == selectedMonth }
                    }
                    val filtered = base.filter { ob ->
                        val eff = Formatters.effectiveStatus(ob.amountDue, ob.amountPaid, ob.dueDate, today)
                        statusFilter == null || eff == statusFilter
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "No rent obligations for ${Formatters.monthLabel(selectedMonth)}",
                            description = "Tap 'Sync Dues' to generate monthly rent entries for active tenants.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { ob ->
                                val effStatus = Formatters.effectiveStatus(ob.amountDue, ob.amountPaid, ob.dueDate, today)
                                val overdueDays = if (effStatus == RentStatus.OVERDUE) Formatters.overdueDays(ob.dueDate, today) else 0
                                ObligationCard(
                                    obligation = ob,
                                    effectiveStatus = effStatus,
                                    overdueDays = overdueDays,
                                    onCollect = { collectingObligation = ob },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Payment History Tab
            OutlinedTextField(
                value = paymentSearch,
                onValueChange = { paymentSearch = it },
                placeholder = { Text("Search tenant, room, or receipt no…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = paymentMethodFilter == null,
                    onClick = { paymentMethodFilter = null },
                    label = { Text("All Methods") },
                )
                PaymentMethod.entries.forEach { pm ->
                    FilterChip(
                        selected = paymentMethodFilter == pm,
                        onClick = { paymentMethodFilter = pm },
                        label = { Text(pm.label) },
                    )
                }
            }

            when (paymentsState) {
                is UiState.Loading -> LoadingView("Loading payment history…")
                is UiState.Error -> EmptyStateCard(Icons.Filled.ErrorOutline, "Error", paymentsState.message)
                is UiState.Success -> {
                    val q = paymentSearch.trim().lowercase()
                    val filtered = paymentsState.data.filter { p ->
                        val matchesQ = q.isEmpty() ||
                            p.tenantName.lowercase().contains(q) ||
                            p.roomNumber.lowercase().contains(q) ||
                            p.receiptNumber.lowercase().contains(q)
                        val matchesM = paymentMethodFilter == null || p.methodEnum == paymentMethodFilter
                        matchesQ && matchesM
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Receipt,
                            title = "No payments recorded",
                            description = "Collected rent payments and receipts will appear here permanently.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { pay ->
                                PaymentHistoryCard(
                                    payment = pay,
                                    canDelete = isPrimaryOwner,
                                    onViewReceipt = { receiptToPreview = pay },
                                    onCorrect = { correctingPayment = pay },
                                    onDelete = { deletingPayment = pay },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    collectingObligation?.let { ob ->
        RecordPaymentDialog(
            obligation = ob,
            onDismiss = { collectingObligation = null },
            onConfirmRecord = { amount, date, method, ref, notes, idemKey ->
                onRecordPayment(ob, amount, date, method, ref, notes, idemKey) { record ->
                    collectingObligation = null
                    receiptToPreview = record
                }
            },
        )
    }

    correctingPayment?.let { pay ->
        CorrectPaymentDialog(
            payment = pay,
            onDismiss = { correctingPayment = null },
            onSave = { method, ref, corrNote, notes ->
                onCorrectPayment(pay, method, ref, corrNote, notes) { ok ->
                    if (ok) correctingPayment = null
                }
            },
        )
    }

    deletingPayment?.let { pay ->
        AlertDialog(
            onDismissRequest = { deletingPayment = null },
            title = { Text("Delete Payment ${pay.receiptNumber}?") },
            text = {
                Text(
                    "Remove ${Formatters.formatInr(pay.amountPaid)} paid by ${pay.tenantName} (Room ${pay.roomNumber})? " +
                        "The linked rent obligation balance will be updated automatically.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePayment(pay) { ok ->
                            if (ok) deletingPayment = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                    modifier = Modifier.testTag("confirm_delete_payment_button"),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPayment = null }) { Text("Cancel") }
            },
        )
    }

    receiptToPreview?.let { pay ->
        AlertDialog(
            onDismissRequest = { receiptToPreview = null },
            title = { Text("Receipt ${pay.receiptNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tenant: ${pay.tenantName} (Room ${pay.roomNumber})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Month: ${Formatters.fullMonthLabel(pay.billingMonth)}", style = MaterialTheme.typography.bodySmall)
                    Text("Amount Paid: ${Formatters.formatInr(pay.amountPaid)}", style = MaterialTheme.typography.titleMedium, color = RamBhavanTheme.status.paid, fontWeight = FontWeight.Bold)
                    Text("Date: ${Formatters.displayDate(pay.paymentDate)}", style = MaterialTheme.typography.bodySmall)
                    Text("Method: ${pay.methodEnum.label}", style = MaterialTheme.typography.bodySmall)
                    if (!pay.transactionRef.isNullOrBlank()) {
                        Text("Ref: ${pay.transactionRef}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!pay.correctionNote.isNullOrBlank()) {
                        Text("Correction: ${pay.correctionNote}", style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.pending)
                    }
                    Text(
                        "Property Owner: ${AdminConfig.PROPERTY_OWNER_NAME} (${AdminConfig.PROPERTY_OWNER_BENGALI_NAME})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        try {
                            val file = PdfAndCsvExporter.generatePaymentReceiptPdf(
                                context, pay,
                                settings?.propertyAddress.orEmpty(),
                                ownerDisplayName.ifBlank { AdminConfig.PROPERTY_OWNER_NAME },
                                settings?.ownerPhone.orEmpty(),
                            )
                            PdfAndCsvExporter.printPdfFile(context, file, "Receipt_${pay.receiptNumber}")
                        } catch (e: Exception) {
                            Toast.makeText(context, "Print failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Print")
                    }
                    Button(onClick = {
                        try {
                            val file = PdfAndCsvExporter.generatePaymentReceiptPdf(
                                context, pay,
                                settings?.propertyAddress.orEmpty(),
                                ownerDisplayName.ifBlank { AdminConfig.PROPERTY_OWNER_NAME },
                                settings?.ownerPhone.orEmpty(),
                            )
                            PdfAndCsvExporter.shareFile(context, file, "application/pdf", "Share Rent Receipt")
                        } catch (e: Exception) {
                            Toast.makeText(context, "Share failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { receiptToPreview = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun ObligationCard(
    obligation: RentObligation,
    effectiveStatus: RentStatus,
    overdueDays: Int,
    onCollect: () -> Unit,
) {
    val s = RamBhavanTheme.status
    val borderColor = if (effectiveStatus == RentStatus.OVERDUE) s.overdue.copy(alpha = 0.5f) else s.borderSubtle
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${obligation.tenantName} • Room ${obligation.roomNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${Formatters.monthLabel(obligation.billingMonth)} • Due ${Formatters.displayDate(obligation.dueDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (effectiveStatus == RentStatus.OVERDUE) s.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RentStatusBadge(effectiveStatus)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniFigure("Rent", Formatters.formatInr(obligation.amountDue), MaterialTheme.colorScheme.onSurface)
                MiniFigure("Paid", Formatters.formatInr(obligation.amountPaid), s.paid)
                MiniFigure(
                    "Remaining",
                    Formatters.formatInr(obligation.remainingAmount),
                    if (obligation.remainingAmount > 0.01) s.overdue else s.paid,
                )
            }
            if (overdueDays > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Overdue by $overdueDays day(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = s.overdue,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (obligation.remainingAmount > 0.01) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onCollect,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("mark_paid_button_${obligation.roomNumber}"),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (obligation.amountPaid > 0.01) "Record Balance / Partial" else "Mark as Paid / Collect")
                }
            }
        }
    }
}

@Composable
private fun MiniFigure(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun PaymentHistoryCard(
    payment: PaymentRecord,
    canDelete: Boolean,
    onViewReceipt: () -> Unit,
    onCorrect: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = RamBhavanTheme.status
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, s.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${payment.tenantName} • Room ${payment.roomNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${Formatters.monthLabel(payment.billingMonth)} • ${payment.methodEnum.label} • ${Formatters.displayDate(payment.paymentDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Receipt: ${payment.receiptNumber}${if (payment.status == "CORRECTED") " • CORRECTED" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (payment.status == "CORRECTED") s.pending else s.info,
                )
            }
            Text(
                Formatters.formatInr(payment.amountPaid),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = s.paid,
            )
            IconButton(onClick = onViewReceipt) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = "View PDF receipt", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onCorrect) {
                Icon(Icons.Filled.EditNote, contentDescription = "Controlled correction", tint = s.pending)
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_payment_${payment.id}"),
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete payment", tint = s.overdue)
                }
            }
        }
    }
}

@Composable
private fun RecordPaymentDialog(
    obligation: RentObligation,
    onDismiss: () -> Unit,
    onConfirmRecord: (Double, String, PaymentMethod, String?, String?, String) -> Unit,
) {
    val remaining = obligation.remainingAmount
    var amountStr by remember { mutableStateOf(if (remaining % 1.0 == 0.0) remaining.toLong().toString() else remaining.toString()) }
    var paymentDate by remember { mutableStateOf(Formatters.todayIso()) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var txRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showConfirmStep by remember { mutableStateOf(false) }
    val idempotencyKey = remember { UUID.randomUUID().toString() }

    if (showConfirmStep) {
        val amt = amountStr.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { showConfirmStep = false },
            title = { Text("Confirm Rent Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Please confirm before recording this permanent financial entry:")
                    Text("Tenant: ${obligation.tenantName} (Room ${obligation.roomNumber})", fontWeight = FontWeight.Bold)
                    Text("Month: ${Formatters.fullMonthLabel(obligation.billingMonth)}")
                    Text("Amount: ${Formatters.formatInr(amt)} via ${method.label}", color = RamBhavanTheme.status.paid, fontWeight = FontWeight.Bold)
                    if (amt + 0.01 < remaining) {
                        Text(
                            "Note: This is a PARTIAL payment. Remaining balance will be ${Formatters.formatInr(remaining - amt)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RamBhavanTheme.status.pending,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmRecord(amt, paymentDate, method, txRef.ifBlank { null }, notes.ifBlank { null }, idempotencyKey)
                    },
                    modifier = Modifier.testTag("confirm_payment_button"),
                ) { Text("Confirm & Generate Receipt") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmStep = false }) { Text("Back") }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Collect Rent — Room ${obligation.roomNumber}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "${obligation.tenantName} • ${Formatters.fullMonthLabel(obligation.billingMonth)}\nRemaining Due: ${Formatters.formatInr(remaining)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Amount Paid (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
                    )
                    OutlinedTextField(
                        value = paymentDate,
                        onValueChange = { paymentDate = it },
                        label = { Text("Payment Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = method == pm,
                                onClick = { method = pm },
                                label = { Text(pm.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = txRef,
                        onValueChange = { txRef = it },
                        label = { Text("Transaction Reference / UTR (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.overdue) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    when {
                        amt == null || amt <= 0 -> error = "Enter a valid positive amount."
                        amt > remaining + 0.01 -> error = "Amount cannot exceed ${Formatters.formatInr(remaining)}."
                        !Formatters.isValidIsoDate(paymentDate) -> error = "Use YYYY-MM-DD format."
                        else -> showConfirmStep = true
                    }
                }) { Text("Review & Confirm") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CorrectPaymentDialog(
    payment: PaymentRecord,
    onDismiss: () -> Unit,
    onSave: (PaymentMethod, String, String, String) -> Unit,
) {
    var method by remember { mutableStateOf(payment.methodEnum) }
    var txRef by remember { mutableStateOf(payment.transactionRef ?: "") }
    var corrNote by remember { mutableStateOf(payment.correctionNote ?: "") }
    var notes by remember { mutableStateOf(payment.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Controlled Correction") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Receipt ${payment.receiptNumber} • ${Formatters.formatInr(payment.amountPaid)}. Recorded amount cannot be deleted or overwritten; only metadata corrections with an audit reason are permitted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.label) })
                    }
                }
                OutlinedTextField(txRef, { txRef = it }, label = { Text("Transaction Ref / UTR") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(corrNote, { corrNote = it }, label = { Text("Correction Reason *") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.overdue) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (corrNote.trim().isEmpty()) error = "Correction reason is required for the audit log."
                else onSave(method, txRef, corrNote, notes)
            }) { Text("Save Correction") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
