package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.model.CodPaymentMode
import com.example.model.CodSettlement
import com.example.model.DeliveryPartner
import com.example.model.DeliveryPartnerRequest
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.RiderOtpDispatchInfo
import com.example.model.SalaryPayout
import com.example.model.StaffEmployee
import com.example.model.StaffRole
import com.example.model.StorePaymentSettings
import com.example.model.WarehouseHub
import com.example.ui.components.RiderFaceAvatar
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDeskScreen(
    staffProfile: StaffEmployee?,
    isFounder: Boolean,
    currentUserEmail: String,
    ordersState: UiState<List<Order>>,
    ridersState: UiState<List<DeliveryPartner>>,
    riderRequestsState: UiState<List<DeliveryPartnerRequest>>,
    activationOtps: Map<String, String>,
    codSettlementsState: UiState<List<CodSettlement>>,
    mySalaryPayoutsState: UiState<List<SalaryPayout>> = UiState.Loading,
    lastGeneratedRiderOtp: RiderOtpDispatchInfo? = null,
    warehouses: List<WarehouseHub> = emptyList(),
    isBusy: Boolean,
    onBack: () -> Unit,
    onApproveRiderRequest: (DeliveryPartnerRequest) -> Unit,
    onRejectRiderRequest: (DeliveryPartnerRequest, String) -> Unit,
    onIssueDirectRiderInvite: (String, String, String, String, String) -> Unit,
    onToggleRiderActive: (DeliveryPartner) -> Unit,
    onUpdateRiderCodLimit: (DeliveryPartner, Double) -> Unit,
    onAssignOwnRider: (Order, DeliveryPartner, String, String) -> Unit,
    onVerifyCodSettlement: (CodSettlement, Boolean, String) -> Unit,
    onConfirmSalaryReceipt: (SalaryPayout) -> Unit = {},
    onDismissGeneratedRiderOtp: () -> Unit = {},
    onOpenCustomersPage: () -> Unit = {},
    onOpenCustomerPaymentsPage: () -> Unit = {},
    onOpenEmployeesDirectory: () -> Unit = {},
    onOpenSuppliersPage: () -> Unit = {},
    onOpenWarehousesPage: () -> Unit = {},
    onOpenRidersPage: () -> Unit = {},
    onOpenAppGuide: () -> Unit = {},
    onShowStatus: (String) -> Unit
) {
    val canAccess = isFounder || (staffProfile != null && staffProfile.active)
    var selectedTab by remember { mutableIntStateOf(0) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var rejectTarget by remember { mutableStateOf<DeliveryPartnerRequest?>(null) }
    var assignTargetOrder by remember { mutableStateOf<Order?>(null) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Employee Operations Desk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isFounder) {
                                "CEO Preview • $FOUNDER_NAME"
                            } else if (staffProfile != null) {
                                "${staffProfile.name} • ${StaffRole.fromRaw(staffProfile.role).label}"
                            } else {
                                "Company Team Portal"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("employee_desk_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!canAccess) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(44.dp))
                        Text("Authorized Employee Access Only", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Your Google email ($currentUserEmail) is not currently active in Trivokart staff permissions. Only CEO $FOUNDER_NAME can authorize employees.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val pendingOtpCount = requests.count { it.status == "PENDING" || it.status == "APPROVED_OTP_SENT" }
            val pendingCodCount = settlements.count { it.status == "PENDING_VERIFY" }
            val salaryList = (mySalaryPayoutsState as? UiState.Success)?.data ?: emptyList()

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Rider OTP ($pendingOtpCount)", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.DirectionsBike, contentDescription = null) },
                    modifier = Modifier.testTag("employee_tab_riders")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("COD Cash ($pendingCodCount)", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
                    modifier = Modifier.testTag("employee_tab_cod")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Dispatch", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.LocalShipping, contentDescription = null) },
                    modifier = Modifier.testTag("employee_tab_dispatch")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("My Salary (${salaryList.size})", maxLines = 1) },
                    icon = { Icon(Icons.Rounded.Payments, contentDescription = null) },
                    modifier = Modifier.testTag("employee_tab_salary")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MintContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MintSuccess)
                                    Text(
                                        text = "Authorized Staff Scope: Verify Rider Face KYC, issue 6-digit pre-login OTPs, assign riders, verify COD cash deposits, and open separate management pages. CEO Vault & pricing stay CEO-only.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        item {
                            EmployeeSeparatePagesCard(
                                onOpenCustomersPage = onOpenCustomersPage,
                                onOpenCustomerPaymentsPage = onOpenCustomerPaymentsPage,
                                onOpenEmployeesDirectory = onOpenEmployeesDirectory,
                                onOpenSuppliersPage = onOpenSuppliersPage,
                                onOpenWarehousesPage = onOpenWarehousesPage,
                                onOpenRidersPage = onOpenRidersPage,
                                onOpenAppGuide = onOpenAppGuide
                            )
                        }

                        item {
                            Button(
                                onClick = { showInviteDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("employee_invite_rider_button")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate 6-Digit Invite OTP for New Rider")
                            }
                        }

                        val openReqs = requests.filter { it.status == "PENDING" || it.status == "APPROVED_OTP_SENT" }
                        if (openReqs.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Rider Onboarding & Face KYC (${openReqs.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(openReqs, key = { it.email }) { req ->
                                StaffRiderOtpRequestCard(
                                    req = req,
                                    generatedOtp = activationOtps[req.email.trim().lowercase()].orEmpty(),
                                    isBusy = isBusy,
                                    onApprove = { onApproveRiderRequest(req) },
                                    onReject = { rejectTarget = req },
                                    onShowStatus = onShowStatus
                                )
                            }
                        }

                        item {
                            Text(
                                text = "Active Fleet Riders & COD Exposure (${riders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (riders.isEmpty()) {
                            item {
                                Card(shape = RoundedCornerShape(18.dp)) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                                        Text(
                                            text = "No riders onboarded yet. Generate an Invite OTP or approve a rider request above.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(riders, key = { it.email }) { rider ->
                                val unsettled = unsettledCodByRider[rider.email.trim().lowercase()] ?: 0.0
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    FleetRiderKycRow(
                                        rider = rider,
                                        unsettledCodInr = unsettled,
                                        isBusy = isBusy,
                                        canDelete = false,
                                        onToggleActive = { onToggleRiderActive(rider) },
                                        onUpdateCodLimit = { newCap -> onUpdateRiderCodLimit(rider, newCap) },
                                        onDelete = {},
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            CodSettlementVerificationCard(
                                settlements = settlements,
                                unsettledCodByRider = unsettledCodByRider,
                                riders = riders,
                                isBusy = isBusy,
                                onVerify = onVerifyCodSettlement
                            )
                        }
                    }
                }

                2 -> {
                    val dispatchableOrders = orders.filter {
                        val s = OrderStatus.fromRaw(it.status)
                        s == OrderStatus.PLACED || s == OrderStatus.PACKING || s == OrderStatus.SHIPPED
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            EmployeeSeparatePagesCard(
                                onOpenCustomersPage = onOpenCustomersPage,
                                onOpenCustomerPaymentsPage = onOpenCustomerPaymentsPage,
                                onOpenEmployeesDirectory = onOpenEmployeesDirectory,
                                onOpenSuppliersPage = onOpenSuppliersPage,
                                onOpenWarehousesPage = onOpenWarehousesPage,
                                onOpenRidersPage = onOpenRidersPage,
                                onOpenAppGuide = onOpenAppGuide
                            )
                        }
                        item {
                            Text(
                                text = "Assign Own-Fleet Delivery Riders (${dispatchableOrders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (dispatchableOrders.isEmpty()) {
                            item {
                                Card(shape = RoundedCornerShape(18.dp)) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("No open orders pending rider dispatch.", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        } else {
                            items(dispatchableOrders, key = { it.id }) { order ->
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "#${order.id.takeLast(6).uppercase()} • ${order.customerName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = formatInr(order.totalInr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "${order.customerPhone} • ${order.shippingAddress}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Payment: ${order.paymentMethod} (${order.paymentStatus}) • Status: ${OrderStatus.fromRaw(order.status).label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (order.assignedRiderName.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                RiderFaceAvatar(
                                                    faceBase64 = order.assignedRiderFaceBase64,
                                                    riderName = order.assignedRiderName,
                                                    sizeDp = 34
                                                )
                                                Text(
                                                    text = "Assigned: ${order.assignedRiderName} (${order.assignedRiderPhone})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MintSuccess,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = { assignTargetOrder = order },
                                            enabled = !isBusy && riders.any { it.active },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("employee_assign_rider_${order.id}")
                                        ) {
                                            Icon(Icons.Rounded.DirectionsBike, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (order.assignedRiderName.isNotBlank()) "Reassign Own-Fleet Rider"
                                                else "Assign Own-Fleet Rider"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    EmployeeSalaryHistoryTab(
                        staffProfile = staffProfile,
                        salaryPayoutsState = mySalaryPayoutsState,
                        isBusy = isBusy,
                        onConfirmSalaryReceipt = onConfirmSalaryReceipt,
                        onShowStatus = onShowStatus
                    )
                }
            }
        }
    }

    if (showInviteDialog) {
        StaffInviteOtpDialog(
            isBusy = isBusy,
            onDismiss = { showInviteDialog = false },
            onIssueOtpInvite = { name, email, phone, vehicle, city ->
                onIssueDirectRiderInvite(name, email, phone, vehicle, city)
                showInviteDialog = false
            }
        )
    }

    val targetReject = rejectTarget
    if (targetReject != null) {
        var reason by remember(targetReject.email) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Decline Rider Request") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Decline ${targetReject.name} (${targetReject.email})?", style = MaterialTheme.typography.bodySmall)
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
                        onRejectRiderRequest(targetReject, reason)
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

    val orderForRider = assignTargetOrder
    if (orderForRider != null) {
        EmployeeAssignRiderDialog(
            order = orderForRider,
            riders = riders.filter { it.active },
            warehouses = warehouses,
            unsettledCodByRider = unsettledCodByRider,
            isBusy = isBusy,
            onDismiss = { assignTargetOrder = null },
            onAssign = { rider, eta, pickupHub ->
                onAssignOwnRider(orderForRider, rider, eta, pickupHub)
                assignTargetOrder = null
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
fun StaffRiderOtpRequestCard(
    req: DeliveryPartnerRequest,
    generatedOtp: String,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val isOtpIssued = req.status == "APPROVED_OTP_SENT"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isOtpIssued) MintContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth().testTag("staff_rider_req_${req.email}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RiderFaceAvatar(
                    faceBase64 = req.facePhotoBase64,
                    riderName = req.name,
                    sizeDp = 56
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = req.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (isOtpIssued) "OTP READY" else "KYC REVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOtpIssued) MintSuccess else MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(text = "${req.email} • ${req.phone}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = buildString {
                            append("${req.vehicle} • ${req.city}")
                            if (req.idProofLast4.isNotBlank()) append(" • ID ****${req.idProofLast4}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (req.emergencyPhone.isNotBlank()) {
                        Text(
                            text = "Family Contact: ${req.emergencyPhone}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (req.facePhotoBase64.length < 50) {
                Text(
                    text = "Note: Rider must capture Live Face Selfie when entering OTP.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberOnContainer
                )
            }

            if (isOtpIssued) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "6-Digit OTP: ${generatedOtp.ifBlank { "Issued" }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MintSuccess
                    )
                    if (generatedOtp.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    val smsBody = "Trivokart Delivery Login OTP: $generatedOtp for ${req.email}. Open Trivokart Delivery app, go to Rider Login, enter this 6-digit OTP to create your rider account."
                                    val smsIntent = Intent(
                                        Intent.ACTION_SENDTO,
                                        Uri.parse("smsto:${Uri.encode(req.phone)}")
                                    ).apply {
                                        putExtra("sms_body", smsBody)
                                    }
                                    try {
                                        context.startActivity(smsIntent)
                                    } catch (_: ActivityNotFoundException) {
                                        copyTextToClipboard(context, "Trivokart Rider OTP", smsBody)
                                        onShowStatus("SMS app unavailable; OTP message copied!")
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("staff_sms_rider_otp_${req.email}")
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("SMS", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    copyTextToClipboard(context, "Trivokart Rider OTP", generatedOtp)
                                    onShowStatus("Copied OTP $generatedOtp")
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = {
                                    val shareMsg = "Hi ${req.name}, Trivokart approved you for Delivery! Sign in with ${req.email} on Trivokart Delivery and enter your 6-digit Activation OTP: $generatedOtp"
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareMsg)
                                    }
                                    try {
                                        context.startActivity(Intent.createChooser(shareIntent, "Send Rider OTP"))
                                    } catch (_: ActivityNotFoundException) {
                                        copyTextToClipboard(context, "Trivokart Rider OTP", shareMsg)
                                        onShowStatus("Share message copied!")
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).testTag("staff_approve_rider_${req.email}")
                    ) {
                        Text("Approve & Generate OTP", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("staff_reject_rider_${req.email}")
                    ) {
                        Text("Decline", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FleetRiderKycRow(
    rider: DeliveryPartner,
    unsettledCodInr: Double,
    isBusy: Boolean,
    canDelete: Boolean,
    onToggleActive: () -> Unit,
    onUpdateCodLimit: (Double) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCapEditor by remember { mutableStateOf(false) }
    val overLimit = unsettledCodInr >= rider.codLimitInr

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RiderFaceAvatar(
                faceBase64 = rider.facePhotoBase64,
                riderName = rider.name,
                sizeDp = 48
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${rider.name} (${rider.vehicle})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (rider.active && rider.online) MintContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = when {
                                !rider.active -> "Paused"
                                rider.online -> "Online"
                                else -> "Offline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (rider.active && rider.online) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${rider.email} • ${rider.phone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rider.emergencyPhone.isNotBlank() || rider.idProofLast4.isNotBlank()) {
                    Text(
                        text = buildString {
                            if (rider.idProofLast4.isNotBlank()) append("KYC ****${rider.idProofLast4}")
                            if (rider.emergencyPhone.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("Emergency: ${rider.emergencyPhone}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Switch(
                checked = rider.active,
                onCheckedChange = { onToggleActive() },
                enabled = !isBusy
            )
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Remove Rider ${rider.name}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (overLimit) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Unsettled COD Cash: ${formatInr(unsettledCodInr)} / Cap ${formatInr(rider.codLimitInr)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { showCapEditor = true },
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Set Cap", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showCapEditor) {
        var customCap by remember(rider.codLimitInr) { mutableStateOf(rider.codLimitInr.toInt().toString()) }
        val presets = listOf(1500.0, 3000.0, 5000.0, 10000.0)
        AlertDialog(
            onDismissRequest = { showCapEditor = false },
            title = { Text("COD Exposure Cap • ${rider.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Riders are automatically blocked from picking up new COD orders once their unsettled cash hits this cap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = customCap.toDoubleOrNull() == preset,
                                onClick = { customCap = preset.toInt().toString() },
                                label = { Text(formatInr(preset)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customCap,
                        onValueChange = { customCap = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Max COD Cash Cap (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsed = customCap.toDoubleOrNull() ?: 3000.0
                Button(
                    onClick = {
                        onUpdateCodLimit(parsed.coerceIn(500.0, 100_000.0))
                        showCapEditor = false
                    },
                    enabled = !isBusy && parsed >= 500.0
                ) { Text("Save Cap") }
            },
            dismissButton = {
                TextButton(onClick = { showCapEditor = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CodSettlementVerificationCard(
    settlements: List<CodSettlement>,
    unsettledCodByRider: Map<String, Double>,
    riders: List<DeliveryPartner>,
    isBusy: Boolean,
    onVerify: (CodSettlement, Boolean, String) -> Unit
) {
    val totalUnsettled = remember(unsettledCodByRider) { unsettledCodByRider.values.sum() }
    val pendingList = remember(settlements) { settlements.filter { it.status == "PENDING_VERIFY" } }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "COD Cash Security & Settlements",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${pendingList.size} pending verify • Total cash with riders: ${formatInr(totalUnsettled)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (unsettledCodByRider.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Cash Currently Held by Riders (Unsettled COD)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AmberOnContainer
                        )
                        unsettledCodByRider.forEach { (email, amount) ->
                            val rName = riders.firstOrNull { it.email.equals(email, ignoreCase = true) }?.name ?: email
                            Text(
                                text = "• $rName: ${formatInr(amount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberOnContainer
                            )
                        }
                    }
                }
            }

            if (settlements.isEmpty()) {
                Text(
                    text = "No rider COD cash settlement proofs submitted yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                settlements.take(15).forEach { s ->
                    val isPending = s.status == "PENDING_VERIFY"
                    val isVerified = s.status == "VERIFIED"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isPending -> AmberContainer.copy(alpha = 0.45f)
                            isVerified -> MintContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("cod_settlement_${s.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${s.riderName} • ${formatInr(s.amountInr)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = s.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isVerified -> MintSuccess
                                        isPending -> AmberOnContainer
                                        else -> MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                            Text(
                                text = "${CodPaymentMode.fromRaw(s.paymentMode).label} • Ref: ${s.referenceCode} • ${s.orderIds.size} order(s)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (s.notes.isNotBlank()) {
                                Text(
                                    text = s.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isPending) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onVerify(s, true, "Cash / UTR verified and credited to Trivokart") },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).testTag("verify_cod_approve_${s.id}")
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Verify Credit", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onVerify(s, false, "Amount or UTR reference mismatch") },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("verify_cod_reject_${s.id}")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject", style = MaterialTheme.typography.labelSmall)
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

@Composable
fun EmployeeManagementCard(
    staffState: UiState<List<StaffEmployee>>,
    isBusy: Boolean,
    onSaveEmployee: (String, String, String, StaffRole, String) -> Unit,
    onToggleActive: (StaffEmployee) -> Unit,
    onDeleteEmployee: (StaffEmployee) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val employees = (staffState as? UiState.Success)?.data ?: emptyList()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text(
                            text = "Authorized Company Employees (${employees.count { it.active }})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Only CEO + active employees can generate rider pre-login OTPs & verify COD cash.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = { showAddDialog = true },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth().testTag("ceo_add_employee_button")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add / Authorize Employee")
            }

            when (staffState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(22.dp))
                is UiState.Error -> Text(staffState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                is UiState.Success -> {
                    if (employees.isEmpty()) {
                        Text(
                            text = "No employees added yet. Right now only you (CEO) can issue rider OTPs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        HorizontalDivider()
                        employees.forEach { emp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${emp.name} (${StaffRole.fromRaw(emp.role).label})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${emp.email} • ${emp.phone}" +
                                            if (emp.upiId.isNotBlank()) " • UPI: ${emp.upiId}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = emp.active,
                                    onCheckedChange = { onToggleActive(emp) },
                                    enabled = !isBusy
                                )
                                IconButton(
                                    onClick = { onDeleteEmployee(emp) },
                                    enabled = !isBusy,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Remove Employee ${emp.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEmployeeDialog(
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { name, email, phone, role, upiId ->
                onSaveEmployee(name, email, phone, role, upiId)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEmployeeDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, StaffRole, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var upiId by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(StaffRole.DISPATCH_MANAGER) }

    val cleanEmail = email.trim().lowercase()
    val cleanUpi = upiId.trim()
    val emailValid = cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))
    val phoneValid = phone.trim().length >= 8 && phone.count { it.isDigit() } >= 10
    val upiValidOrBlank = cleanUpi.isEmpty() || StorePaymentSettings.upiIdRegex.matches(cleanUpi)
    val formValid = name.trim().length >= 2 && emailValid && phoneValid && upiValidOrBlank

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Authorize Company Employee") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "This Gmail can open the Employee Operations Desk to review rider KYC, generate 6-digit pre-login rider OTPs, dispatch orders, and view their own salary payouts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Employee Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_form_name")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Employee Verified Gmail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_form_email")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("10-Digit Employee Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_form_phone")
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.take(80) },
                    label = { Text("Employee Salary UPI ID (optional)") },
                    placeholder = { Text("e.g. staff@okicici") },
                    singleLine = true,
                    isError = !upiValidOrBlank,
                    modifier = Modifier.fillMaxWidth().testTag("employee_form_upi")
                )
                Text("Role:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StaffRole.entries.forEach { item ->
                        FilterChip(
                            selected = role == item,
                            onClick = { role = item },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), cleanEmail, phone.trim(), role, cleanUpi) },
                enabled = !isBusy && formValid,
                modifier = Modifier.testTag("employee_form_save")
            ) { Text("Authorize Employee") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StaffInviteOtpDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onIssueOtpInvite: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf("Bike") }
    var city by remember { mutableStateOf("") }

    val cleanEmail = email.trim().lowercase()
    val emailValid = cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))
    val phoneValid = phone.trim().length >= 8 && phone.count { it.isDigit() } >= 10
    val formValid = name.trim().length >= 2 && emailValid && phoneValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate 6-Digit Rider Invite OTP") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Rider Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Rider Gmail ID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("10-Digit Rider Mobile") },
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
                    label = { Text("Delivery Zone / City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onIssueOtpInvite(
                        name.trim(),
                        cleanEmail,
                        phone.trim(),
                        vehicle.trim().ifBlank { "Bike" },
                        city.trim().ifBlank { "Local Hub" }
                    )
                },
                enabled = !isBusy && formValid
            ) { Text("Generate 6-Digit OTP") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeeSeparatePagesCard(
    onOpenCustomersPage: () -> Unit,
    onOpenCustomerPaymentsPage: () -> Unit,
    onOpenEmployeesDirectory: () -> Unit,
    onOpenSuppliersPage: () -> Unit,
    onOpenWarehousesPage: () -> Unit,
    onOpenRidersPage: () -> Unit,
    onOpenAppGuide: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Separate Operations Pages (Staff Only)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenCustomersPage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_customers")
                ) {
                    Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Customers")
                }
                OutlinedButton(
                    onClick = onOpenCustomerPaymentsPage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_customer_payments")
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Customer Payments")
                }
                OutlinedButton(
                    onClick = onOpenEmployeesDirectory,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_employees")
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Office Team")
                }
                OutlinedButton(
                    onClick = onOpenSuppliersPage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_suppliers")
                ) {
                    Icon(Icons.Rounded.Factory, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Suppliers")
                }
                OutlinedButton(
                    onClick = onOpenWarehousesPage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_warehouses")
                ) {
                    Icon(Icons.Rounded.Warehouse, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Warehouses")
                }
                OutlinedButton(
                    onClick = onOpenRidersPage,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_riders")
                ) {
                    Icon(Icons.Rounded.DirectionsBike, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Riders Directory")
                }
                OutlinedButton(
                    onClick = onOpenAppGuide,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("emp_nav_app_guide")
                ) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("App Guide")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeeAssignRiderDialog(
    order: Order,
    riders: List<DeliveryPartner>,
    warehouses: List<WarehouseHub> = emptyList(),
    unsettledCodByRider: Map<String, Double>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAssign: (DeliveryPartner, String, String) -> Unit
) {
    val activeHubs = remember(warehouses) { warehouses.filter { it.active } }
    var selectedEmail by remember(order.id) {
        mutableStateOf(order.assignedRiderEmail.ifBlank { riders.firstOrNull()?.email.orEmpty() })
    }
    var eta by remember(order.id) { mutableStateOf(order.estimatedDelivery.ifBlank { "Today / Tomorrow" }) }
    var pickupHub by remember(order.id) {
        mutableStateOf(order.pickupLocation.ifBlank { "Trivokart Central Fulfillment Hub" })
    }
    val selectedRider = riders.firstOrNull { it.email.equals(selectedEmail, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Rider • #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${order.customerName} • ${order.shippingAddress}", style = MaterialTheme.typography.bodySmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    riders.forEach { rider ->
                        val unsettled = unsettledCodByRider[rider.email.trim().lowercase()] ?: 0.0
                        val blocked = order.paymentMethod == PaymentMethod.COD.name && unsettled >= rider.codLimitInr
                        FilterChip(
                            selected = rider.email.equals(selectedEmail, ignoreCase = true),
                            onClick = { selectedEmail = rider.email },
                            label = {
                                Text(
                                    "${rider.name} • COD ₹${unsettled.toInt()}/₹${rider.codLimitInr.toInt()}" +
                                        if (blocked) " (AT CAP)" else ""
                                )
                            }
                        )
                    }
                }
                if (selectedRider != null) {
                    val unsettled = unsettledCodByRider[selectedRider.email.trim().lowercase()] ?: 0.0
                    if (order.paymentMethod == PaymentMethod.COD.name && unsettled >= selectedRider.codLimitInr) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Warning: ${selectedRider.name} has reached their COD cash cap (${formatInr(unsettled)}). Collect COD settlement before pickup!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                if (activeHubs.isNotEmpty()) {
                    Text("1-Tap Warehouse Pickup Hub:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeHubs.forEach { hub ->
                            val hubFull = "${hub.name}: ${hub.formattedAddress()}"
                            FilterChip(
                                selected = pickupHub == hubFull,
                                onClick = { pickupHub = hubFull },
                                label = { Text(hub.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = pickupHub,
                    onValueChange = { pickupHub = it.take(280) },
                    label = { Text("Pickup Hub / Warehouse Address") },
                    placeholder = { Text("e.g. Trivokart Warehouse, MG Road") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("employee_pickup_hub_input")
                )
                OutlinedTextField(
                    value = eta,
                    onValueChange = { eta = it.take(80) },
                    label = { Text("Delivery ETA") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedRider != null) onAssign(selectedRider, eta, pickupHub.trim()) },
                enabled = !isBusy && selectedRider != null
            ) { Text("Assign Rider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GeneratedRiderOtpSmsDialog(
    info: RiderOtpDispatchInfo,
    onDismiss: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val smsBody = "Trivokart Delivery Login OTP: ${info.otp6} for ${info.riderEmail}. Open Trivokart Delivery app, go to Rider Login, and enter this 6-digit OTP to create your rider account."

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rider Login OTP Generated") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Send this 6-digit OTP to ${info.riderName}'s phone (${info.riderPhone}) so they can enter it in their Rider Login OTP box.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MintContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "6-DIGIT RIDER OTP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess
                        )
                        Text(
                            text = info.otp6,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MintSuccess
                        )
                        Text(
                            text = info.riderEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val smsIntent = Intent(
                        Intent.ACTION_SENDTO,
                        Uri.parse("smsto:${Uri.encode(info.riderPhone)}")
                    ).apply {
                        putExtra("sms_body", smsBody)
                    }
                    try {
                        context.startActivity(smsIntent)
                    } catch (_: ActivityNotFoundException) {
                        copyTextToClipboard(context, "Trivokart Rider OTP", smsBody)
                        onShowStatus("No SMS app found; OTP message copied!")
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                modifier = Modifier.testTag("dialog_send_rider_otp_sms")
            ) {
                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send OTP SMS")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        copyTextToClipboard(context, "Trivokart Rider OTP", info.otp6)
                        onShowStatus("Copied OTP ${info.otp6}")
                    }
                ) { Text("Copy") }
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        }
    )
}
