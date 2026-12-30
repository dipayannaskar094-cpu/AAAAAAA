package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.data.AdminConfig
import com.example.data.AppMode
import com.example.data.AppSettings
import com.example.data.AuditLog
import com.example.data.BillingCycle
import com.example.data.CoAdmin
import com.example.data.Expense
import com.example.data.NotificationItem
import com.example.data.PaymentRecord
import com.example.data.RentObligation
import com.example.data.RentStatus
import com.example.data.Tenant
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseCategoryDonutChart
import com.example.ui.components.LoadingView
import com.example.ui.components.MetricStatCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.ProfitLossTrendChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.SingleMetricBarChart
import com.example.ui.theme.RamBhavanTheme
import com.example.util.Formatters
import com.example.util.PdfAndCsvExporter
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.MonthlySummary

@Composable
fun ReportsScreen(
    dashboardState: UiState<DashboardMetrics>,
    obligationsState: UiState<List<RentObligation>>,
    paymentsState: UiState<List<PaymentRecord>>,
    expensesState: UiState<List<Expense>>,
    tenantsState: UiState<List<Tenant>>,
    selectedMonth: String,
    computePeriodSummary: (List<String>) -> MonthlySummary,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    val context = LocalContext.current
    val s = RamBhavanTheme.status
    var periodMode by remember { mutableIntStateOf(0) } // 0 = Monthly, 1 = Quarterly, 2 = Yearly

    val periodMonths = remember(periodMode, selectedMonth) {
        when (periodMode) {
            0 -> listOf(selectedMonth)
            1 -> (-2..0).map { Formatters.shiftMonth(selectedMonth, it) }
            else -> (-11..0).map { Formatters.shiftMonth(selectedMonth, it) }
        }
    }
    val periodLabel = when (periodMode) {
        0 -> Formatters.fullMonthLabel(selectedMonth)
        1 -> "${Formatters.monthLabel(periodMonths.first())} – ${Formatters.monthLabel(periodMonths.last())}"
        else -> "Last 12 Months (${Formatters.monthLabel(periodMonths.first())} – ${Formatters.monthLabel(periodMonths.last())})"
    }

    val obligations = (obligationsState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val expenses = (expensesState as? UiState.Success)?.data ?: emptyList()
    val tenants = (tenantsState as? UiState.Success)?.data ?: emptyList()
    val today = Formatters.todayIso()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Monthly", "Quarterly", "Yearly").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = periodMode == idx,
                        onClick = { periodMode = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 3),
                    ) { Text(label) }
                }
            }
        }
        item {
            MonthSelectorBar(selectedMonth, onPrevMonth, onNextMonth)
        }

        when (dashboardState) {
            is UiState.Loading -> item { LoadingView("Calculating Profit & Loss…") }
            is UiState.Error -> item { EmptyStateCard(Icons.Filled.Warning, "Error", dashboardState.message) }
            is UiState.Success -> {
                val periodSummary = computePeriodSummary(periodMonths)
                val isProfit = periodSummary.netProfit >= 0.0

                item {
                    SectionHeader(title = "Profit & Loss — $periodLabel")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard("Expected Rent", Formatters.formatInr(periodSummary.expectedRent), null, Icons.Filled.AccountBalanceWallet, s.info, s.infoContainer, Modifier.weight(1f))
                        MetricStatCard("Collected Rent", Formatters.formatInr(periodSummary.collectedRent), "${periodSummary.collectionPercent.toInt()}% rate", Icons.Filled.Payments, s.paid, s.paidContainer, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard("Outstanding", Formatters.formatInr(periodSummary.outstandingRent), "Unpaid rent", Icons.Filled.Warning, s.overdue, s.overdueContainer, Modifier.weight(1f))
                        MetricStatCard("Expenses", Formatters.formatInr(periodSummary.totalExpenses), "Operating cost", Icons.Filled.ReceiptLong, s.pending, s.pendingContainer, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MetricStatCard(
                        title = if (isProfit) "Net Profit" else "Net Loss",
                        value = Formatters.formatInr(periodSummary.netProfit),
                        subtitle = "Excludes security deposits & unpaid rent",
                        icon = if (isProfit) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                        accentColor = if (isProfit) s.paid else s.overdue,
                        accentContainer = if (isProfit) s.paidContainer else s.overdueContainer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item { ProfitLossTrendChart(dashboardState.data.last6Months) }
                item {
                    SingleMetricBarChart(
                        title = "Income Comparison (6 Months)",
                        months = dashboardState.data.last6Months,
                        values = dashboardState.data.last6Months.map { it.collectedRent },
                        barColor = s.paid,
                    )
                }
                item {
                    ExpenseCategoryDonutChart(dashboardState.data.expenseByCategory)
                }

                // 6 Exportable Reports (PDF + CSV)
                item {
                    SectionHeader(title = "Export & Print Reports")
                    Spacer(modifier = Modifier.height(8.dp))
                    val reportButtons = listOf(
                        "Monthly Rent Collection Report" to "rent_collection",
                        "Monthly Expense Report" to "monthly_expenses",
                        "Outstanding Rent Report" to "outstanding_rent",
                        "Tenant Payment History" to "tenant_payments",
                        "Monthly Profit / Loss Report" to "profit_loss",
                        "Annual Financial Report" to "annual_financial",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        reportButtons.forEach { (title, key) ->
                            ReportExportCard(
                                title = title,
                                onExportPdf = { printNow ->
                                    try {
                                        val (headers, rows, summary) = buildReportData(
                                            key, periodMonths, periodSummary, obligations, payments, expenses, tenants, today, computePeriodSummary,
                                        )
                                        val file = PdfAndCsvExporter.generateTabularReportPdf(
                                            context, title, periodLabel, summary, headers, rows, key,
                                        )
                                        if (printNow) {
                                            PdfAndCsvExporter.printPdfFile(context, file, title)
                                        } else {
                                            PdfAndCsvExporter.shareFile(context, file, "application/pdf", "Share $title")
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onExportCsv = {
                                    try {
                                        val (headers, rows, _) = buildReportData(
                                            key, periodMonths, periodSummary, obligations, payments, expenses, tenants, today, computePeriodSummary,
                                        )
                                        val file = PdfAndCsvExporter.generateCsvFile(context, headers, rows, key)
                                        PdfAndCsvExporter.shareFile(context, file, "text/csv", "Share $title (CSV)")
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "CSV export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

private fun buildReportData(
    key: String,
    periodMonths: List<String>,
    summary: MonthlySummary,
    obligations: List<RentObligation>,
    payments: List<PaymentRecord>,
    expenses: List<Expense>,
    tenants: List<Tenant>,
    today: String,
    computePeriodSummary: (List<String>) -> MonthlySummary,
): Triple<List<String>, List<List<String>>, List<Pair<String, String>>> {
    val monthSet = periodMonths.toSet()
    return when (key) {
        "rent_collection" -> {
            val rows = payments.filter { it.paymentDate.take(7) in monthSet }.map {
                listOf(it.receiptNumber, it.tenantName, it.roomNumber, it.billingMonth, Formatters.formatInr(it.amountPaid), it.methodEnum.label)
            }
            Triple(
                listOf("Receipt", "Tenant", "Room", "Month", "Amount", "Method"),
                rows,
                listOf("Total Collected" to Formatters.formatInr(summary.collectedRent), "Payments Count" to rows.size.toString()),
            )
        }
        "monthly_expenses" -> {
            val rows = expenses.filter { it.monthKey in monthSet }.map {
                listOf(it.date, it.title, it.category, it.roomNumber ?: "All", Formatters.formatInr(it.amount), it.methodEnum.label)
            }
            Triple(
                listOf("Date", "Title", "Category", "Room", "Amount", "Method"),
                rows,
                listOf("Total Expenses" to Formatters.formatInr(summary.totalExpenses), "Entries" to rows.size.toString()),
            )
        }
        "outstanding_rent" -> {
            val rows = obligations.filter { it.remainingAmount > 0.01 }.map {
                val st = Formatters.effectiveStatus(it.amountDue, it.amountPaid, it.dueDate, today)
                val od = if (st == RentStatus.OVERDUE) "${Formatters.overdueDays(it.dueDate, today)}d" else "0d"
                listOf(it.tenantName, it.roomNumber, it.billingMonth, Formatters.formatInr(it.remainingAmount), st.label, od)
            }
            Triple(
                listOf("Tenant", "Room", "Month", "Due", "Status", "Overdue"),
                rows,
                listOf("Total Outstanding" to Formatters.formatInr(obligations.sumOf { it.remainingAmount })),
            )
        }
        "tenant_payments" -> {
            val rows = payments.map {
                listOf(it.tenantName, it.roomNumber, it.paymentDate, it.billingMonth, Formatters.formatInr(it.amountPaid), it.methodEnum.label)
            }
            Triple(
                listOf("Tenant", "Room", "Date", "Month", "Paid", "Method"),
                rows,
                listOf("Active/Archived Tenants" to tenants.size.toString(), "Total Payments" to rows.size.toString()),
            )
        }
        "profit_loss" -> {
            val rows = periodMonths.map { mk ->
                val ms = computePeriodSummary(listOf(mk))
                listOf(Formatters.monthLabel(mk), Formatters.formatInr(ms.expectedRent), Formatters.formatInr(ms.collectedRent), Formatters.formatInr(ms.totalExpenses), Formatters.formatInr(ms.netProfit))
            }
            Triple(
                listOf("Month", "Expected", "Collected", "Expenses", "Net P/L"),
                rows,
                listOf(
                    "Collected Rent" to Formatters.formatInr(summary.collectedRent),
                    "Total Expenses" to Formatters.formatInr(summary.totalExpenses),
                    (if (summary.netProfit >= 0) "Net Profit" else "Net Loss") to Formatters.formatInr(summary.netProfit),
                ),
            )
        }
        else -> {
            val last12 = (-11..0).map { Formatters.shiftMonth(Formatters.currentMonthKey(), it) }
            val ann = computePeriodSummary(last12)
            val rows = last12.map { mk ->
                val ms = computePeriodSummary(listOf(mk))
                listOf(Formatters.monthLabel(mk), Formatters.formatInr(ms.collectedRent), Formatters.formatInr(ms.totalExpenses), Formatters.formatInr(ms.netProfit), "${ms.collectionPercent.toInt()}%")
            }
            Triple(
                listOf("Month", "Collected", "Expenses", "Net P/L", "Rate"),
                rows,
                listOf(
                    "Annual Collected" to Formatters.formatInr(ann.collectedRent),
                    "Annual Expenses" to Formatters.formatInr(ann.totalExpenses),
                    "Annual Net P/L" to Formatters.formatInr(ann.netProfit),
                ),
            )
        }
    }
}

@Composable
private fun ReportExportCard(
    title: String,
    onExportPdf: (printNow: Boolean) -> Unit,
    onExportCsv: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, RamBhavanTheme.status.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { onExportPdf(false) }) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share PDF", tint = RamBhavanTheme.status.overdue)
            }
            IconButton(onClick = { onExportPdf(true) }) {
                Icon(Icons.Filled.Print, contentDescription = "Print PDF", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onExportCsv) {
                Icon(Icons.Filled.TableChart, contentDescription = "Export CSV", tint = RamBhavanTheme.status.paid)
            }
        }
    }
}

@Composable
fun NotificationsDialog(
    notifications: List<NotificationItem>,
    onDismiss: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit,
    onClearAll: (List<String>) -> Unit = {},
    canClear: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications (${notifications.count { !it.read }})")
                val unreadIds = notifications.filter { !it.read }.map { it.id }
                Row {
                    if (unreadIds.isNotEmpty()) {
                        TextButton(onClick = { onMarkAllRead(unreadIds) }) { Text("Read all") }
                    }
                    if (canClear && notifications.isNotEmpty()) {
                        TextButton(
                            onClick = { onClearAll(notifications.map { it.id }) },
                            modifier = Modifier.testTag("clear_all_notifications_button"),
                        ) {
                            Text("Clear", color = RamBhavanTheme.status.overdue)
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "In-app alerts sync live with Cloud Firestore. Background push alerts when the app is closed require configuring Firebase Cloud Messaging + Cloud Functions scheduler in the Firebase Console.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (notifications.isEmpty()) {
                    EmptyStateCard(Icons.Filled.Notifications, "All caught up", "Payment, overdue, and expense alerts will appear here.")
                } else {
                    notifications.take(25).forEach { item ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            ),
                            border = BorderStroke(1.dp, RamBhavanTheme.status.borderSubtle),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(item.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!item.read) {
                                    TextButton(onClick = { onMarkRead(item.id) }) { Text("Read") }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun SettingsDialog(
    adminDisplayName: String,
    adminEmail: String,
    isPrimaryOwner: Boolean,
    coAdmins: List<CoAdmin>,
    onAddCoAdmin: (String, String, (Boolean) -> Unit) -> Unit,
    onRemoveCoAdmin: (CoAdmin, (Boolean) -> Unit) -> Unit,
    settings: AppSettings?,
    auditLogs: List<AuditLog>,
    onDismiss: () -> Unit,
    onSaveSettings: (BillingCycle, Long, List<String>, Long, Boolean, Boolean, Boolean, Boolean, String, String, String, (Boolean) -> Unit) -> Unit,
    onBackupExport: () -> Unit,
    onSignOut: () -> Unit,
    appMode: AppMode = AppMode.CLIENT,
    onSelectAppMode: (AppMode) -> Unit = {},
    liveCountsSummary: String = "",
    totalLiveRecords: Int = 0,
    onResetAllData: ((Boolean) -> Unit) -> Unit = {},
) {
    var billingCycle by remember(settings) { mutableStateOf(BillingCycle.fromRaw(settings?.defaultBillingCycle)) }
    var dueDay by remember(settings) { mutableStateOf((settings?.defaultDueDay ?: 5L).toString()) }
    var customCategories by remember(settings) { mutableStateOf(settings?.customCategories ?: emptyList()) }
    var newCategory by remember { mutableStateOf("") }
    var reminderDays by remember(settings) { mutableStateOf((settings?.reminderDaysBefore ?: 3L).toString()) }
    var autoReminders by remember(settings) { mutableStateOf(settings?.autoRemindersEnabled ?: true) }
    var paymentAlerts by remember(settings) { mutableStateOf(settings?.paymentAlertsEnabled ?: true) }
    var overdueAlerts by remember(settings) { mutableStateOf(settings?.overdueAlertsEnabled ?: true) }
    var expenseAlerts by remember(settings) { mutableStateOf(settings?.expenseAlertsEnabled ?: true) }
    var address by remember(settings) { mutableStateOf(settings?.propertyAddress ?: "") }
    var phone by remember(settings) { mutableStateOf(settings?.ownerPhone ?: "") }
    var upiId by remember(settings) { mutableStateOf(settings?.ownerUpiId ?: "") }
    var showAuditLogs by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // Co-admin form state (Primary Owner only)
    var coAdminEmail by remember { mutableStateOf("") }
    var coAdminName by remember { mutableStateOf("") }
    var coAdminError by remember { mutableStateOf<String?>(null) }
    var pendingRemoveCoAdmin by remember { mutableStateOf<CoAdmin?>(null) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = RamBhavanTheme.status.overdue) },
            title = { Text("Reset Entire Dashboard to 0?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This permanently deletes all rooms, tenants, rent obligations, payments, expenses, and notifications so the entire app starts fresh at 0 / ₹0.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (liveCountsSummary.isNotBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RamBhavanTheme.status.overdueContainer.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Will delete $totalLiveRecords item(s): $liveCountsSummary.\n" +
                                    "Owner login, co-admins, settings, and audit log stay safe.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    Text(
                        "Tip: Save a CSV backup first if you want to keep these records aside.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onBackupExport,
                        modifier = Modifier.fillMaxWidth().testTag("reset_dialog_backup_button"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Backup CSV First")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllData { ok ->
                            if (ok) {
                                showResetConfirm = false
                                onDismiss()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                    modifier = Modifier.testTag("confirm_reset_dashboard_button"),
                ) {
                    Text("Clear All to 0")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
        return
    }

    if (pendingRemoveCoAdmin != null) {
        val target = pendingRemoveCoAdmin!!
        AlertDialog(
            onDismissRequest = { pendingRemoveCoAdmin = null },
            title = { Text("Remove Co-Admin?") },
            text = {
                Text("${target.displayName} (${target.email}) will immediately lose access to Ram Bhavan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveCoAdmin(target) {
                            pendingRemoveCoAdmin = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                    modifier = Modifier.testTag("confirm_remove_coadmin_button"),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveCoAdmin = null }) { Text("Cancel") }
            },
        )
        return
    }

    if (showAuditLogs) {
        AlertDialog(
            onDismissRequest = { showAuditLogs = false },
            title = { Text("Audit History (${auditLogs.size})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (auditLogs.isEmpty()) {
                        Text("No audit records yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        auditLogs.take(40).forEach { log ->
                            Column {
                                Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                Text(log.actorEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuditLogs = false }) { Text("Close") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Admin & Settings")
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                adminDisplayName.ifBlank { if (isPrimaryOwner) "Property Owner" else "Co-Admin" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (isPrimaryOwner) "PRIMARY OWNER" else "CO-ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text("Signed in: $adminEmail", style = MaterialTheme.typography.bodySmall)
                        Text("${AdminConfig.PROPERTY_NAME} (${AdminConfig.PROPERTY_BENGALI_NAME}) • ₹ • Asia/Kolkata", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Co-Admin Management Section
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, RamBhavanTheme.status.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Co-Admin Access (${coAdmins.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (isPrimaryOwner) {
                            Text(
                                "Add a trusted Google email so they can sign in and manage rooms, tenants, rent, and expenses. Only you can add/remove co-admins or change owner settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = coAdminEmail,
                                onValueChange = {
                                    coAdminEmail = it
                                    coAdminError = null
                                },
                                label = { Text("Co-Admin Gmail") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("coadmin_email_input"),
                            )
                            OutlinedTextField(
                                value = coAdminName,
                                onValueChange = { coAdminName = it },
                                label = { Text("Name (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("coadmin_name_input"),
                            )
                            if (!coAdminError.isNullOrBlank()) {
                                Text(
                                    text = coAdminError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RamBhavanTheme.status.overdue,
                                )
                            }
                            Button(
                                onClick = {
                                    val clean = coAdminEmail.trim().lowercase()
                                    if (!Regex("^[^/\\s@]+@[^/\\s@]+\\.[^/\\s@]+$").matches(clean)) {
                                        coAdminError = "Enter a valid email address."
                                    } else if (clean.equals(AdminConfig.AUTHORIZED_EMAIL, ignoreCase = true)) {
                                        coAdminError = "Owner email is already authorized."
                                    } else {
                                        onAddCoAdmin(clean, coAdminName.trim()) { ok ->
                                            if (ok) {
                                                coAdminEmail = ""
                                                coAdminName = ""
                                                coAdminError = null
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("add_coadmin_button"),
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Co-Admin")
                            }

                            if (coAdmins.isEmpty()) {
                                Text(
                                    "No co-admins added yet. Only your owner account can log in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                HorizontalDivider()
                                coAdmins.forEach { admin ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                admin.displayName.ifBlank { "Co-Admin" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                admin.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingRemoveCoAdmin = admin },
                                            modifier = Modifier.testTag("remove_coadmin_${admin.email}"),
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Remove co-admin ${admin.email}",
                                                tint = RamBhavanTheme.status.overdue,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                "You are signed in as an approved Co-Admin. Access control and owner settings are managed by ${AdminConfig.AUTHORIZED_EMAIL}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (isPrimaryOwner) {
                    Text("Property Information", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(address, { address = it }, label = { Text("Building Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Owner Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(upiId, { upiId = it }, label = { Text("Owner UPI ID (for receipts)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Default Rent Billing", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BillingCycle.entries.forEach { bc ->
                            FilterChip(selected = billingCycle == bc, onClick = { billingCycle = bc }, label = { Text(bc.shortLabel) })
                        }
                    }
                    OutlinedTextField(dueDay, { dueDay = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Default Due Day (1–31)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("Custom Expense Categories", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(newCategory, { newCategory = it }, label = { Text("Add category") }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            val cleaned = newCategory.trim()
                            if (cleaned.isNotEmpty() && cleaned !in customCategories && cleaned !in AdminConfig.DEFAULT_EXPENSE_CATEGORIES) {
                                customCategories = customCategories + cleaned
                                newCategory = ""
                            }
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add custom category")
                        }
                    }
                    if (customCategories.isNotEmpty()) {
                        Text("Custom: ${customCategories.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    }

                    Text("Notifications", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(reminderDays, { reminderDays = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Remind days before due") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ToggleRow("Auto Rent Reminders", autoReminders) { autoReminders = it }
                    ToggleRow("Payment Received Alerts", paymentAlerts) { paymentAlerts = it }
                    ToggleRow("Overdue Alerts", overdueAlerts) { overdueAlerts = it }
                    ToggleRow("New Expense Alerts", expenseAlerts) { expenseAlerts = it }
                }

                if (isPrimaryOwner) {
                    val isDemo = appMode == AppMode.DEMO
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDemo) {
                                RamBhavanTheme.status.pendingContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isDemo) RamBhavanTheme.status.pending.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        ),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "App Mode (ডেমো / ক্লায়েন্ট মোড)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Owner locked",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = isDemo,
                                    onClick = { if (!isDemo) onSelectAppMode(AppMode.DEMO) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    modifier = Modifier.testTag("mode_demo_button"),
                                ) { Text("Demo (Live)") }
                                SegmentedButton(
                                    selected = !isDemo,
                                    onClick = { if (isDemo) onSelectAppMode(AppMode.CLIENT) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    modifier = Modifier.testTag("mode_client_button"),
                                ) { Text("Client (Locked)") }
                            }
                            Text(
                                if (isDemo) {
                                    "Demo / Test Mode active: dashboard updates live as you add rooms, tenants, dues & payments. Database reset to 0 is unlocked below."
                                } else {
                                    "Client Mode active & locked: nobody else (including co-admins or clients) can switch modes, reset data, or delete any records without signing in as ${AdminConfig.AUTHORIZED_EMAIL}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (liveCountsSummary.isNotBlank()) {
                                Text(
                                    "Live records: $liveCountsSummary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isDemo) {
                                OutlinedButton(
                                    onClick = { showResetConfirm = true },
                                    enabled = totalLiveRecords > 0,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RamBhavanTheme.status.overdue),
                                    border = BorderStroke(1.dp, RamBhavanTheme.status.overdue.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth().testTag("reset_dashboard_data_button"),
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (totalLiveRecords > 0) "Clear All Dashboard Data (Reset to 0)" else "Dashboard Already Empty (0)")
                                }
                            } else {
                                Text(
                                    "Reset locked in Client Mode. Switch to Demo Mode to clear all records.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        border = BorderStroke(1.dp, RamBhavanTheme.status.borderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${appMode.label.uppercase()} • Locked by Primary Owner (${AdminConfig.AUTHORIZED_EMAIL}). Deleting any records, mode switching, and database reset are restricted to the owner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                OutlinedButton(onClick = onBackupExport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Full Ledger Backup (CSV)")
                }
                OutlinedButton(onClick = { showAuditLogs = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View Audit History (${auditLogs.size})")
                }
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        },
        confirmButton = {
            if (isPrimaryOwner) {
                Button(onClick = {
                    onSaveSettings(
                        billingCycle,
                        (dueDay.toLongOrNull() ?: 5L).coerceIn(1L, 31L),
                        customCategories,
                        (reminderDays.toLongOrNull() ?: 3L).coerceIn(0L, 30L),
                        autoReminders,
                        paymentAlerts,
                        overdueAlerts,
                        expenseAlerts,
                        address,
                        phone,
                        upiId,
                    ) { ok -> if (ok) onDismiss() }
                }) { Text("Save") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (isPrimaryOwner) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
