package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CodPaymentMode
import com.example.model.CodSettlement
import com.example.model.DeliveryPartner
import com.example.model.DeliveryPartnerRequest
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.StorePaymentSettings
import com.example.ui.components.RiderFaceAvatar
import com.example.ui.components.encodeBitmapToCompressedBase64
import com.example.ui.components.encodeUriToCompressedBase64
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryPartnerScreen(
    currentUserEmail: String,
    currentUserName: String,
    isFounder: Boolean,
    riderProfile: DeliveryPartner?,
    myDeliveryRequest: DeliveryPartnerRequest? = null,
    assignedOrdersState: UiState<List<Order>>,
    codSettlements: List<CodSettlement> = emptyList(),
    merchantUpiSettings: StorePaymentSettings? = null,
    isBusy: Boolean,
    isStandaloneApp: Boolean = false,
    onBackToStore: () -> Unit,
    onSignOut: (() -> Unit)? = null,
    onStartDelivery: (Order) -> Unit,
    onCompleteDeliveryWithOtp: (Order, String) -> Unit,
    onSubmitOnboardingRequest: (String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onVerifyOnboardingOtp: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onSubmitCodSettlement: (Double, CodPaymentMode, String, List<String>, String) -> Unit = { _, _, _, _, _ -> },
    onToggleOnline: (Boolean) -> Unit = {},
    onShowStatus: (String) -> Unit
) {
    val isActiveRider = riderProfile?.active == true
    val isAuthorized = isActiveRider || isFounder
    var selectedFilter by remember { mutableIntStateOf(0) } // 0 = Active Shift, 1 = Completed
    var otpTargetOrder by remember { mutableStateOf<Order?>(null) }
    var showCodDepositDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Trivokart Delivery",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isActiveRider) {
                                "${riderProfile?.name} • Own Fleet"
                            } else if (isFounder) {
                                "Founder Fleet Command"
                            } else {
                                "Delivery Partner Portal"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    if (!isStandaloneApp) {
                        IconButton(
                            onClick = onBackToStore,
                            modifier = Modifier.testTag("delivery_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Trivokart Store")
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsBike,
                            contentDescription = "Trivokart Delivery",
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                },
                actions = {
                    if (isStandaloneApp) {
                        IconButton(
                            onClick = onBackToStore,
                            modifier = Modifier.testTag("delivery_switch_store_button")
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = "Open Trivokart Store")
                        }
                    }
                    if (onSignOut != null) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("delivery_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isAuthorized) {
            RiderOnboardingPortalView(
                currentUserEmail = currentUserEmail,
                currentUserName = currentUserName,
                isPaused = riderProfile != null && !riderProfile.active,
                myRequest = myDeliveryRequest,
                isBusy = isBusy,
                onSubmitRequest = onSubmitOnboardingRequest,
                onVerifyOtp = onVerifyOnboardingOtp,
                onBackToStore = onBackToStore,
                onSignOut = onSignOut,
                onShowStatus = onShowStatus,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        when (assignedOrdersState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = assignedOrdersState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allAssigned = assignedOrdersState.data
                val pickupCount = allAssigned.count {
                    it.status == OrderStatus.PLACED.name || it.status == OrderStatus.PACKING.name
                }
                val outForDeliveryCount = allAssigned.count { it.status == OrderStatus.SHIPPED.name }
                val deliveredOrders = allAssigned.filter { it.status == OrderStatus.DELIVERED.name }
                val unsettledCodOrders = deliveredOrders.filter {
                    it.paymentMethod == PaymentMethod.COD.name && !it.codSettledToCompany
                }
                val unsettledCodTotal = unsettledCodOrders.sumOf { it.totalInr }
                val codCap = riderProfile?.codLimitInr ?: DeliveryPartner.DEFAULT_RIDER_COD_LIMIT_INR
                val isCodFrozen = isActiveRider && unsettledCodTotal >= codCap

                val activeOrders = allAssigned.filter {
                    it.status in setOf(OrderStatus.PLACED.name, OrderStatus.PACKING.name, OrderStatus.SHIPPED.name)
                }
                val completedOrders = allAssigned.filter {
                    it.status !in setOf(OrderStatus.PLACED.name, OrderStatus.PACKING.name, OrderStatus.SHIPPED.name)
                }
                val visibleOrders = if (selectedFilter == 0) activeOrders else completedOrders

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RiderFaceAvatar(
                                        faceBase64 = riderProfile?.facePhotoBase64.orEmpty(),
                                        riderName = riderProfile?.name ?: currentUserName,
                                        sizeDp = 54
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = riderProfile?.name ?: currentUserName.ifBlank { FOUNDER_NAME },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = buildString {
                                                append(riderProfile?.vehicle?.ifBlank { "Trivokart Own Fleet" } ?: "Founder Fleet Preview")
                                                if (!riderProfile?.idProofLast4.isNullOrBlank()) {
                                                    append(" • KYC ****${riderProfile?.idProofLast4}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        )
                                    }
                                    Surface(
                                        color = MintContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VerifiedUser,
                                                contentDescription = null,
                                                tint = MintSuccess,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isActiveRider) "ON DUTY" else "CEO VIEW",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MintSuccess
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShiftStatBox("Pickup", pickupCount.toString(), Modifier.weight(1f))
                                    ShiftStatBox("In Transit", outForDeliveryCount.toString(), Modifier.weight(1f))
                                    ShiftStatBox("Done", deliveredOrders.size.toString(), Modifier.weight(1f))
                                    ShiftStatBox("COD Due", "₹${unsettledCodTotal.toInt()}", Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (isActiveRider && riderProfile != null) {
                        item {
                            val isOnline = riderProfile.online
                            Surface(
                                color = if (isOnline) MintContainer else AmberContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isOnline) "Online — Ready for Orders" else "Offline — Shift Paused",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOnline) MintSuccess else AmberOnContainer
                                        )
                                        Text(
                                            text = if (isOnline) {
                                                "CEO & Dispatch team see you Online for order pickup."
                                            } else {
                                                "Switch On when you are ready to pick up parcels."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isOnline) MintSuccess.copy(alpha = 0.85f) else AmberOnContainer
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = isOnline,
                                        onCheckedChange = { onToggleOnline(it) },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("rider_online_duty_switch")
                                    )
                                }
                            }
                        }

                        // Anti-Fraud COD Cash Limit & Remittance Card
                        item {
                            RiderCodSecurityCard(
                                unsettledOrders = unsettledCodOrders,
                                unsettledTotal = unsettledCodTotal,
                                codLimitInr = codCap,
                                isCodFrozen = isCodFrozen,
                                settlements = codSettlements,
                                isBusy = isBusy,
                                onDepositClick = { showCodDepositDialog = true }
                            )
                        }
                    }

                    if (isFounder && !isActiveRider) {
                        item {
                            Surface(
                                color = AmberContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Founder Mode: You are viewing all orders assigned to your Trivokart Delivery fleet. Riders signing into Trivokart Delivery see only orders assigned to their Gmail.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberOnContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilterChip(
                                selected = selectedFilter == 0,
                                onClick = { selectedFilter = 0 },
                                label = { Text("Active Shift (${activeOrders.size})") },
                                modifier = Modifier.weight(1f).testTag("delivery_filter_active")
                            )
                            FilterChip(
                                selected = selectedFilter == 1,
                                onClick = { selectedFilter = 1 },
                                label = { Text("Completed (${completedOrders.size})") },
                                modifier = Modifier.weight(1f).testTag("delivery_filter_completed")
                            )
                        }
                    }

                    if (visibleOrders.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalShipping,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (selectedFilter == 0) "No Active Deliveries" else "No Completed Deliveries Yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (selectedFilter == 0) {
                                            "New orders assigned by CEO or Staff team will appear here immediately."
                                        } else {
                                            "Deliveries completed with customer 4-digit OTP appear in this log."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(visibleOrders, key = { it.id }) { order ->
                            RiderDeliveryOrderCard(
                                order = order,
                                isBusy = isBusy,
                                isCodFrozen = isCodFrozen,
                                showAssignedRiderTag = isFounder && !isActiveRider,
                                onStartDelivery = { onStartDelivery(order) },
                                onOpenOtpDialog = { otpTargetOrder = order },
                                onShowStatus = onShowStatus
                            )
                        }
                    }
                }

                if (showCodDepositDialog) {
                    RiderCodDepositDialog(
                        unsettledOrders = unsettledCodOrders,
                        unsettledTotal = unsettledCodTotal,
                        merchantUpiSettings = merchantUpiSettings,
                        isBusy = isBusy,
                        onDismiss = { showCodDepositDialog = false },
                        onShowStatus = onShowStatus,
                        onSubmit = { amount, mode, ref, orderIds, notes ->
                            onSubmitCodSettlement(amount, mode, ref, orderIds, notes)
                            showCodDepositDialog = false
                        }
                    )
                }
            }
        }
    }

    val targetOrder = otpTargetOrder
    if (targetOrder != null) {
        VerifyDeliveryOtpDialog(
            order = targetOrder,
            isBusy = isBusy,
            onDismiss = { otpTargetOrder = null },
            onConfirm = { enteredOtp ->
                onCompleteDeliveryWithOtp(targetOrder, enteredOtp)
                otpTargetOrder = null
            }
        )
    }
}

@Composable
private fun RiderCodSecurityCard(
    unsettledOrders: List<Order>,
    unsettledTotal: Double,
    codLimitInr: Double,
    isCodFrozen: Boolean,
    settlements: List<CodSettlement>,
    isBusy: Boolean,
    onDepositClick: () -> Unit
) {
    val progress = (unsettledTotal / codLimitInr.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = if (isCodFrozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "COD Cash Ledger & Safety Cap",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${formatInr(unsettledTotal)} / ${formatInr(codLimitInr)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isCodFrozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (isCodFrozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )

            if (isCodFrozen) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("rider_cod_frozen_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = "COD Limit Reached! Pay collected ${formatInr(unsettledTotal)} cash to Trivokart before picking up new COD orders.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            } else {
                Text(
                    text = "${unsettledOrders.size} unsettled COD order(s). Company verifies every deposit before clearing your COD balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onDepositClick,
                enabled = !isBusy && unsettledOrders.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCodFrozen) MaterialTheme.colorScheme.error else MintSuccess
                ),
                modifier = Modifier.fillMaxWidth().testTag("rider_deposit_cod_button")
            ) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (unsettledOrders.isEmpty()) "No Unsettled COD Cash Due"
                    else "Deposit ${formatInr(unsettledTotal)} to Trivokart"
                )
            }

            val latest = settlements.take(3)
            if (latest.isNotEmpty()) {
                HorizontalDivider()
                latest.forEach { s ->
                    val color = when (s.status) {
                        "VERIFIED" -> MintSuccess
                        "REJECTED" -> MaterialTheme.colorScheme.error
                        else -> AmberOnContainer
                    }
                    Text(
                        text = "• ${formatInr(s.amountInr)} (${s.referenceCode}) — ${s.status}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun RiderCodDepositDialog(
    unsettledOrders: List<Order>,
    unsettledTotal: Double,
    merchantUpiSettings: StorePaymentSettings?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onShowStatus: (String) -> Unit,
    onSubmit: (Double, CodPaymentMode, String, List<String>, String) -> Unit
) {
    val context = LocalContext.current
    var paymentMode by remember { mutableStateOf(CodPaymentMode.COMPANY_UPI) }
    var referenceCode by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val orderIds = remember(unsettledOrders) { unsettledOrders.map { it.id }.take(25) }
    val selectedTotal = remember(unsettledOrders, orderIds) {
        unsettledOrders.filter { it.id in orderIds }.sumOf { it.totalInr }
    }
    val hasUpi = merchantUpiSettings?.hasValidUpi() == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Deposit COD Cash to Trivokart") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MintContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Amount to Remit: ${formatInr(selectedTotal)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MintSuccess
                        )
                        Text(
                            text = "${orderIds.size} delivered COD order(s): ${orderIds.joinToString(", ") { "#${it.takeLast(5).uppercase()}" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodPaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(if (mode == CodPaymentMode.COMPANY_UPI) "Company UPI" else "Office Cash") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (paymentMode == CodPaymentMode.COMPANY_UPI) {
                    if (hasUpi && merchantUpiSettings != null) {
                        Text(
                            text = "Company UPI ID: ${merchantUpiSettings.upiId}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = {
                                val upiUri = Uri.Builder()
                                    .scheme("upi")
                                    .authority("pay")
                                    .appendQueryParameter("pa", merchantUpiSettings.upiId.trim())
                                    .appendQueryParameter("pn", merchantUpiSettings.payeeName.ifBlank { "Trivokart" })
                                    .appendQueryParameter("tn", "Trivokart Rider COD Settlement")
                                    .appendQueryParameter("am", String.format("%.2f", selectedTotal))
                                    .appendQueryParameter("cu", "INR")
                                    .build()
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, upiUri))
                                } catch (_: ActivityNotFoundException) {
                                    onShowStatus("No UPI app found; pay ${merchantUpiSettings.upiId} manually & enter UTR below.")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("rider_pay_company_upi_button")
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pay ${formatInr(selectedTotal)} via Company UPI")
                        }
                    } else {
                        Text(
                            text = "Ask CEO/Office for Company UPI or handover cash at office.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = referenceCode,
                    onValueChange = { referenceCode = it.take(80) },
                    label = {
                        Text(
                            if (paymentMode == CodPaymentMode.COMPANY_UPI) "UPI UTR / Transaction Reference"
                            else "Office Cash Receipt / Manager Code"
                        )
                    },
                    placeholder = { Text("Min 3 characters (e.g. UTR412890...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rider_cod_ref_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedTotal,
                        paymentMode,
                        referenceCode.trim(),
                        orderIds,
                        notes.trim()
                    )
                },
                enabled = !isBusy && selectedTotal > 0.0 && referenceCode.trim().length >= 3 && orderIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                modifier = Modifier.testTag("rider_cod_submit_button")
            ) {
                Text("Submit for Verification")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ShiftStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun RiderDeliveryOrderCard(
    order: Order,
    isBusy: Boolean,
    isCodFrozen: Boolean,
    showAssignedRiderTag: Boolean,
    onStartDelivery: () -> Unit,
    onOpenOtpDialog: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val status = OrderStatus.fromRaw(order.status)
    val isCodOrder = order.paymentMethod == PaymentMethod.COD.name
    val isCodPending = isCodOrder && order.paymentStatus != "PAID"
    val blockedPickupForCodCap = isCodFrozen && isCodOrder && (status == OrderStatus.PLACED || status == OrderStatus.PACKING)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("rider_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Order #${order.id.takeLast(6).uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (order.estimatedDelivery.isNotBlank()) {
                        Text(
                            text = "ETA: ${order.estimatedDelivery}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when (status) {
                        OrderStatus.DELIVERED -> MintContainer
                        OrderStatus.SHIPPED -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = when (status) {
                            OrderStatus.PACKING, OrderStatus.PLACED -> "Ready for Pickup"
                            OrderStatus.SHIPPED -> "Out for Delivery"
                            else -> status.label
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when (status) {
                            OrderStatus.DELIVERED -> MintSuccess
                            OrderStatus.SHIPPED -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (showAssignedRiderTag && order.assignedRiderName.isNotBlank()) {
                Text(
                    text = "Assigned Rider: ${order.assignedRiderName} (${order.assignedRiderEmail})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = order.shippingAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Phone: ${order.customerPhone}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCodPending) AmberContainer else MintContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isCodPending) Icons.Rounded.Payments else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isCodPending) AmberOnContainer else MintSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            isCodPending -> "Collect Cash on Delivery: ${formatInr(order.totalInr)}"
                            isCodOrder && status == OrderStatus.DELIVERED && !order.codSettledToCompany ->
                                "COD ${formatInr(order.totalInr)} Collected — Pending Company Deposit"
                            isCodOrder && order.codSettledToCompany ->
                                "COD ${formatInr(order.totalInr)} Settled to Trivokart ✓"
                            else -> "Prepaid (${formatInr(order.totalInr)}) — Do NOT collect cash"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCodPending) AmberOnContainer else MintSuccess
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                order.items.forEach { item ->
                    Text(
                        text = "• ${item.quantity}x ${item.productName} (${item.selectedSize}, ${item.selectedColor})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(order.customerPhone)}"))
                            )
                        } catch (_: ActivityNotFoundException) {
                            onShowStatus("No phone dialer available.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("rider_call_${order.id}")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call Customer")
                }

                OutlinedButton(
                    onClick = {
                        val mapsUrl = "https://www.google.com/maps/search/?api=1&query=${Uri.encode(order.shippingAddress)}"
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl)))
                        } catch (_: ActivityNotFoundException) {
                            onShowStatus("No maps/browser app found.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("rider_maps_${order.id}")
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Navigate")
                }
            }

            if (status == OrderStatus.PLACED || status == OrderStatus.PACKING) {
                Button(
                    onClick = onStartDelivery,
                    enabled = !isBusy && !blockedPickupForCodCap,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (blockedPickupForCodCap) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("rider_start_delivery_${order.id}")
                ) {
                    Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (blockedPickupForCodCap) "COD Cap Reached — Settle Cash First"
                        else "Confirm Pickup & Unlock Customer OTP"
                    )
                }
            } else if (status == OrderStatus.SHIPPED) {
                Button(
                    onClick = onOpenOtpDialog,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                    modifier = Modifier.fillMaxWidth().testTag("rider_verify_otp_${order.id}")
                ) {
                    Icon(Icons.Rounded.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isCodPending) {
                            "Enter 4-Digit Customer OTP & Collect ${formatInr(order.totalInr)}"
                        } else {
                            "Enter 4-Digit Customer OTP to Complete"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VerifyDeliveryOtpDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var otpInput by remember { mutableStateOf("") }
    val cleanDigits = otpInput.filter { it.isDigit() }
    val isCodPending = order.paymentMethod == PaymentMethod.COD.name && order.paymentStatus != "PAID"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Doorstep Delivery OTP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ask ${order.customerName} for the 4-digit Delivery OTP shown inside their Trivokart -> My Orders screen for Order #${order.id.takeLast(6).uppercase()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isCodPending) {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Collect ${formatInr(order.totalInr)} Cash before confirming delivery.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = { next -> otpInput = next.filter { it.isDigit() }.take(4) },
                    label = { Text("4-Digit Delivery OTP") },
                    placeholder = { Text("e.g. 4829") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("rider_otp_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(cleanDigits) },
                enabled = !isBusy && cleanDigits.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                modifier = Modifier.testTag("rider_otp_confirm_button")
            ) {
                Text("Confirm Delivery")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RiderOnboardingPortalView(
    currentUserEmail: String,
    currentUserName: String,
    isPaused: Boolean,
    myRequest: DeliveryPartnerRequest?,
    isBusy: Boolean,
    onSubmitRequest: (String, String, String, String, String, String, String) -> Unit,
    onVerifyOtp: (String, String, String, String, String) -> Unit,
    onBackToStore: () -> Unit,
    onSignOut: (() -> Unit)?,
    onShowStatus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vehicleOptions = remember { listOf("Bike", "Scooter", "EV / Electric", "Cycle") }

    var name by remember(myRequest?.name, currentUserName) {
        mutableStateOf(myRequest?.name?.ifBlank { currentUserName } ?: currentUserName)
    }
    var phone by remember(myRequest?.phone) { mutableStateOf(myRequest?.phone ?: "") }
    var emergencyPhone by remember(myRequest?.emergencyPhone) { mutableStateOf(myRequest?.emergencyPhone ?: "") }
    var idProofLast4 by remember(myRequest?.idProofLast4) { mutableStateOf(myRequest?.idProofLast4 ?: "") }
    var city by remember(myRequest?.city) { mutableStateOf(myRequest?.city ?: "") }
    var selectedVehicle by remember(myRequest?.vehicle) {
        mutableStateOf(myRequest?.vehicle?.ifBlank { "Bike" } ?: "Bike")
    }
    var facePhotoBase64 by remember(myRequest?.facePhotoBase64) {
        mutableStateOf(myRequest?.facePhotoBase64 ?: "")
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var activationOtp by remember { mutableStateOf("") }
    var editingPending by remember { mutableStateOf(false) }

    val takeSelfieLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            isProcessingPhoto = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { encodeBitmapToCompressedBase64(bitmap) }
                if (encoded != null && encoded.length >= 50) {
                    facePhotoBase64 = encoded
                    onShowStatus("Rider face selfie captured!")
                } else {
                    onShowStatus("Could not process face photo. Please retake.")
                }
                isProcessingPhoto = false
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            takeSelfieLauncher.launch(null)
        } else {
            onShowStatus("Camera permission denied — you can use 'Gallery Photo' instead.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { encodeUriToCompressedBase64(context, uri) }
                if (encoded != null && encoded.length >= 50) {
                    facePhotoBase64 = encoded
                    onShowStatus("Rider face photo selected!")
                } else {
                    onShowStatus("Could not read selected image.")
                }
                isProcessingPhoto = false
            }
        }
    }

    fun requestLiveSelfie() {
        val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCamera) {
            takeSelfieLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val cleanOtp = activationOtp.filter { it.isDigit() }
    val phoneOk = phone.trim().length >= 8 && phone.count { it.isDigit() } >= 10
    val emergencyOk = emergencyPhone.trim().length >= 8 && emergencyPhone.count { it.isDigit() } >= 10
    val id4Ok = idProofLast4.trim().length == 4
    val faceOk = facePhotoBase64.length >= 50
    val formValid = name.trim().length >= 2 &&
        phoneOk &&
        emergencyOk &&
        id4Ok &&
        faceOk &&
        city.trim().length >= 2 &&
        selectedVehicle.isNotBlank()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isPaused) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(30.dp))
                        }
                    }
                    Text("Rider Account Paused", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        text = "Your Trivokart Delivery account ($currentUserEmail) is currently paused by Company Operations. Contact CEO $FOUNDER_NAME or Dispatch Manager to resume.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (myRequest?.status == "APPROVED_OTP_SENT") {
            val needFace = facePhotoBase64.length < 50
            val needPhone = phone.trim().length < 8 || phone.count { it.isDigit() } < 10
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(28.dp))
                            Column {
                                Text(
                                    text = "Company OTP Permission Ready!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MintSuccess
                                )
                                Text(
                                    text = "Enter your 6-digit OTP issued by CEO or Authorized Employee to activate your Rider shift.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MintSuccess.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Rider: ${myRequest.name} • $currentUserEmail • ${myRequest.vehicle} (${myRequest.city})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (needFace || myRequest.facePhotoBase64.length < 50) {
                        RiderFaceCaptureCard(
                            facePhotoBase64 = facePhotoBase64,
                            riderName = myRequest.name,
                            isProcessing = isProcessingPhoto,
                            isBusy = isBusy,
                            onTakeSelfie = ::requestLiveSelfie,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    }

                    if (needPhone) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.take(20) },
                            label = { Text("Confirm 10-Digit Mobile Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = activationOtp,
                        onValueChange = { next -> activationOtp = next.filter { it.isDigit() }.take(6) },
                        label = { Text("6-Digit Company Activation OTP") },
                        placeholder = { Text("e.g. 482913") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().testTag("rider_onboarding_otp_input")
                    )

                    Button(
                        onClick = {
                            onVerifyOtp(
                                cleanOtp,
                                facePhotoBase64,
                                phone.trim(),
                                emergencyPhone.trim(),
                                idProofLast4.trim()
                            )
                        },
                        enabled = !isBusy && !isProcessingPhoto && cleanOtp.length == 6 && facePhotoBase64.length >= 50 && phoneOk,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("rider_verify_onboarding_otp_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Verify OTP & Start Delivering")
                    }
                }
            }
        } else if (myRequest?.status == "PENDING" && !editingPending) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RiderFaceAvatar(
                        faceBase64 = myRequest.facePhotoBase64,
                        riderName = myRequest.name,
                        sizeDp = 76
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = AmberOnContainer, modifier = Modifier.size(16.dp))
                            Text("Waiting for CEO / Employee 6-Digit OTP", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = AmberOnContainer)
                        }
                    }
                    Text(
                        text = "Your Face Photo, Email, Phone & ID proof are queued for verification. Only CEO $FOUNDER_NAME or an authorized Trivokart Employee can generate your 6-digit login OTP.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Name: ${myRequest.name}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("Gmail: ${myRequest.email}", style = MaterialTheme.typography.bodySmall)
                            Text("Mobile: ${myRequest.phone} • Emergency: ${myRequest.emergencyPhone}", style = MaterialTheme.typography.bodySmall)
                            Text("Vehicle & Zone: ${myRequest.vehicle} • ${myRequest.city} • ID ****${myRequest.idProofLast4}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(
                        onClick = { editingPending = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit Application / Retake Photo")
                    }
                }
            }
        } else {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DirectionsBike, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Join Trivokart Delivery Fleet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "Complete Email, Phone, Live Face Photo & KYC to request your 6-digit Company Login OTP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            if (myRequest?.status == "REJECTED") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Previous application declined: ${myRequest.rejectedReason.ifBlank { "Please update details & re-apply." }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "4 Mandatory Rider Essentials",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MintContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "1. Verified Gmail: ${currentUserEmail.ifBlank { "Unknown" }} ✓",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MintSuccess,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    RiderFaceCaptureCard(
                        facePhotoBase64 = facePhotoBase64,
                        riderName = name,
                        isProcessing = isProcessingPhoto,
                        isBusy = isBusy,
                        onTakeSelfie = ::requestLiveSelfie,
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Full Legal Name") },
                        placeholder = { Text("e.g. Raju Kumar") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rider_apply_name")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(20) },
                        label = { Text("2. 10-Digit Mobile Number (Mandatory)") },
                        placeholder = { Text("+9198XXXXXXXX") },
                        isError = phone.isNotBlank() && !phoneOk,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("rider_apply_phone")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = emergencyPhone,
                            onValueChange = { emergencyPhone = it.take(20) },
                            label = { Text("Family Contact Phone") },
                            placeholder = { Text("+91...") },
                            isError = emergencyPhone.isNotBlank() && !emergencyOk,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f).testTag("rider_apply_emergency_phone")
                        )
                        OutlinedTextField(
                            value = idProofLast4,
                            onValueChange = { idProofLast4 = it.filter { ch -> ch.isLetterOrDigit() }.uppercase().take(4) },
                            label = { Text("ID Last 4") },
                            placeholder = { Text("e.g. 4821") },
                            isError = idProofLast4.isNotBlank() && !id4Ok,
                            singleLine = true,
                            modifier = Modifier.width(120.dp).testTag("rider_apply_id_last4")
                        )
                    }

                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(80) },
                        label = { Text("City / Delivery Area") },
                        placeholder = { Text("e.g. Jaipur - Vaishali Nagar") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rider_apply_city")
                    )

                    Text(text = "Select Delivery Vehicle:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vehicleOptions.forEach { option ->
                            FilterChip(
                                selected = selectedVehicle == option,
                                onClick = { selectedVehicle = option },
                                label = { Text(option) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSubmitRequest(
                                name.trim(),
                                phone.trim(),
                                selectedVehicle,
                                city.trim(),
                                facePhotoBase64,
                                emergencyPhone.trim(),
                                idProofLast4.trim().uppercase()
                            )
                            editingPending = false
                        },
                        enabled = !isBusy && !isProcessingPhoto && formValid,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("rider_apply_submit_button")
                    ) {
                        Icon(Icons.Rounded.DirectionsBike, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (editingPending) "Update Application" else "Submit KYC & Request 6-Digit OTP")
                    }

                    if (editingPending) {
                        TextButton(
                            onClick = { editingPending = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Cancel Editing") }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onBackToStore,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open Trivokart Shopping App")
        }

        if (onSignOut != null) {
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Switch Google Account")
            }
        }
    }
}

@Composable
private fun RiderFaceCaptureCard(
    facePhotoBase64: String,
    riderName: String,
    isProcessing: Boolean,
    isBusy: Boolean,
    onTakeSelfie: () -> Unit,
    onPickPhoto: () -> Unit
) {
    val hasPhoto = facePhotoBase64.length >= 50
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RiderFaceAvatar(
                faceBase64 = facePhotoBase64,
                riderName = riderName,
                sizeDp = 64
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (hasPhoto) "3. Live Face Photo Captured ✓" else "3. Rider Face Photo (Mandatory)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (hasPhoto) MintSuccess else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Customers see your face photo on My Orders when you arrive to deliver.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onTakeSelfie,
                        enabled = !isProcessing && !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("rider_take_selfie_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Take Selfie", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onPickPhoto,
                        enabled = !isProcessing && !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("rider_pick_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
