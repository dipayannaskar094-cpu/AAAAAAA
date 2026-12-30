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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminConfig
import com.example.data.AppMode
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingView
import com.example.ui.components.MetricStatCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SingleMetricBarChart
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NotoSansBengali
import com.example.ui.theme.RamBhavanTheme
import com.example.util.ContactIntents
import com.example.util.Formatters
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.OverdueTenantSummary
import com.example.viewmodel.UpcomingDueItem

@Composable
fun DashboardScreen(
    state: UiState<DashboardMetrics>,
    selectedMonth: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddTenant: () -> Unit,
    onQuickAddRoom: () -> Unit,
    onQuickCollectRent: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickViewReports: () -> Unit,
    appMode: AppMode = AppMode.CLIENT,
    isPrimaryOwner: Boolean = false,
    onSwitchToClientMode: () -> Unit = {},
) {
    val context = LocalContext.current
    val s = RamBhavanTheme.status
    val demoZeroMode = appMode == AppMode.DEMO

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Demo Zero View Banner (keeps real data untouched)
        if (demoZeroMode) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = s.pendingContainer),
                    border = BorderStroke(1.dp, s.pending.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DEMO / TEST MODE (LIVE)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = s.onPendingContainer,
                            )
                            Text(
                                text = if (isPrimaryOwner) {
                                    "Live updates are ON — adding rooms, tenants, dues & payments updates right away. Reset to 0 is unlocked in Settings."
                                } else {
                                    "Demo / test mode is active. Only the primary owner can switch modes or delete records."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = s.onPendingContainer,
                            )
                        }
                        if (isPrimaryOwner) {
                            androidx.compose.material3.TextButton(
                                onClick = onSwitchToClientMode,
                                modifier = Modifier.testTag("exit_demo_mode_button"),
                            ) {
                                Text("Client Mode", fontWeight = FontWeight.Bold, color = s.pending)
                            }
                        }
                    }
                }
            }
        }

        // Brand Hero Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                            )
                        )
                    )
                    .padding(18.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = AdminConfig.PROPERTY_NAME,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = AdminConfig.PROPERTY_BENGALI_NAME,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = NotoSansBengali),
                                color = s.goldContainer,
                            )
                        }
                        StatusBadge(
                            label = when {
                                appMode == AppMode.DEMO -> "DEMO MODE"
                                isPrimaryOwner -> "OWNER • CLIENT"
                                else -> "CLIENT MODE"
                            },
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        )
                    }
                    if (state is UiState.Success) {
                        val m = state.data.selectedMonthSummary
                        Spacer(modifier = Modifier.height(14.dp))
                        val isProfit = m.netProfit >= 0.0
                        Text(
                            text = if (isProfit) "Monthly Net Profit" else "Monthly Net Loss",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            text = Formatters.formatInr(m.netProfit),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (isProfit) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Collection Rate: ${m.collectionPercent.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "${Formatters.formatInr(m.collectedRent)} / ${Formatters.formatInr(m.expectedRent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (m.collectionPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = s.gold,
                            trackColor = Color.White.copy(alpha = 0.22f),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val hero = state.data
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = if (hero.totalOverdueAmount > 0.01) Color(0xFFEF4444).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(
                                        text = "Total Due (Overdue)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = Formatters.formatInr(hero.totalOverdueAmount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hero.totalOverdueAmount > 0.01) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(
                                        text = if (hero.nextUpcomingDueDate != null) {
                                            "Next Due • ${Formatters.displayDate(hero.nextUpcomingDueDate)}"
                                        } else {
                                            "Next Upcoming Due"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (hero.nextUpcomingDueDate != null) {
                                            Formatters.formatInr(hero.nextUpcomingDueAmount)
                                        } else {
                                            "₹0"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = s.goldContainer,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            MonthSelectorBar(
                monthKey = selectedMonth,
                onPrev = onPrevMonth,
                onNext = onNextMonth,
            )
        }

        // Quick Actions Strip
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionChip("Add Tenant", Icons.Filled.PersonAdd, MaterialTheme.colorScheme.primary, "qa_add_tenant", onQuickAddTenant)
                QuickActionChip("Add Room", Icons.Filled.AddHome, s.info, "qa_add_room", onQuickAddRoom)
                QuickActionChip("Collect Rent", Icons.Filled.Payments, s.paid, "qa_collect_rent", onQuickCollectRent)
                QuickActionChip("Add Expense", Icons.Filled.ReceiptLong, s.pending, "qa_add_expense", onQuickAddExpense)
                QuickActionChip("View Reports", Icons.Filled.Assessment, MaterialTheme.colorScheme.primary, "qa_reports", onQuickViewReports)
            }
        }

        when (state) {
            is UiState.Loading -> item { LoadingView("Loading Ram Bhavan ledger…") }
            is UiState.Error -> item {
                EmptyStateCard(
                    icon = Icons.Filled.ErrorOutline,
                    title = "Unable to load dashboard",
                    description = state.message,
                )
            }
            is UiState.Success -> {
                val d = state.data
                val m = d.selectedMonthSummary
                val isProfit = m.netProfit >= 0.0

                // Separate Dashboard Stat Cards (All 10 metrics)
                item {
                    SectionHeader(title = "Building Occupancy")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            title = "Total Tenants",
                            value = d.totalTenants.toString(),
                            subtitle = "Active residents",
                            icon = Icons.Filled.Groups,
                            accentColor = s.info,
                            accentContainer = s.infoContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Total Rooms",
                            value = d.totalRooms.toString(),
                            subtitle = "${d.maintenanceRooms} maintenance",
                            icon = Icons.Filled.MeetingRoom,
                            accentColor = MaterialTheme.colorScheme.primary,
                            accentContainer = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            title = "Occupied Rooms",
                            value = d.occupiedRooms.toString(),
                            subtitle = "Generating rent",
                            icon = Icons.Filled.CheckCircle,
                            accentColor = s.paid,
                            accentContainer = s.paidContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Vacant Rooms",
                            value = d.vacantRooms.toString(),
                            subtitle = "Ready to assign",
                            icon = Icons.Filled.AddHome,
                            accentColor = s.pending,
                            accentContainer = s.pendingContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Total Overdue & Upcoming Due Schedule (across ALL months)
                item {
                    SectionHeader(
                        title = "Due & Upcoming Schedule",
                        actionText = "Collect Rent",
                        onAction = onQuickCollectRent,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val nextDate = d.nextUpcomingDueDate
                    val nextDaysLeft = d.upcomingDues.firstOrNull()?.daysUntilDue ?: 0
                    val nextDueSubtitle = when {
                        nextDate == null -> "No upcoming rent"
                        nextDaysLeft == 0 -> "${Formatters.displayDate(nextDate)} (Today)"
                        nextDaysLeft == 1 -> "${Formatters.displayDate(nextDate)} (Tomorrow)"
                        else -> "${Formatters.displayDate(nextDate)} (in ${nextDaysLeft}d)"
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            title = "Total Overdue",
                            value = Formatters.formatInr(d.totalOverdueAmount),
                            subtitle = if (d.overdueObligationsCount > 0) {
                                "${d.overdueObligationsCount} pending month(s)"
                            } else {
                                "All dues clear"
                            },
                            icon = Icons.Filled.Warning,
                            accentColor = if (d.totalOverdueAmount > 0.01) s.overdue else s.paid,
                            accentContainer = if (d.totalOverdueAmount > 0.01) s.overdueContainer else s.paidContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Upcoming Due",
                            value = Formatters.formatInr(d.totalUpcomingAmount),
                            subtitle = nextDueSubtitle,
                            icon = Icons.Filled.CalendarMonth,
                            accentColor = if (d.totalUpcomingAmount > 0.01) s.info else s.paid,
                            accentContainer = if (d.totalUpcomingAmount > 0.01) s.infoContainer else s.paidContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (d.upcomingDues.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            d.upcomingDues.take(5).forEach { item ->
                                UpcomingDueRow(
                                    item = item,
                                    onCollect = onQuickCollectRent,
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(title = "Monthly Financial Summary")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            title = "Expected Rent",
                            value = Formatters.formatInr(m.expectedRent),
                            subtitle = Formatters.monthLabel(selectedMonth),
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = s.info,
                            accentContainer = s.infoContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Rent Collected",
                            value = Formatters.formatInr(m.collectedRent),
                            subtitle = "${m.collectionPercent.toInt()}% received",
                            icon = Icons.Filled.Payments,
                            accentColor = s.paid,
                            accentContainer = s.paidContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricStatCard(
                            title = "Outstanding Rent",
                            value = Formatters.formatInr(m.outstandingRent),
                            subtitle = if (m.outstandingRent > 0) "Pending / overdue" else "All clear",
                            icon = Icons.Filled.Warning,
                            accentColor = if (m.outstandingRent > 0) s.overdue else s.paid,
                            accentContainer = if (m.outstandingRent > 0) s.overdueContainer else s.paidContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Total Expenses",
                            value = Formatters.formatInr(m.totalExpenses),
                            subtitle = "${Formatters.monthLabel(selectedMonth)} bills",
                            icon = Icons.Filled.ReceiptLong,
                            accentColor = s.pending,
                            accentContainer = s.pendingContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MetricStatCard(
                        title = if (isProfit) "Monthly Net Profit" else "Monthly Net Loss",
                        value = Formatters.formatInr(m.netProfit),
                        subtitle = "Collected (${Formatters.formatInr(m.collectedRent)}) − Expenses (${Formatters.formatInr(m.totalExpenses)})",
                        icon = if (isProfit) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                        accentColor = if (isProfit) s.paid else s.overdue,
                        accentContainer = if (isProfit) s.paidContainer else s.overdueContainer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Income & Expense Charts
                item {
                    SingleMetricBarChart(
                        title = "Monthly Rent Income (6 Months)",
                        months = d.last6Months,
                        values = d.last6Months.map { it.collectedRent },
                        barColor = s.paid,
                    )
                }
                item {
                    SingleMetricBarChart(
                        title = "Monthly Expenses (6 Months)",
                        months = d.last6Months,
                        values = d.last6Months.map { it.totalExpenses },
                        barColor = s.overdue,
                    )
                }

                // Overdue Tenant List
                item {
                    SectionHeader(
                        title = "Overdue Tenants (${d.overdueTenants.size})",
                        actionText = "Collect Rent",
                        onAction = onQuickCollectRent,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (d.overdueTenants.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.CheckCircle,
                            title = "No overdue rent",
                            description = "All rent dues are up to date as of today.",
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            d.overdueTenants.take(5).forEach { overdue ->
                                OverdueTenantRow(
                                    summary = overdue,
                                    onCall = { ContactIntents.dialTenant(context, overdue.tenant.phoneNumber) },
                                    onWhatsApp = {
                                        val msg = Formatters.buildRentReminderMessage(
                                            overdue.tenant.fullName,
                                            overdue.overdueObligations,
                                        )
                                        ContactIntents.sendWhatsAppReminder(context, overdue.tenant.phoneNumber, msg)
                                    },
                                    onCollect = onQuickCollectRent,
                                )
                            }
                        }
                    }
                }

                // Recent Payments
                item {
                    SectionHeader(title = "Recent Payments")
                    Spacer(modifier = Modifier.height(8.dp))
                    if (d.recentPayments.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "No payments recorded yet",
                            description = "Payments you record will appear here with receipt numbers.",
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            d.recentPayments.forEach { pay ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, s.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${pay.tenantName} • Room ${pay.roomNumber}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${Formatters.monthLabel(pay.billingMonth)} • ${pay.methodEnum.label} • ${Formatters.displayDate(pay.paymentDate)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            Formatters.formatInr(pay.amountPaid),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = s.paid,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Expenses
                item {
                    SectionHeader(title = "Recent Expenses")
                    Spacer(modifier = Modifier.height(8.dp))
                    if (d.recentExpenses.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.ReceiptLong,
                            title = "No expenses recorded yet",
                            description = "Track electricity, water, repairs, and salaries here.",
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            d.recentExpenses.forEach { exp ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, s.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                exp.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${exp.category} • ${Formatters.displayDate(exp.date)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            "-${Formatters.formatInr(exp.amount)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = s.overdue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RamBhavanTheme.status.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun OverdueTenantRow(
    summary: OverdueTenantSummary,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onCollect: () -> Unit,
) {
    val s = RamBhavanTheme.status
    Card(
        modifier = Modifier.clickable(onClick = onCollect),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, s.overdue.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${summary.tenant.fullName} (Room ${summary.tenant.roomNumber})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${summary.overdueObligations.size} month(s) • ${summary.maxOverdueDays}d overdue",
                    style = MaterialTheme.typography.bodySmall,
                    color = s.overdue,
                )
            }
            Text(
                text = Formatters.formatInr(summary.totalOutstanding),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = s.overdue,
            )
            IconButton(onClick = onCall) {
                Icon(Icons.Filled.Call, contentDescription = "Call tenant", tint = s.info)
            }
            IconButton(onClick = onWhatsApp) {
                Icon(Icons.Filled.Chat, contentDescription = "WhatsApp reminder", tint = s.paid)
            }
        }
    }
}

@Composable
private fun UpcomingDueRow(
    item: UpcomingDueItem,
    onCollect: () -> Unit,
) {
    val s = RamBhavanTheme.status
    val ob = item.obligation
    val daysLabel = when (item.daysUntilDue) {
        0 -> "Due today"
        1 -> "Tomorrow"
        else -> "in ${item.daysUntilDue} days"
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCollect),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, s.info.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${ob.tenantName} • Room ${ob.roomNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${Formatters.monthLabel(ob.billingMonth)} • Due ${Formatters.displayDate(ob.dueDate)} ($daysLabel)",
                    style = MaterialTheme.typography.bodySmall,
                    color = s.info,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = Formatters.formatInr(ob.remainingAmount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
