package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Expense
import com.example.data.PaymentMethod
import com.example.data.Room
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingView
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.RamBhavanTheme
import com.example.util.Formatters

@Composable
fun ExpensesScreen(
    expensesState: UiState<List<Expense>>,
    categories: List<String>,
    rooms: List<Room>,
    selectedMonth: String,
    triggerAddDialog: Boolean,
    onConsumeAddTrigger: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveExpense: (String?, String, String, Double, String, String?, PaymentMethod, String?, String?, String?, (Boolean) -> Unit) -> Unit,
    onDeleteExpense: (Expense, (Boolean) -> Unit) -> Unit,
    isPrimaryOwner: Boolean = false,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }

    if (triggerAddDialog && !showForm) {
        editingExpense = null
        showForm = true
        onConsumeAddTrigger()
    }

    val s = RamBhavanTheme.status

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExpense = null
                    showForm = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_expense_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Expense")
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
            Spacer(modifier = Modifier.height(10.dp))
            MonthSelectorBar(selectedMonth, onPrevMonth, onNextMonth)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search title, vendor, or description…") },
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
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") },
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                    )
                }
            }

            when (expensesState) {
                is UiState.Loading -> LoadingView("Loading expenses…")
                is UiState.Error -> EmptyStateCard(Icons.Filled.ErrorOutline, "Error loading expenses", expensesState.message)
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = expensesState.data.filter { e ->
                        val matchesM = e.monthKey == selectedMonth
                        val matchesC = selectedCategory == null || e.category == selectedCategory
                        val matchesQ = q.isEmpty() ||
                            e.title.lowercase().contains(q) ||
                            (e.vendorName?.lowercase()?.contains(q) == true) ||
                            (e.description?.lowercase()?.contains(q) == true)
                        matchesM && matchesC && matchesQ
                    }
                    val total = filtered.sumOf { it.amount }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = s.overdueContainer),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Total (${filtered.size} items)",
                                style = MaterialTheme.typography.titleSmall,
                                color = s.onOverdueContainer,
                            )
                            Text(
                                Formatters.formatInr(total),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = s.overdue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.ReceiptLong,
                            title = "No expenses for ${Formatters.monthLabel(selectedMonth)}",
                            description = "Tap + to record electricity, water, repair, or salary expenses.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { expense ->
                                ExpenseCard(
                                    expense = expense,
                                    canDelete = isPrimaryOwner,
                                    onEdit = {
                                        editingExpense = expense
                                        showForm = true
                                    },
                                    onDelete = { deletingExpense = expense },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ExpenseFormDialog(
            expense = editingExpense,
            categories = categories,
            rooms = rooms,
            onDismiss = { showForm = false },
            onSave = { title, cat, amount, date, roomNo, method, vendor, desc, receipt ->
                onSaveExpense(editingExpense?.id, title, cat, amount, date, roomNo, method, vendor, desc, receipt) { ok ->
                    if (ok) showForm = false
                }
            },
        )
    }

    deletingExpense?.let { exp ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("Delete Expense?") },
            text = { Text("Delete '${exp.title}' (${Formatters.formatInr(exp.amount)})? This action is recorded in the audit log.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteExpense(exp) { deletingExpense = null } },
                    colors = ButtonDefaults.buttonColors(containerColor = s.overdue),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ExpenseCard(
    expense: Expense,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = RamBhavanTheme.status
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, s.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(expense.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusBadge(expense.category, s.pendingContainer, s.onPendingContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${Formatters.displayDate(expense.date)} • ${expense.methodEnum.label}" +
                            (expense.roomNumber?.takeIf { it.isNotBlank() }?.let { " • Room $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!expense.vendorName.isNullOrBlank()) {
                        Text("Vendor: ${expense.vendorName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!expense.description.isNullOrBlank()) {
                        Text(expense.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "-${Formatters.formatInr(expense.amount)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = s.overdue,
                    )
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit expense", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (canDelete) {
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete expense", tint = s.overdue)
                            }
                        }
                    }
                }
            }
            if (!expense.receiptUri.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                AsyncImage(
                    model = Uri.parse(expense.receiptUri),
                    contentDescription = "Attached expense bill",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseFormDialog(
    expense: Expense?,
    categories: List<String>,
    rooms: List<Room>,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String?, PaymentMethod, String?, String?, String?) -> Unit,
) {
    var title by remember { mutableStateOf(expense?.title ?: "") }
    var category by remember { mutableStateOf(expense?.category ?: categories.firstOrNull() ?: "Electricity Bill") }
    var amount by remember { mutableStateOf(if (expense != null) expense.amount.toLong().toString() else "") }
    var date by remember { mutableStateOf(expense?.date ?: Formatters.todayIso()) }
    var roomNumber by remember { mutableStateOf(expense?.roomNumber ?: "") }
    var method by remember { mutableStateOf(expense?.methodEnum ?: PaymentMethod.UPI) }
    var vendor by remember { mutableStateOf(expense?.vendorName ?: "") }
    var description by remember { mutableStateOf(expense?.description ?: "") }
    var receiptUri by remember { mutableStateOf(expense?.receiptUri ?: "") }
    var catExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            receiptUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (expense == null) "Add Expense" else "Edit Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("Expense Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("expense_title_input"))
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = it }) {
                    OutlinedTextField(
                        value = roomNumber.ifBlank { "Entire Building (Optional)" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Room Number (Optional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roomExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                        DropdownMenuItem(text = { Text("Entire Building") }, onClick = { roomNumber = ""; roomExpanded = false })
                        rooms.forEach { r ->
                            DropdownMenuItem(text = { Text("Room ${r.roomNumber}") }, onClick = { roomNumber = r.roomNumber; roomExpanded = false })
                        }
                    }
                }

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.label) })
                    }
                }
                OutlinedTextField(vendor, { vendor = it }, label = { Text("Vendor Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (receiptUri.isBlank()) "Attach Bill / Receipt Photo" else "Receipt Attached (Change)")
                }

                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.overdue) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull()
                    when {
                        title.trim().isEmpty() -> error = "Expense title is required."
                        amt == null || amt <= 0 -> error = "Enter a valid positive amount."
                        !Formatters.isValidIsoDate(date) -> error = "Use YYYY-MM-DD format."
                        else -> onSave(title, category, amt, date, roomNumber.ifBlank { null }, method, vendor.ifBlank { null }, description.ifBlank { null }, receiptUri.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("save_expense_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
