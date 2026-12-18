package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.model.CodSettlement
import com.example.model.DeliveryPartner
import com.example.model.DeliveryPartnerRequest
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.RiderOtpDispatchInfo
import com.example.model.WarehouseHub
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminWarehousesScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    warehousesState: UiState<List<WarehouseHub>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveWarehouse: (WarehouseHub, () -> Unit) -> Unit,
    onDeleteWarehouse: (WarehouseHub) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee
    var editingHub by remember { mutableStateOf<WarehouseHub?>(null) }
    var showHubDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Warehouse Pickup Hubs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Shared with Active Delivery Riders for Pickup",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_warehouses_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (hasAccess) {
                        IconButton(
                            onClick = {
                                editingHub = null
                                showHubDialog = true
                            },
                            modifier = Modifier.testTag("admin_add_warehouse_top")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Warehouse")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Warehouse hub configuration is visible only to CEO $FOUNDER_NAME, authorized staff, and active Trivokart delivery riders.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val hubs = (warehousesState as? UiState.Success)?.data ?: emptyList()

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenGuideBanner(
                    title = "How to Use Pickup Warehouses",
                    steps = listOf(
                        "Add your Trivokart godowns/pickup shops with exact address, manager phone, opening hours & optional Google Maps query.",
                        "Every Active warehouse automatically shows inside the Delivery Partner App so riders can tap Google Maps and drive straight to pickup.",
                        "When assigning an order to a rider, pick any saved warehouse in 1 tap instead of typing the address every time."
                    ),
                    testTag = "admin_warehouses_guide"
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminMetricTile("Total Hubs", hubs.size.toString(), Modifier.weight(1f))
                    AdminMetricTile("Active for Riders", hubs.count { it.active }.toString(), Modifier.weight(1f), highlightSuccess = true)
                    AdminMetricTile("Primary Hub", hubs.firstOrNull { it.primary }?.city?.ifBlank { "Set" } ?: "None", Modifier.weight(1f))
                }
            }

            item {
                Button(
                    onClick = {
                        editingHub = null
                        showHubDialog = true
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_add_warehouse_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add New Pickup Warehouse Address")
                }
            }

            when (warehousesState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(warehousesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (hubs.isEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Text("No Warehouses Configured Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Add your main dispatch warehouse or local store address so random bikers and fleet riders know exactly where to pick up products.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(hubs, key = { it.id }) { hub ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth().testTag("admin_warehouse_card_${hub.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(hub.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                if (hub.primary) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = MintContainer) {
                                                        Text(
                                                            text = "PRIMARY",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MintSuccess,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = hub.formattedAddress(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (hub.managerName.isNotBlank() || hub.phone.isNotBlank()) {
                                                Text(
                                                    text = "Manager: ${hub.managerName.ifBlank { "Staff" }} • ${hub.phone}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (hub.openingHours.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(hub.openingHours, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                        Switch(
                                            checked = hub.active,
                                            onCheckedChange = { checked ->
                                                onSaveWarehouse(hub.copy(active = checked)) {}
                                            },
                                            enabled = !isBusy
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val q = Uri.encode(hub.resolvedMapQuery())
                                                val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q"))
                                                try {
                                                    context.startActivity(geoIntent)
                                                } catch (_: ActivityNotFoundException) {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q"))
                                                        )
                                                    } catch (_: ActivityNotFoundException) {
                                                        onShowStatus("No map app installed.")
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open Map", style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (hub.phone.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(hub.phone)}")))
                                                    } catch (_: ActivityNotFoundException) {
                                                        copyTextToClipboard(context, "Warehouse Phone", hub.phone)
                                                        onShowStatus("Copied ${hub.phone}")
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Call, contentDescription = "Call ${hub.name}", tint = MintSuccess)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                editingHub = hub
                                                showHubDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${hub.name}", modifier = Modifier.size(18.dp))
                                        }
                                        if (isFounder) {
                                            IconButton(onClick = { onDeleteWarehouse(hub) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete ${hub.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHubDialog) {
        AddOrEditWarehouseDialog(
            initial = editingHub,
            isBusy = isBusy,
            onDismiss = { showHubDialog = false },
            onSave = { hub ->
                onSaveWarehouse(hub) {
                    showHubDialog = false
                }
            }
        )
    }
}

@Composable
private fun AddOrEditWarehouseDialog(
    initial: WarehouseHub?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (WarehouseHub) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var managerName by remember(initial) { mutableStateOf(initial?.managerName ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var addressLine by remember(initial) { mutableStateOf(initial?.addressLine ?: "") }
    var city by remember(initial) { mutableStateOf(initial?.city ?: "") }
    var state by remember(initial) { mutableStateOf(initial?.state ?: "") }
    var pincode by remember(initial) { mutableStateOf(initial?.pincode ?: "") }
    var mapQuery by remember(initial) { mutableStateOf(initial?.mapQuery ?: "") }
    var openingHours by remember(initial) { mutableStateOf(initial?.openingHours ?: "9 AM - 9 PM") }
    var primary by remember(initial) { mutableStateOf(initial?.primary ?: false) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }

    val valid = name.trim().length >= 2 && addressLine.trim().length >= 5 && city.trim().length >= 2 && pincode.trim().length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Warehouse Pickup Hub" else "Edit Warehouse Hub") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Warehouse / Hub Name *") },
                    placeholder = { Text("e.g. Trivokart Central Godown") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("warehouse_form_name")
                )
                OutlinedTextField(
                    value = addressLine,
                    onValueChange = { addressLine = it.take(220) },
                    label = { Text("Full Street / Building Address *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("warehouse_form_address")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(80) },
                        label = { Text("City *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("warehouse_form_city")
                    )
                    OutlinedTextField(
                        value = pincode,
                        onValueChange = { pincode = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Pincode *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("warehouse_form_pincode")
                    )
                }
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it.take(60) },
                    label = { Text("State") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = managerName,
                        onValueChange = { managerName = it.take(80) },
                        label = { Text("Manager Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(20) },
                        label = { Text("Hub Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = openingHours,
                    onValueChange = { openingHours = it.take(60) },
                    label = { Text("Pickup Hours") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mapQuery,
                    onValueChange = { mapQuery = it.take(200) },
                    label = { Text("Google Maps Pin / Landmark (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = primary, onCheckedChange = { primary = it })
                    Text("Mark as Primary Dispatch Hub", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Visible to Delivery Riders", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        WarehouseHub(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            managerName = managerName.trim(),
                            phone = phone.trim(),
                            addressLine = addressLine.trim(),
                            city = city.trim(),
                            state = state.trim(),
                            pincode = pincode.trim(),
                            mapQuery = mapQuery.trim(),
                            openingHours = openingHours.trim(),
                            primary = primary,
                            active = active
                        )
                    )
                },
                enabled = !isBusy && valid,
                modifier = Modifier.testTag("warehouse_form_save")
            ) {
                Text("Save Warehouse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminRidersDirectoryScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    ordersState: UiState<List<Order>>,
    ridersState: UiState<List<DeliveryPartner>>,
    riderRequestsState: UiState<List<DeliveryPartnerRequest>>,
    activationOtps: Map<String, String>,
    codSettlementsState: UiState<List<CodSettlement>>,
    lastGeneratedRiderOtp: RiderOtpDispatchInfo?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenDeliveryApp: () -> Unit,
    onApproveRequest: (DeliveryPartnerRequest) -> Unit,
    onRejectRequest: (DeliveryPartnerRequest, String) -> Unit,
    onIssueDirectRiderInvite: (String, String, String, String, String) -> Unit,
    onToggleRiderActive: (DeliveryPartner) -> Unit,
    onUpdateRiderCodLimit: (DeliveryPartner, Double) -> Unit,
    onDeleteRider: (DeliveryPartner) -> Unit,
    onVerifyCodSettlement: (CodSettlement, Boolean, String) -> Unit,
    onDismissGeneratedRiderOtp: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val hasAccess = isFounder || isAuthorizedEmployee
    var showInviteDialog by remember { mutableStateOf(false) }
    var rejectTarget by remember { mutableStateOf<DeliveryPartnerRequest?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Delivery Riders & Biker Onboarding", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Private • Rider KYC, 6-Digit OTP & COD Safety",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_riders_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Delivery rider KYC, OTP generation, and COD cash settlement controls are restricted to CEO $FOUNDER_NAME and active employees.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val riders = (ridersState as? UiState.Success)?.data ?: emptyList()
        val requests = (riderRequestsState as? UiState.Success)?.data ?: emptyList()
        val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
        val settlements = (codSettlementsState as? UiState.Success)?.data ?: emptyList()
        val unsettledCodByRider = remember(orders) {
            orders.filter {
                it.assignedRiderEmail.isNotBlank() &&
                    it.paymentMethod == PaymentMethod.COD.name &&
                    it.status == OrderStatus.DELIVERED.name &&
                    !it.codSettledToCompany
            }.groupBy { it.assignedRiderEmail.trim().lowercase() }
                .mapValues { (_, list) -> list.sumOf { it.totalInr } }
        }
        val openRequests = remember(requests) {
            requests.filter { it.status == "PENDING" || it.status == "APPROVED_OTP_SENT" }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenGuideBanner(
                    title = "How Random Bikers Easily Join & Work Outside CEO Vault",
                    steps = listOf(
                        "Step 1 (Biker Side): Any random biker opens Trivokart Delivery (or switches portal at login), signs in with Google Email, enters Phone + Live Face Selfie, and submits.",
                        "Step 2 (CEO / Employee): Approve their KYC request here (or tap 'Generate 6-Digit Invite OTP') -> SMS the 6-digit OTP to the biker's phone.",
                        "Step 3 (Biker Ready): Biker types the 6-digit OTP -> Account activates immediately! All pickup hubs, Google Maps routes, customer SMS OTP, Slide to Deliver & COD Cash Limit work completely outside CEO Vault."
                    ),
                    initiallyExpanded = true,
                    testTag = "admin_riders_guide"
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminMetricTile("Active Riders", riders.count { it.active }.toString(), Modifier.weight(1f), highlightSuccess = true)
                    AdminMetricTile("Online Now", riders.count { it.active && it.online }.toString(), Modifier.weight(1f))
                    AdminMetricTile("OTP Requests", openRequests.size.toString(), Modifier.weight(1f))
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showInviteDialog = true },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("admin_riders_invite_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate Rider OTP", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onOpenDeliveryApp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("admin_riders_open_app_button")
                    ) {
                        Icon(Icons.Rounded.DirectionsBike, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Rider App", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (openRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "New Biker Applications & Face KYC (${openRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(openRequests, key = { "req_${it.email}" }) { req ->
                    StaffRiderOtpRequestCard(
                        req = req,
                        generatedOtp = activationOtps[req.email.trim().lowercase()].orEmpty(),
                        isBusy = isBusy,
                        onApprove = { onApproveRequest(req) },
                        onReject = { rejectTarget = req },
                        onShowStatus = onShowStatus
                    )
                }
            }

            item {
                CodSettlementVerificationCard(
                    settlements = settlements,
                    unsettledCodByRider = unsettledCodByRider,
                    riders = riders,
                    isBusy = isBusy,
                    onVerify = onVerifyCodSettlement
                )
            }

            item {
                Text(
                    text = "Trivokart Delivery Fleet (${riders.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (riders.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No riders active yet. Generate an OTP invite above or ask bikers to apply from Trivokart Delivery.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(riders, key = { it.email }) { rider ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        FleetRiderKycRow(
                            rider = rider,
                            unsettledCodInr = unsettledCodByRider[rider.email.trim().lowercase()] ?: 0.0,
                            isBusy = isBusy,
                            canDelete = isFounder,
                            onToggleActive = { onToggleRiderActive(rider) },
                            onUpdateCodLimit = { cap -> onUpdateRiderCodLimit(rider, cap) },
                            onDelete = { onDeleteRider(rider) },
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        RiderDirectoryInviteOtpDialog(
            isBusy = isBusy,
            onDismiss = { showInviteDialog = false },
            onIssue = { name, email, phone, vehicle, city ->
                onIssueDirectRiderInvite(name, email, phone, vehicle, city)
                showInviteDialog = false
            }
        )
    }

    val rejectReq = rejectTarget
    if (rejectReq != null) {
        var reason by remember(rejectReq.email) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Decline Biker Application") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Decline ${rejectReq.name} (${rejectReq.email})?", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectRequest(rejectReq, reason)
                        rejectTarget = null
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Decline") }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (lastGeneratedRiderOtp != null) {
        GeneratedRiderOtpSmsDialog(
            info = lastGeneratedRiderOtp,
            onDismiss = onDismissGeneratedRiderOtp,
            onShowStatus = onShowStatus
        )
    }
}

@Composable
private fun RiderDirectoryInviteOtpDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onIssue: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf("Bike") }
    var city by remember { mutableStateOf("") }

    val cleanEmail = email.trim().lowercase()
    val emailValid = cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))
    val phoneValid = phone.trim().length >= 8 && phone.count { it.isDigit() } >= 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate 6-Digit Rider Invite OTP") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Rider Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Rider Gmail ID *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("10-Digit Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vehicle,
                    onValueChange = { vehicle = it.take(60) },
                    label = { Text("Vehicle (Bike / Scooter / EV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it.take(80) },
                    label = { Text("Delivery City / Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onIssue(
                        name.trim(),
                        cleanEmail,
                        phone.trim(),
                        vehicle.trim().ifBlank { "Bike" },
                        city.trim().ifBlank { "Local Hub" }
                    )
                },
                enabled = !isBusy && name.trim().length >= 2 && emailValid && phoneValid
            ) {
                Text("Generate 6-Digit OTP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
