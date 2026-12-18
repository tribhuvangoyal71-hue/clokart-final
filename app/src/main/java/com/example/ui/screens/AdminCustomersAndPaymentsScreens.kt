package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.RefundStatus
import com.example.model.UserProfile
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class CustomerAggregate(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val address: String,
    val city: String,
    val state: String,
    val pincode: String,
    val orders: List<Order>,
    val totalSpendInr: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCustomersScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    customersState: UiState<List<UserProfile>>,
    ordersState: UiState<List<Order>>,
    onBack: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee
    var searchQuery by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<CustomerAggregate?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Customers Directory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Private • CEO & Authorized Staff Only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_customers_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Customer directory and personal contact details are strictly hidden from customers. Only CEO $FOUNDER_NAME and active employees can view this page.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val profiles = (customersState as? UiState.Success)?.data ?: emptyList()
        val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

        val aggregates = remember(profiles, orders) {
            val ordersByUid = orders.groupBy { it.userId }
            val profileByUid = profiles.associateBy { it.userId.ifBlank { it.id } }
            val allUids = (profileByUid.keys + ordersByUid.keys).filter { it.isNotBlank() }.distinct()
            allUids.map { uid ->
                val profile = profileByUid[uid]
                val custOrders = (ordersByUid[uid] ?: emptyList()).sortedByDescending { it.createdAt?.seconds ?: 0L }
                val latestOrder = custOrders.firstOrNull()
                CustomerAggregate(
                    userId = uid,
                    fullName = profile?.fullName?.ifBlank { latestOrder?.customerName.orEmpty() }
                        ?: latestOrder?.customerName.orEmpty().ifBlank { "Trivokart Customer" },
                    email = profile?.email.orEmpty(),
                    phone = profile?.phone?.ifBlank { latestOrder?.customerPhone.orEmpty() }
                        ?: latestOrder?.customerPhone.orEmpty(),
                    address = profile?.formattedAddress()?.ifBlank { latestOrder?.shippingAddress.orEmpty() }
                        ?: latestOrder?.shippingAddress.orEmpty(),
                    city = profile?.city.orEmpty(),
                    state = profile?.state.orEmpty(),
                    pincode = profile?.pincode.orEmpty(),
                    orders = custOrders,
                    totalSpendInr = custOrders
                        .filter { it.status != OrderStatus.CANCELLED.name && it.paymentStatus != "REFUNDED" }
                        .sumOf { it.totalInr }
                )
            }.sortedByDescending { maxOf(it.orders.size.toDouble(), it.totalSpendInr / 1000.0) }
        }

        val filtered = remember(aggregates, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) aggregates
            else aggregates.filter {
                it.fullName.lowercase().contains(q) ||
                    it.phone.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.city.lowercase().contains(q) ||
                    it.pincode.lowercase().contains(q) ||
                    it.address.lowercase().contains(q)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenGuideBanner(
                    title = "How to Use Customers Directory",
                    steps = listOf(
                        "Search any customer by name, phone number, email, city, or pincode.",
                        "Tap any customer card to open their full address, phone dial button, and all orders with UPI/COD details.",
                        "Strict Privacy: Ordinary customers can never see this page or other customers' information."
                    ),
                    testTag = "admin_customers_guide"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMetricTile("Customers", aggregates.size.toString(), Modifier.weight(1f))
                    AdminMetricTile("Orders", orders.size.toString(), Modifier.weight(1f))
                    AdminMetricTile(
                        "Active Spend",
                        formatInr(aggregates.sumOf { it.totalSpendInr }),
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Customer Name, Phone, Email or Pincode") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_customers_search")
                )
            }

            if (customersState is UiState.Loading && aggregates.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                            Text("No Customers Found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Registered shoppers who complete phone verification or place an order appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.userId }) { customer ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCustomer = customer }
                            .testTag("admin_customer_card_${customer.userId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customer.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (customer.email.isNotBlank()) {
                                        Text(
                                            text = customer.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (customer.phone.isNotBlank()) {
                                        Text(
                                            text = customer.phone,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (customer.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(customer.phone)}"))
                                                )
                                            } catch (_: ActivityNotFoundException) {
                                                copyTextToClipboard(context, "Phone", customer.phone)
                                                onShowStatus("No dialer found; copied ${customer.phone}")
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_customer_call_${customer.userId}")
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call ${customer.fullName}", tint = MintSuccess)
                                    }
                                }
                            }
                            if (customer.address.isNotBlank()) {
                                Text(
                                    text = customer.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${customer.orders.size} Order(s) • Spend ${formatInr(customer.totalSpendInr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MintSuccess
                                )
                                Text(
                                    text = "Tap for full history →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val detail = selectedCustomer
    if (detail != null) {
        val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text(detail.fullName) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (detail.email.isNotBlank()) {
                                Text("Email: ${detail.email}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (detail.phone.isNotBlank()) {
                                Text("Phone: ${detail.phone}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            if (detail.address.isNotBlank()) {
                                Text("Address: ${detail.address}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Orders: ${detail.orders.size} • Net Spend: ${formatInr(detail.totalSpendInr)}", style = MaterialTheme.typography.labelMedium, color = MintSuccess)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detail.phone.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    copyTextToClipboard(context, "Customer Phone", detail.phone)
                                    onShowStatus("Copied ${detail.phone}")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy Phone", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (detail.address.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    copyTextToClipboard(context, "Customer Address", detail.address)
                                    onShowStatus("Copied full address")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy Address", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Text("Order History (${detail.orders.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (detail.orders.isEmpty()) {
                        Text("No orders placed yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        detail.orders.forEach { order ->
                            val dateStr = formatter.format(order.createdAt?.toDate() ?: Date())
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("#${order.id.takeLast(6).uppercase()} • ${OrderStatus.fromRaw(order.status).label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(formatInr(order.totalInr), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text("$dateStr • ${order.paymentMethod} (${order.paymentStatus})", style = MaterialTheme.typography.labelSmall)
                                    if (order.upiTxnRef.isNotBlank()) {
                                        Text("UTR: ${order.upiTxnRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    if (order.refundStatus.isNotBlank() && order.refundStatus != RefundStatus.NONE.name && order.refundStatus != RefundStatus.NOT_REQUIRED.name) {
                                        Text("Refund: ${RefundStatus.fromRaw(order.refundStatus).label}", style = MaterialTheme.typography.labelSmall, color = AmberOnContainer)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCustomer = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCustomerPaymentsScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onConfirmUpiPayment: (Order) -> Unit,
    onProcessRefund: (Order, RefundStatus, Double, String, String, Boolean) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee
    var selectedFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var refundTargetOrder by remember { mutableStateOf<Order?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Customer Payments & Refunds", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isFounder) "CEO Ledger • UPI Verification & Refunds" else "Staff View • Payment Tracking",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_payments_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Company-wide customer payments, UPI UTR verification, and refund processing are hidden from regular shoppers.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        when (ordersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(ordersState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val orders = ordersState.data
                val paidTotal = remember(orders) { orders.filter { it.paymentStatus == "PAID" }.sumOf { it.totalInr } }
                val upiPendingList = remember(orders) { orders.filter { it.paymentStatus == "UPI_VERIFY_PENDING" } }
                val refundClaimList = remember(orders) {
                    orders.filter {
                        it.paymentMethod == PaymentMethod.ONLINE.name &&
                            (it.status == OrderStatus.CANCELLED.name ||
                                (it.refundStatus.isNotBlank() &&
                                    it.refundStatus != RefundStatus.NONE.name &&
                                    it.refundStatus != RefundStatus.NOT_REQUIRED.name))
                    }
                }
                val codPendingList = remember(orders) {
                    orders.filter { it.paymentMethod == PaymentMethod.COD.name && it.paymentStatus != "PAID" && it.status != OrderStatus.CANCELLED.name }
                }

                val filtered = remember(orders, selectedFilter, searchQuery) {
                    val base = when (selectedFilter) {
                        "UPI_PENDING" -> upiPendingList
                        "REFUNDS" -> refundClaimList
                        "COD_PENDING" -> codPendingList
                        "PAID" -> orders.filter { it.paymentStatus == "PAID" }
                        else -> orders
                    }
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) base
                    else base.filter {
                        it.customerName.lowercase().contains(q) ||
                            it.customerPhone.lowercase().contains(q) ||
                            it.upiTxnRef.lowercase().contains(q) ||
                            it.refundTxnRef.lowercase().contains(q) ||
                            it.id.lowercase().contains(q)
                    }
                }
                val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScreenGuideBanner(
                            title = "Customer Payment, UPI UTR & Refund Guide",
                            steps = listOf(
                                "Every Real UPI & COD customer transaction appears here with UTR number, Merchant UPI ID, and Customer Phone.",
                                "When a customer pays by UPI and sees 'UPI_VERIFY_PENDING', check the UTR in your bank/UPI app and tap 'Confirm UPI Paid' (CEO only) — it turns PAID on customer history immediately.",
                                "For cancelled UPI orders, tap 'Process Refund' to send money back to the customer's Refund UPI ID and save the Refund UTR."
                            ),
                            testTag = "admin_payments_guide"
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminMetricTile("Paid Credit", formatInr(paidTotal), Modifier.weight(1f), highlightSuccess = true)
                            AdminMetricTile("UPI Verify", "${upiPendingList.size}", Modifier.weight(1f))
                            AdminMetricTile("Refunds", "${refundClaimList.size}", Modifier.weight(1f))
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search Order #, Customer Name, Phone or UTR") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_payments_search")
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chips = listOf(
                                "ALL" to "All (${orders.size})",
                                "UPI_PENDING" to "Verify UPI (${upiPendingList.size})",
                                "REFUNDS" to "Refunds (${refundClaimList.size})",
                                "COD_PENDING" to "COD Pending (${codPendingList.size})",
                                "PAID" to "Paid (${orders.count { it.paymentStatus == "PAID" }})"
                            )
                            items(chips) { (key, label) ->
                                FilterChip(
                                    selected = selectedFilter == key,
                                    onClick = { selectedFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Text("No Matching Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { order ->
                            val isPaid = order.paymentStatus == "PAID"
                            val isUpiVerify = order.paymentStatus == "UPI_VERIFY_PENDING"
                            val isRefunded = order.paymentStatus == "REFUNDED"
                            val dateStr = formatter.format(order.createdAt?.toDate() ?: Date())

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth().testTag("admin_payment_row_${order.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "#${order.id.takeLast(6).uppercase()} • ${order.customerName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "$dateStr • ${order.customerPhone}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatInr(order.totalInr),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isPaid) MintSuccess else MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = when {
                                                isPaid -> MintContainer
                                                isUpiVerify -> AmberContainer
                                                isRefunded -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ) {
                                            Text(
                                                text = "${order.paymentMethod} • ${order.paymentStatus}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    isPaid -> MintSuccess
                                                    isUpiVerify -> AmberOnContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = OrderStatus.fromRaw(order.status).label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (order.upiTxnRef.isNotBlank() || order.merchantUpiId.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    if (order.upiTxnRef.isNotBlank()) {
                                                        Text(
                                                            text = "Customer UTR: ${order.upiTxnRef}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                    if (order.merchantUpiId.isNotBlank()) {
                                                        Text(
                                                            text = "Paid To UPI: ${order.merchantUpiId}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                if (order.upiTxnRef.isNotBlank()) {
                                                    IconButton(
                                                        onClick = {
                                                            copyTextToClipboard(context, "Customer UTR", order.upiTxnRef)
                                                            onShowStatus("Copied UTR ${order.upiTxnRef}")
                                                        }
                                                    ) {
                                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UTR", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (isUpiVerify) {
                                        if (isFounder) {
                                            Button(
                                                onClick = { onConfirmUpiPayment(order) },
                                                enabled = !isBusy,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                                modifier = Modifier.fillMaxWidth().testTag("admin_confirm_upi_${order.id}")
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Verify UTR & Confirm UPI Paid")
                                            }
                                        } else {
                                            Text(
                                                text = "Pending CEO bank UTR verification before marking PAID.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberOnContainer
                                            )
                                        }
                                    }

                                    if (order.paymentMethod == PaymentMethod.ONLINE.name &&
                                        (order.status == OrderStatus.CANCELLED.name ||
                                            (order.refundStatus.isNotBlank() &&
                                                order.refundStatus != RefundStatus.NONE.name &&
                                                order.refundStatus != RefundStatus.NOT_REQUIRED.name))
                                    ) {
                                        if (isFounder) {
                                            CeoOrderRefundCard(
                                                order = order,
                                                isBusy = isBusy,
                                                onOpenProcessDialog = { refundTargetOrder = order },
                                                onShowStatus = onShowStatus
                                            )
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = AmberContainer.copy(alpha = 0.6f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = "Refund Status: ${RefundStatus.fromRaw(order.refundStatus).label}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AmberOnContainer
                                                    )
                                                    if (order.refundUpiId.isNotBlank()) {
                                                        Text("Refund UPI: ${order.refundUpiId}", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    if (order.refundTxnRef.isNotBlank()) {
                                                        Text("Refund UTR: ${order.refundTxnRef}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
        }
    }

    val targetRefund = refundTargetOrder
    if (targetRefund != null && isFounder) {
        CeoProcessRefundDialog(
            order = targetRefund,
            isBusy = isBusy,
            onDismiss = { refundTargetOrder = null },
            onSubmit = { targetStatus, amount, txnRef, note, restock ->
                onProcessRefund(targetRefund, targetStatus, amount, txnRef, note, restock)
                refundTargetOrder = null
            }
        )
    }
}

@Composable
fun StaffOnlyAccessDeniedBox(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AdminMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightSuccess: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlightSuccess) MintContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (highlightSuccess) MintSuccess.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlightSuccess) MintSuccess else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
