package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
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
import com.example.model.CustomerPaymentRecord
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.RefundStatus
import com.example.model.StorePaymentSettings
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private enum class PaymentHistoryFilter(val label: String) {
    ALL("All"),
    UPI("UPI Payments"),
    VERIFY_PENDING("Verify Pending"),
    COD("Cash on Delivery"),
    REFUNDS("Refunds")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPaymentHistoryScreen(
    paymentHistoryState: UiState<List<CustomerPaymentRecord>>,
    ordersState: UiState<List<Order>>,
    merchantUpiSettings: StorePaymentSettings?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRequestRefund: (Order, String, String) -> Unit,
    onGoToOrders: () -> Unit,
    onStatusMessage: (String) -> Unit = {}
) {
    var selectedFilter by remember { mutableStateOf(PaymentHistoryFilter.ALL) }
    var refundTargetOrder by remember { mutableStateOf<Order?>(null) }

    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
    val ordersById = remember(orders) { orders.associateBy { it.id } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("My Payment & Refund History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Customer UPI, UTR & Cancellation Refunds",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("payment_history_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (paymentHistoryState) {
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
                        text = paymentHistoryState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                val records = paymentHistoryState.data
                val filteredRecords = remember(records, selectedFilter) {
                    when (selectedFilter) {
                        PaymentHistoryFilter.ALL -> records
                        PaymentHistoryFilter.UPI -> records.filter { it.paymentMethod == PaymentMethod.ONLINE.name }
                        PaymentHistoryFilter.VERIFY_PENDING -> records.filter { it.paymentStatus == "UPI_VERIFY_PENDING" }
                        PaymentHistoryFilter.COD -> records.filter { it.paymentMethod == PaymentMethod.COD.name }
                        PaymentHistoryFilter.REFUNDS -> records.filter {
                            it.orderStatus == OrderStatus.CANCELLED.name ||
                                (it.refundStatus.isNotBlank() &&
                                    it.refundStatus != RefundStatus.NONE.name &&
                                    it.refundStatus != RefundStatus.NOT_REQUIRED.name)
                        }
                    }
                }

                val totalUpiSubmitted = remember(records) {
                    records.filter { it.paymentMethod == PaymentMethod.ONLINE.name && it.paymentStatus != "REFUNDED" }
                        .sumOf { it.amountInr }
                }
                val pendingVerifyCount = remember(records) {
                    records.count { it.paymentStatus == "UPI_VERIFY_PENDING" }
                }
                val totalRefunded = remember(records) {
                    records.filter { it.refundStatus == RefundStatus.REFUND_COMPLETED.name || it.paymentStatus == "REFUNDED" }
                        .sumOf { if (it.refundAmountInr > 0.0) it.refundAmountInr else it.amountInr }
                }
                val activeRefundRequests = remember(records) {
                    records.count {
                        it.refundStatus == RefundStatus.REFUND_REQUESTED.name ||
                            it.refundStatus == RefundStatus.REFUND_PROCESSING.name
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Trivokart Customer Ledger",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = "${records.size} total transactions • Live UTR & refund tracking",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PaymentMetricChip(
                                        label = "UPI Paid / Sent",
                                        value = formatInr(totalUpiSubmitted),
                                        modifier = Modifier.weight(1f)
                                    )
                                    PaymentMetricChip(
                                        label = "Verify Pending",
                                        value = "$pendingVerifyCount order(s)",
                                        modifier = Modifier.weight(1f)
                                    )
                                    PaymentMetricChip(
                                        label = "Refunded",
                                        value = formatInr(totalRefunded),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (activeRefundRequests > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "$activeRefundRequests cancellation refund(s) currently in progress.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        ScreenGuideBanner(
                            title = "UPI Verification & Refund Kaise Milega?",
                            steps = listOf(
                                "Har confirmed UPI order aur 12-digit UTR number yahin dikhta hai. Shuru me status 'UPI Verify Pending' hota hai jab tak CEO bank statement match nahi karta.",
                                "Order cancel karne par usi card me 'Request Cancellation Refund' button aata hai — is par tap karke apna UPI ID (e.g. name@ybl) submit karein.",
                                "CEO refund transfer karne ke baad yahan 'Refunded to UPI' aur official Refund UTR Ref update kar denge."
                            ),
                            testTag = "payment_history_guide_banner"
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PaymentHistoryFilter.entries) { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.testTag("payment_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }

                    if (filteredRecords.isEmpty()) {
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
                                        imageVector = Icons.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = if (records.isEmpty()) "No Payment History Yet" else "No matching transactions",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (records.isEmpty()) {
                                            "Your UPI payments, UTR references, Cash on Delivery bills, and cancellation refunds appear here automatically."
                                        } else {
                                            "Switch the filter above to see all your Trivokart payments."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedButton(onClick = onGoToOrders, shape = RoundedCornerShape(12.dp)) {
                                        Text("Open My Orders")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredRecords, key = { it.id.ifBlank { it.orderId } }) { record ->
                            val matchedOrder = ordersById[record.orderId]
                            CustomerPaymentHistoryCard(
                                record = record,
                                matchedOrder = matchedOrder,
                                fallbackMerchantUpi = merchantUpiSettings?.upiId.orEmpty(),
                                isBusy = isBusy,
                                onOpenRefundDialog = {
                                    if (matchedOrder != null) {
                                        refundTargetOrder = matchedOrder
                                    } else {
                                        onStatusMessage("Order record is still loading, please retry in a moment.")
                                    }
                                },
                                onGoToOrders = onGoToOrders,
                                onStatusMessage = onStatusMessage
                            )
                        }
                    }
                }
            }
        }
    }

    val targetOrder = refundTargetOrder
    if (targetOrder != null) {
        RequestCancellationRefundDialog(
            order = targetOrder,
            isBusy = isBusy,
            onDismiss = { refundTargetOrder = null },
            onSubmit = { refundUpiId, note ->
                onRequestRefund(targetOrder, refundUpiId, note)
                refundTargetOrder = null
            }
        )
    }
}

@Composable
private fun PaymentMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomerPaymentHistoryCard(
    record: CustomerPaymentRecord,
    matchedOrder: Order?,
    fallbackMerchantUpi: String,
    isBusy: Boolean,
    onOpenRefundDialog: () -> Unit,
    onGoToOrders: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isOnline = record.paymentMethod == PaymentMethod.ONLINE.name
    val effectiveOrderStatus = matchedOrder?.status ?: record.orderStatus
    val effectivePaymentStatus = matchedOrder?.paymentStatus ?: record.paymentStatus
    val effectiveRefundStatus = matchedOrder?.refundStatus?.ifBlank { record.refundStatus } ?: record.refundStatus
    val effectiveRefundUpi = matchedOrder?.refundUpiId?.ifBlank { record.refundUpiId } ?: record.refundUpiId
    val effectiveRefundTxn = matchedOrder?.refundTxnRef?.ifBlank { record.refundTxnRef } ?: record.refundTxnRef
    val effectiveRefundNote = matchedOrder?.refundNote?.ifBlank { record.refundNote } ?: record.refundNote
    val effectiveRefundAmount = (matchedOrder?.refundAmountInr ?: 0.0).takeIf { it > 0.0 }
        ?: record.refundAmountInr.takeIf { it > 0.0 }
        ?: record.amountInr
    val merchantUpi = record.merchantUpiId.ifBlank {
        matchedOrder?.merchantUpiId.orEmpty()
    }.ifBlank {
        if (isOnline) fallbackMerchantUpi else ""
    }
    val effectiveUtr = record.upiTxnRef.ifBlank { matchedOrder?.upiTxnRef.orEmpty() }

    val refundEnum = RefundStatus.fromRaw(effectiveRefundStatus)
    val orderEnum = OrderStatus.fromRaw(effectiveOrderStatus)

    val badgeContainerColor = when (effectivePaymentStatus) {
        "PAID", "REFUNDED" -> MintContainer
        "UPI_VERIFY_PENDING" -> AmberContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeTextColor = when (effectivePaymentStatus) {
        "PAID", "REFUNDED" -> MintSuccess
        "UPI_VERIFY_PENDING" -> AmberOnContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeLabel = when (effectivePaymentStatus) {
        "PAID" -> "Paid & Verified"
        "UPI_VERIFY_PENDING" -> "UPI Verify Pending"
        "REFUNDED" -> "Refunded"
        else -> "Cash on Delivery"
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_record_card_${record.orderId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title.ifBlank { "Trivokart Order #${record.orderShortId}" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Order #${record.orderShortId} • ${formatPaymentDate(record.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(record.amountInr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeContainerColor
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Rounded.CurrencyRupee else Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = record.paymentChannel.ifBlank { PaymentMethod.fromRaw(record.paymentMethod).label },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (orderEnum == OrderStatus.CANCELLED) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    }
                ) {
                    Text(
                        text = orderEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (orderEnum == OrderStatus.CANCELLED) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (isOnline && merchantUpi.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Paid to Merchant UPI ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = merchantUpi,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                copyTextToClipboard(context, "Merchant UPI ID", merchantUpi)
                                onStatusMessage("Merchant UPI $merchantUpi copied!")
                            },
                            modifier = Modifier.testTag("copy_merchant_upi_${record.orderId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Merchant UPI ID",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (effectiveUtr.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UTR / Transaction Ref: $effectiveUtr",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (effectivePaymentStatus == "UPI_VERIFY_PENDING") {
                            Text(
                                text = "Sent to Trivokart CEO for bank credit verification.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberOnContainer
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            copyTextToClipboard(context, "UPI UTR Reference", effectiveUtr)
                            onStatusMessage("UTR $effectiveUtr copied!")
                        },
                        modifier = Modifier.testTag("copy_utr_${record.orderId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy UTR Reference",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (record.cancelReason.isNotBlank() || matchedOrder?.cancelReason?.isNotBlank() == true) {
                val reason = matchedOrder?.cancelReason?.ifBlank { record.cancelReason } ?: record.cancelReason
                Text(
                    text = "Cancellation Reason: $reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Refund status card for cancelled or returned ONLINE orders
            val showRefundSection = isOnline && (
                orderEnum == OrderStatus.CANCELLED ||
                    (effectiveRefundStatus.isNotBlank() &&
                        effectiveRefundStatus != RefundStatus.NONE.name &&
                        effectiveRefundStatus != RefundStatus.NOT_REQUIRED.name)
                )

            if (showRefundSection) {
                val refundBoxColor = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> MintContainer
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberContainer
                    RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                }
                val refundTextColor = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> MintSuccess
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberOnContainer
                    RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
                val refundIcon = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> Icons.Rounded.CheckCircle
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> Icons.Rounded.Schedule
                    RefundStatus.REFUND_DECLINED -> Icons.Rounded.ErrorOutline
                    else -> Icons.Rounded.VerifiedUser
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = refundBoxColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_refund_card_${record.orderId}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = refundIcon,
                                contentDescription = null,
                                tint = refundTextColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Refund Status: ${refundEnum.label}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = refundTextColor
                            )
                        }

                        if (effectiveRefundStatus == RefundStatus.NONE.name || effectiveRefundStatus.isBlank()) {
                            Text(
                                text = "Order cancelled! Add your UPI ID below to claim your ${formatInr(effectiveRefundAmount)} cancellation refund.",
                                style = MaterialTheme.typography.bodySmall,
                                color = refundTextColor
                            )
                        } else {
                            Text(
                                text = "Refund Amount: ${formatInr(effectiveRefundAmount)}" +
                                    if (effectiveRefundUpi.isNotBlank()) " • To UPI: $effectiveRefundUpi" else "",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = refundTextColor
                            )
                        }

                        if (effectiveRefundTxn.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Refund UTR: $effectiveRefundTxn",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = refundTextColor,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        copyTextToClipboard(context, "Refund UTR", effectiveRefundTxn)
                                        onStatusMessage("Refund UTR $effectiveRefundTxn copied!")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Refund UTR",
                                        tint = refundTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (effectiveRefundNote.isNotBlank()) {
                            Text(
                                text = effectiveRefundNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = refundTextColor.copy(alpha = 0.9f)
                            )
                        }

                        val canClaimOrUpdateRefund = matchedOrder != null && (
                            refundEnum == RefundStatus.NONE ||
                                refundEnum == RefundStatus.NOT_REQUIRED ||
                                refundEnum == RefundStatus.REFUND_DECLINED ||
                                refundEnum == RefundStatus.REFUND_REQUESTED
                            )

                        if (canClaimOrUpdateRefund) {
                            Button(
                                onClick = onOpenRefundDialog,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payment_request_refund_${record.orderId}")
                            ) {
                                Text(
                                    if (refundEnum == RefundStatus.REFUND_REQUESTED) {
                                        "Update Refund UPI ID"
                                    } else {
                                        "Request Cancellation Refund (${formatInr(effectiveRefundAmount)})"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onGoToOrders,
                    modifier = Modifier.testTag("payment_view_order_${record.orderId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalShipping,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Track Order")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequestCancellationRefundDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (refundUpiId: String, note: String) -> Unit
) {
    var refundUpiId by remember(order.id) { mutableStateOf(order.refundUpiId) }
    var refundNote by remember(order.id) { mutableStateOf("") }
    val cleanUpi = refundUpiId.trim()
    val upiValid = StorePaymentSettings.upiIdRegex.matches(cleanUpi)
    val presetReasons = listOf("Order cancelled", "Wrong item / changed mind", "Duplicate UPI payment")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Refund • #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MintContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Refundable Amount: ${formatInr(order.totalInr)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MintSuccess
                        )
                        if (order.upiTxnRef.isNotBlank()) {
                            Text(
                                text = "Original Payment UTR: ${order.upiTxnRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSuccess
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = refundUpiId,
                    onValueChange = { refundUpiId = it.take(80) },
                    label = { Text("Your UPI ID to Receive Refund *") },
                    placeholder = { Text("e.g. yourname@okicici / 98xxxxxxxx@ybl") },
                    singleLine = true,
                    isError = refundUpiId.isNotBlank() && !upiValid,
                    modifier = Modifier.fillMaxWidth().testTag("refund_upi_input")
                )

                Text(
                    text = "Quick note:",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetReasons.forEach { preset ->
                        FilterChip(
                            selected = refundNote == preset,
                            onClick = { refundNote = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = refundNote,
                    onValueChange = { refundNote = it.take(200) },
                    label = { Text("Refund note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("refund_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(cleanUpi, refundNote.trim()) },
                enabled = !isBusy && upiValid,
                modifier = Modifier.testTag("refund_submit_button")
            ) {
                Text("Submit Refund Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatPaymentDate(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}
