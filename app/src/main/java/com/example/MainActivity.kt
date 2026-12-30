package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AdminRole
import com.example.auth.resolveAdminRole
import com.example.auth.signOut
import com.example.data.AdminConfig
import com.example.data.AppMode
import com.example.data.CoAdmin
import com.example.data.PaymentRecord
import com.example.data.RamBhavanRepository
import com.example.data.Room
import com.example.data.Tenant
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.NotificationsDialog
import com.example.ui.screens.RentScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RoomsScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.NotoSansBengali
import com.example.ui.theme.RamBhavanTheme
import com.example.util.PdfAndCsvExporter
import com.example.viewmodel.RamBhavanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    TENANTS("tenants", "Tenants", Icons.Filled.Groups, Icons.Outlined.Groups),
    ROOMS("rooms", "Rooms", Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom),
    RENT("rent", "Rent", Icons.Filled.Payments, Icons.Outlined.Payments),
    EXPENSES("expenses", "Expenses", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    REPORTS("reports", "Reports", Icons.Filled.Assessment, Icons.Outlined.Assessment),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RamBhavanTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var verifiedUid by remember { mutableStateOf<String?>(null) }
    var verifiedRole by remember { mutableStateOf(AdminRole.NONE) }
    var isVerifyingRole by remember { mutableStateOf(Firebase.auth.currentUser != null) }
    var authError by remember { mutableStateOf<String?>(null) }
    var verifyNonce by remember { mutableStateOf(0) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            if (user == null) {
                verifiedUid = null
                verifiedRole = AdminRole.NONE
                isVerifyingRole = false
            } else if (user.uid != verifiedUid) {
                // Only enter verifying state when the signed-in UID actually changed
                verifiedRole = AdminRole.NONE
                isVerifyingRole = true
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid, verifyNonce) {
        val user = currentUser
        if (user == null) {
            verifiedUid = null
            verifiedRole = AdminRole.NONE
            isVerifyingRole = false
            return@LaunchedEffect
        }
        if (user.uid == verifiedUid && verifiedRole != AdminRole.NONE) {
            isVerifyingRole = false
            return@LaunchedEffect
        }
        isVerifyingRole = true
        val role = resolveAdminRole(context, user)
        if (role == AdminRole.NONE) {
            val badEmail = user.email ?: "this account"
            authError = if (!user.isEmailVerified) {
                "Access denied for $badEmail: Google email is not verified."
            } else {
                "Access denied for $badEmail. Ask the owner (${AdminConfig.AUTHORIZED_EMAIL}) to add your email as a Co-Admin."
            }
            verifiedUid = null
            verifiedRole = AdminRole.NONE
            isVerifyingRole = false
            Firebase.auth.signOut()
            currentUser = null
        } else {
            authError = null
            verifiedUid = user.uid
            verifiedRole = role
            isVerifyingRole = false
        }
    }

    val user = currentUser
    if (user == null || isVerifyingRole || verifiedRole == AdminRole.NONE) {
        AuthScreen(
            onAuthSuccess = {
                authError = null
                val latest = Firebase.auth.currentUser
                currentUser = latest
                verifyNonce++
            },
            initialError = authError,
            isVerifying = user != null && isVerifyingRole,
        )
    } else {
        key(user.uid) {
            RamBhavanMainApp(
                adminUid = user.uid,
                adminEmail = user.email ?: AdminConfig.AUTHORIZED_EMAIL,
                adminDisplayName = user.displayName ?: if (verifiedRole == AdminRole.PRIMARY_OWNER) "Property Owner" else "Co-Admin",
                isPrimaryOwner = verifiedRole == AdminRole.PRIMARY_OWNER,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RamBhavanMainApp(
    adminUid: String,
    adminEmail: String,
    adminDisplayName: String,
    isPrimaryOwner: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Always initialize Firestore with R.string.firestore_database_id at the DI boundary
    val vm: RamBhavanViewModel = viewModel(
        key = adminUid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RamBhavanViewModel(
                    repository = RamBhavanRepository(db),
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    adminDisplayName = adminDisplayName,
                    isPrimaryOwner = isPrimaryOwner,
                )
            }
        },
    )

    val selectedMonth by vm.selectedMonth.collectAsStateWithLifecycle()
    val appMode by vm.appMode.collectAsStateWithLifecycle()
    val demoZeroMode by vm.demoZeroMode.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val dashboardState by vm.dashboardState.collectAsStateWithLifecycle()
    val roomsState by vm.roomsState.collectAsStateWithLifecycle()
    val tenantsState by vm.tenantsState.collectAsStateWithLifecycle()
    val obligationsState by vm.obligationsState.collectAsStateWithLifecycle()
    val paymentsState by vm.paymentsState.collectAsStateWithLifecycle()
    val expensesState by vm.expensesState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val auditLogsState by vm.auditLogsState.collectAsStateWithLifecycle()
    val settingsState by vm.settingsState.collectAsStateWithLifecycle()
    val coAdminsState by vm.coAdminsState.collectAsStateWithLifecycle()
    val categories by vm.allExpenseCategories.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    // Quick-action dialog triggers
    var triggerAddTenant by remember { mutableStateOf(false) }
    var triggerAddRoom by remember { mutableStateOf(false) }
    var triggerAddExpense by remember { mutableStateOf(false) }
    var preselectedRoomForTenant by remember { mutableStateOf<Room?>(null) }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = if (demoZeroMode) 0 else notifications.count { !it.read }
    val settings = (settingsState as? UiState.Success)?.data
    val roomsList = (roomsState as? UiState.Success)?.data ?: emptyList()
    val tenantsList = (tenantsState as? UiState.Success)?.data ?: emptyList()
    val obligationsList = (obligationsState as? UiState.Success)?.data ?: emptyList()
    val paymentsList = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val expensesList = (expensesState as? UiState.Success)?.data ?: emptyList()
    val totalLiveRecords = roomsList.size + tenantsList.size + obligationsList.size +
        paymentsList.size + expensesList.size + notifications.size
    val liveCountsSummary = "${roomsList.size} rooms, ${tenantsList.size} tenants, " +
        "${obligationsList.size} dues, ${paymentsList.size} payments, " +
        "${expensesList.size} expenses, ${notifications.size} alerts"
    val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val coAdmins = (coAdminsState as? UiState.Success)?.data ?: emptyList<CoAdmin>()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Apartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.padding(start = 10.dp)) {
                                Text(
                                    text = AdminConfig.PROPERTY_NAME,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "${AdminConfig.PROPERTY_BENGALI_NAME} • ${currentTab.label}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = NotoSansBengali),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showNotifications = true },
                            modifier = Modifier.testTag("notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge { Text(if (unreadCount > 9) "9+" else unreadCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                            }
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("settings_button"),
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Admin Settings")
                        }
                    },
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    CompactSixItemBottomBar(
                        currentTab = currentTab,
                        onSelect = { currentTab = it },
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isExpanded) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            state = dashboardState,
                            selectedMonth = selectedMonth,
                            onPrevMonth = { vm.shiftSelectedMonth(-1) },
                            onNextMonth = { vm.shiftSelectedMonth(1) },
                            onQuickAddTenant = {
                                preselectedRoomForTenant = null
                                triggerAddTenant = true
                                currentTab = AppTab.TENANTS
                            },
                            onQuickAddRoom = {
                                triggerAddRoom = true
                                currentTab = AppTab.ROOMS
                            },
                            onQuickCollectRent = { currentTab = AppTab.RENT },
                            onQuickAddExpense = {
                                triggerAddExpense = true
                                currentTab = AppTab.EXPENSES
                            },
                            onQuickViewReports = { currentTab = AppTab.REPORTS },
                            appMode = appMode,
                            isPrimaryOwner = isPrimaryOwner,
                            onSwitchToClientMode = { vm.setAppMode(AppMode.CLIENT) },
                        )

                        AppTab.TENANTS -> TenantsScreen(
                            tenantsState = tenantsState,
                            roomsState = roomsState,
                            obligationsState = obligationsState,
                            paymentsState = paymentsState,
                            preselectedRoomForAdd = preselectedRoomForTenant,
                            triggerAddDialog = triggerAddTenant,
                            onConsumeAddTrigger = {
                                triggerAddTenant = false
                                preselectedRoomForTenant = null
                            },
                            onAddTenant = { name, phone, idType, aadhaar, room, rent, dep, moveIn, dueDay, cycle, notes, arrearsMonths, arrearsPerMonth, cb ->
                                vm.addTenant(
                                    name, phone, idType, aadhaar, room, rent, dep, moveIn, dueDay, cycle, notes,
                                    arrearsMonths, arrearsPerMonth, cb,
                                )
                            },
                            onUpdateTenant = { t, name, phone, idType, aadhaar, rent, dep, moveIn, dueDay, cycle, notes, cb ->
                                vm.updateTenant(t, name, phone, idType, aadhaar, rent, dep, moveIn, dueDay, cycle, notes, cb)
                            },
                            onArchiveTenant = { t, moveOut, cb -> vm.archiveTenant(t, moveOut, cb) },
                            onDeleteTenant = { t, obIds, cb -> vm.deleteTenant(t, obIds, cb) },
                            isPrimaryOwner = isPrimaryOwner,
                        )

                        AppTab.ROOMS -> RoomsScreen(
                            roomsState = roomsState,
                            triggerAddDialog = triggerAddRoom,
                            onConsumeAddTrigger = { triggerAddRoom = false },
                            onSaveRoom = { id, num, floor, rent, status, notes, tid, tname, cb ->
                                vm.saveRoom(id, num, floor, rent, status, notes, tid, tname, cb)
                            },
                            onDeleteVacantRoom = { room, cb -> vm.deleteVacantRoom(room, cb) },
                            onAssignTenantToRoom = { room ->
                                preselectedRoomForTenant = room
                                triggerAddTenant = true
                                currentTab = AppTab.TENANTS
                            },
                            isPrimaryOwner = isPrimaryOwner,
                        )

                        AppTab.RENT -> RentScreen(
                            obligationsState = obligationsState,
                            paymentsState = paymentsState,
                            settings = settings,
                            selectedMonth = selectedMonth,
                            ownerDisplayName = adminDisplayName,
                            isPrimaryOwner = isPrimaryOwner,
                            onPrevMonth = { vm.shiftSelectedMonth(-1) },
                            onNextMonth = { vm.shiftSelectedMonth(1) },
                            onSyncLedger = { vm.syncMonthlyRentLedger() },
                            onRecordPayment = { ob, amt, date, method, ref, notes, idem, onOk ->
                                vm.recordPayment(ob, amt, date, method, ref, notes, idem, onOk)
                            },
                            onCorrectPayment = { pay, method, ref, corr, notes, cb ->
                                vm.correctPayment(pay, method, ref, corr, notes, cb)
                            },
                            onDeletePayment = { pay, cb -> vm.deletePayment(pay, cb) },
                        )

                        AppTab.EXPENSES -> ExpensesScreen(
                            expensesState = expensesState,
                            categories = categories,
                            rooms = roomsList,
                            selectedMonth = selectedMonth,
                            triggerAddDialog = triggerAddExpense,
                            onConsumeAddTrigger = { triggerAddExpense = false },
                            onPrevMonth = { vm.shiftSelectedMonth(-1) },
                            onNextMonth = { vm.shiftSelectedMonth(1) },
                            onSaveExpense = { id, title, cat, amt, date, roomNo, method, vendor, desc, uri, cb ->
                                vm.saveExpense(id, title, cat, amt, date, roomNo, method, vendor, desc, uri, cb)
                            },
                            onDeleteExpense = { exp, cb -> vm.deleteExpense(exp, cb) },
                            isPrimaryOwner = isPrimaryOwner,
                        )

                        AppTab.REPORTS -> ReportsScreen(
                            dashboardState = dashboardState,
                            obligationsState = obligationsState,
                            paymentsState = paymentsState,
                            expensesState = expensesState,
                            tenantsState = tenantsState,
                            selectedMonth = selectedMonth,
                            computePeriodSummary = { months -> vm.computePeriodSummary(months) },
                            onPrevMonth = { vm.shiftSelectedMonth(-1) },
                            onNextMonth = { vm.shiftSelectedMonth(1) },
                        )
                    }
                }
            }
        }
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            onDismiss = { showNotifications = false },
            onMarkRead = { vm.markNotificationRead(it) },
            onMarkAllRead = { vm.markAllNotificationsRead(it) },
            onClearAll = { vm.clearAllNotifications(it) },
            canClear = isPrimaryOwner,
        )
    }

    if (showSettings) {
        SettingsDialog(
            adminDisplayName = adminDisplayName,
            adminEmail = adminEmail,
            isPrimaryOwner = isPrimaryOwner,
            coAdmins = coAdmins,
            onAddCoAdmin = { email, name, cb -> vm.addCoAdmin(email, name, cb) },
            onRemoveCoAdmin = { coAdmin, cb -> vm.removeCoAdmin(coAdmin, cb) },
            settings = settings,
            auditLogs = auditLogs,
            onDismiss = { showSettings = false },
            onSaveSettings = { cycle, day, customCats, remindDays, autoRem, payAl, odAl, expAl, addr, phone, upi, cb ->
                vm.updateSettings(cycle, day, customCats, remindDays, autoRem, payAl, odAl, expAl, addr, phone, upi, cb)
            },
            onBackupExport = {
                try {
                    val tenants = (tenantsState as? UiState.Success)?.data ?: emptyList<Tenant>()
                    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList<PaymentRecord>()
                    val expenses = (expensesState as? UiState.Success)?.data ?: emptyList()
                    val rows = mutableListOf<List<String>>()
                    tenants.forEach { t ->
                        rows.add(listOf("TENANT", t.roomNumber, t.fullName, t.phoneNumber, t.monthlyRent.toString(), t.status))
                    }
                    payments.forEach { p ->
                        rows.add(listOf("PAYMENT", p.roomNumber, p.tenantName, p.paymentDate, p.amountPaid.toString(), p.receiptNumber))
                    }
                    expenses.forEach { e ->
                        rows.add(listOf("EXPENSE", e.roomNumber ?: "ALL", e.title, e.date, e.amount.toString(), e.category))
                    }
                    val file = PdfAndCsvExporter.generateCsvFile(
                        context,
                        listOf("Type", "Room", "Title/Name", "Date/Phone", "Amount", "Status/Ref"),
                        rows,
                        "ram_bhavan_backup",
                    )
                    PdfAndCsvExporter.shareFile(context, file, "text/csv", "Share Full Ledger Backup")
                } catch (e: Exception) {
                    Toast.makeText(context, "Backup export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            },
            onSignOut = {
                showSettings = false
                signOut(credentialManager, scope)
            },
            appMode = appMode,
            onSelectAppMode = { vm.setAppMode(it) },
            liveCountsSummary = liveCountsSummary,
            totalLiveRecords = totalLiveRecords,
            onResetAllData = { cb -> vm.resetAllDashboardData(cb) },
        )
    }
}

@Composable
private fun CompactSixItemBottomBar(
    currentTab: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 4.dp)
                        .testTag("nav_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = fg,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
