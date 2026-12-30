package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Room
import com.example.data.RoomOccupancyStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingView
import com.example.ui.components.RoomStatusBadge
import com.example.ui.theme.RamBhavanTheme
import com.example.util.Formatters

@Composable
fun RoomsScreen(
    roomsState: UiState<List<Room>>,
    triggerAddDialog: Boolean,
    onConsumeAddTrigger: () -> Unit,
    onSaveRoom: (String?, String, Long, Double, RoomOccupancyStatus, String?, String?, String?, (Boolean) -> Unit) -> Unit,
    onDeleteVacantRoom: (Room, (Boolean) -> Unit) -> Unit,
    onAssignTenantToRoom: (Room) -> Unit,
    isPrimaryOwner: Boolean = false,
) {
    var selectedFilter by remember { mutableStateOf<RoomOccupancyStatus?>(null) }
    var editingRoom by remember { mutableStateOf<Room?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var roomToDelete by remember { mutableStateOf<Room?>(null) }

    if (triggerAddDialog && !showForm) {
        editingRoom = null
        showForm = true
        onConsumeAddTrigger()
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoom = null
                    showForm = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_room_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Room")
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All") },
                )
                RoomOccupancyStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedFilter == st,
                        onClick = { selectedFilter = st },
                        label = { Text(st.label) },
                    )
                }
            }

            when (roomsState) {
                is UiState.Loading -> LoadingView("Loading rooms…")
                is UiState.Error -> EmptyStateCard(Icons.Filled.ErrorOutline, "Error loading rooms", roomsState.message)
                is UiState.Success -> {
                    val rooms = roomsState.data
                    val filtered = if (selectedFilter == null) rooms else rooms.filter { it.statusEnum == selectedFilter }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.MeetingRoom,
                            title = "No rooms found",
                            description = "Tap + to add a room in RAM BHAVAN.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { room ->
                                RoomCard(
                                    room = room,
                                    canDelete = isPrimaryOwner,
                                    onEdit = {
                                        editingRoom = room
                                        showForm = true
                                    },
                                    onDelete = { roomToDelete = room },
                                    onAssignTenant = { onAssignTenantToRoom(room) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        val existingNumbers = ((roomsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.id != editingRoom?.id }
            .map { it.roomNumber.trim().lowercase() }
            .toSet()

        RoomFormDialog(
            room = editingRoom,
            existingRoomNumbers = existingNumbers,
            onDismiss = { showForm = false },
            onSave = { number, floor, rent, status, notes ->
                onSaveRoom(
                    editingRoom?.id,
                    number,
                    floor,
                    rent,
                    status,
                    notes,
                    editingRoom?.currentTenantId,
                    editingRoom?.currentTenantName,
                ) { ok -> if (ok) showForm = false }
            },
        )
    }

    roomToDelete?.let { room ->
        AlertDialog(
            onDismissRequest = { roomToDelete = null },
            title = { Text("Delete Room ${room.roomNumber}?") },
            text = { Text("This vacant room will be removed permanently. Occupied rooms cannot be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVacantRoom(room) { roomToDelete = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RamBhavanTheme.status.overdue),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { roomToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RoomCard(
    room: Room,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAssignTenant: () -> Unit,
) {
    val s = RamBhavanTheme.status
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, s.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Room ${room.roomNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Floor ${room.floor} • ${Formatters.formatInr(room.monthlyRent)}/mo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RoomStatusBadge(room.statusEnum)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (room.statusEnum == RoomOccupancyStatus.OCCUPIED && !room.currentTenantName.isNullOrBlank()) {
                    Text(
                        text = "Tenant: ${room.currentTenantName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = s.paid,
                    )
                } else if (room.statusEnum == RoomOccupancyStatus.VACANT) {
                    OutlinedButton(onClick = onAssignTenant, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Assign Tenant")
                    }
                } else {
                    Text(
                        text = room.notes?.takeIf { it.isNotBlank() } ?: "Under maintenance",
                        style = MaterialTheme.typography.bodySmall,
                        color = s.pending,
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit room", tint = MaterialTheme.colorScheme.primary)
                    }
                    if (canDelete && room.statusEnum != RoomOccupancyStatus.OCCUPIED) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete room", tint = s.overdue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomFormDialog(
    room: Room?,
    existingRoomNumbers: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String, Long, Double, RoomOccupancyStatus, String?) -> Unit,
) {
    var roomNumber by remember { mutableStateOf(room?.roomNumber ?: "") }
    var floor by remember { mutableStateOf((room?.floor ?: 1L).toString()) }
    var monthlyRent by remember { mutableStateOf(if (room != null && room.monthlyRent > 0) room.monthlyRent.toLong().toString() else "") }
    var status by remember { mutableStateOf(room?.statusEnum ?: RoomOccupancyStatus.VACANT) }
    var notes by remember { mutableStateOf(room?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val isOccupied = room?.statusEnum == RoomOccupancyStatus.OCCUPIED && !room.currentTenantId.isNullOrBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (room == null) "Add Room" else "Edit Room ${room.roomNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = roomNumber,
                    onValueChange = { roomNumber = it },
                    label = { Text("Room Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("room_number_input"),
                )
                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Floor (0 = Ground) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = monthlyRent,
                    onValueChange = { monthlyRent = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Monthly Rent (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("room_rent_input"),
                )
                if (!isOccupied) {
                    Text("Occupancy Status", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(RoomOccupancyStatus.VACANT, RoomOccupancyStatus.MAINTENANCE).forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) },
                            )
                        }
                    }
                } else {
                    Text(
                        "Occupied by ${room?.currentTenantName}. Archive tenant to vacate room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RamBhavanTheme.status.paid,
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = RamBhavanTheme.status.overdue)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = roomNumber.trim()
                    val floorNum = floor.toLongOrNull()
                    val rentNum = monthlyRent.toDoubleOrNull()
                    when {
                        clean.isEmpty() -> error = "Room number is required."
                        clean.lowercase() in existingRoomNumbers -> error = "Room $clean already exists."
                        floorNum == null -> error = "Enter a valid floor number."
                        rentNum == null || rentNum < 0 -> error = "Enter a valid monthly rent."
                        else -> onSave(clean, floorNum, rentNum, if (isOccupied) RoomOccupancyStatus.OCCUPIED else status, notes.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("save_room_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
