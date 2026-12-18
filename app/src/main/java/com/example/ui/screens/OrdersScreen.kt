package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Order
import com.example.model.OrderReturnType
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.RefundStatus
import com.example.model.StorePaymentSettings
import com.example.ui.components.RiderFaceAvatar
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

private val quickReturnReasons = listOf(
    "Size / Fit issue",
    "Damaged / Defective",
    "Wrong item delivered",
    "Quality not as expected"
)

private val quickCancelReasons = listOf(
    "Changed my mind",
    "Ordered wrong item / size",
    "Delivery time too long",
    "Paid via wrong method"
)

@Composable
fun OrdersScreen(
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    customerDeliveryOtps: Map<String, String> = emptyMap(),
    onCancelOrder: (Order, String, String) -> Unit,
    onRequestRefund: (Order, String, String) -> Unit = { _, _, _ -> },
    onRequestReturn: (String, OrderReturnType, String) -> Unit = { _, _, _ -> },
    onOpenPaymentHistory: () -> Unit = {},
    onExploreCatalog: () -> Unit,
    onStatusMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var returnDialogOrder by remember { mutableStateOf<Order?>(null) }
    var cancelDialogOrder by remember { mutableStateOf<Order?>(null) }
    var refundDialogOrder by remember { mutableStateOf<Order?>(null) }

    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = ordersState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val orders = ordersState.data
            if (orders.isEmpty()) {
                Box(
                    modifier = modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(84.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("No Orders Yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Track your Trivokart orders here from Packing to Shipping and Delivery.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onExploreCatalog,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("orders_browse_button")
                            ) {
                                Text("Start Shopping")
                            }
                            OutlinedButton(
                                onClick = onOpenPaymentHistory,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("orders_empty_payment_history_button")
                            ) {
                                Text("Payment History")
                            }
                        }
                    }
                }
                return
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Orders (${orders.size})",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenPaymentHistory,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("orders_payment_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Payment History", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                item {
                    ScreenGuideBanner(
                        title = "Order Cancel, Refund & Delivery OTP Guide",
                        steps = listOf(
                            "Order cancel karne ke liye 'Cancel Order' dabayein (Placed / Packing status me). Agar UPI se pay kiya hai to apna Refund UPI ID wahi daalein.",
                            "Agar bina UPI ID daale cancel ho gaya, to neeche 'Request Refund / Add UPI ID' button ya upar 'Payment History' me jaakar claim karein.",
                            "Rider pickup confirm karte hi aapka 4-digit Doorstep Delivery OTP yahin orange box me dikh jaayega."
                        ),
                        testTag = "orders_guide_banner"
                    )
                }

                items(orders, key = { it.id }) { order ->
                    OrderTrackingCard(
                        order = order,
                        deliveryOtp = customerDeliveryOtps[order.id].orEmpty(),
                        isBusy = isBusy,
                        onOpenCancelDialog = { cancelDialogOrder = order },
                        onOpenRefundDialog = { refundDialogOrder = order },
                        onOpenReturnDialog = { returnDialogOrder = order },
                        onStatusMessage = onStatusMessage
                    )
                }
            }
        }
    }

    val targetCancelOrder = cancelDialogOrder
    if (targetCancelOrder != null) {
        CancelOrderRefundDialog(
            order = targetCancelOrder,
            isBusy = isBusy,
            onDismiss = { cancelDialogOrder = null },
            onConfirmCancel = { reason, refundUpiId ->
                onCancelOrder(targetCancelOrder, reason, refundUpiId)
                cancelDialogOrder = null
            }
        )
    }

    val targetRefundOrder = refundDialogOrder
    if (targetRefundOrder != null) {
        RequestCancellationRefundDialog(
            order = targetRefundOrder,
            isBusy = isBusy,
            onDismiss = { refundDialogOrder = null },
            onSubmit = { refundUpiId, note ->
                onRequestRefund(targetRefundOrder, refundUpiId, note)
                refundDialogOrder = null
            }
        )
    }

    val targetOrder = returnDialogOrder
    if (targetOrder != null) {
        ReturnReplacementDialog(
            order = targetOrder,
            isBusy = isBusy,
            onDismiss = { returnDialogOrder = null },
            onSubmit = { type, reason ->
                onRequestReturn(targetOrder.id, type, reason)
                returnDialogOrder = null
            }
        )
    }
}

@Composable
private fun OrderTrackingCard(
    order: Order,
    deliveryOtp: String,
    isBusy: Boolean,
    onOpenCancelDialog: () -> Unit,
    onOpenRefundDialog: () -> Unit,
    onOpenReturnDialog: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val status = OrderStatus.fromRaw(order.status)
    val payment = PaymentMethod.fromRaw(order.paymentMethod)
    val dateStr = formatOrderDate(order.createdAt)
    val paymentBadgeLabel = when (order.paymentStatus) {
        "PAID" -> "Paid"
        "UPI_VERIFY_PENDING" -> "UPI Verification Pending"
        "REFUNDED" -> "Refunded"
        else -> "Pay on Delivery"
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = when (status) {
                        OrderStatus.DELIVERED, OrderStatus.RETURN_COMPLETED -> MintContainer
                        OrderStatus.CANCELLED, OrderStatus.RETURN_REJECTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        OrderStatus.RETURN_REQUESTED, OrderStatus.REPLACEMENT_REQUESTED, OrderStatus.RETURN_APPROVED -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (status) {
                            OrderStatus.DELIVERED, OrderStatus.RETURN_COMPLETED -> MintSuccess
                            OrderStatus.CANCELLED, OrderStatus.RETURN_REJECTED -> MaterialTheme.colorScheme.error
                            OrderStatus.RETURN_REQUESTED, OrderStatus.REPLACEMENT_REQUESTED, OrderStatus.RETURN_APPROVED -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.primary
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 4-Step Order Tracking Stepper: Placed -> Packing -> Shipped -> Delivered
            if (status != OrderStatus.CANCELLED) {
                val trackerStep = if (status.isReturnLifecycle()) 3 else status.stepIndex
                OrderStageTracker(currentStep = trackerStep)
            }

            if (order.returnType.isNotBlank() || status.isReturnLifecycle()) {
                val typeLabel = OrderReturnType.fromRaw(order.returnType)?.label ?: "Return / Replacement"
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$typeLabel • ${status.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (order.returnReason.isNotBlank()) {
                            Text(
                                text = "Reason: ${order.returnReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (order.trackingNote.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = order.trackingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (order.courierPartner.isNotBlank() || order.awbNumber.isNotBlank() || order.estimatedDelivery.isNotBlank()) {
                Surface(
                    color = MintContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("order_courier_card_${order.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = "Courier Partner",
                                    tint = MintSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = order.courierPartner.ifBlank { "Trivokart Express" },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MintSuccess
                                    )
                                    if (order.estimatedDelivery.isNotBlank()) {
                                        Text(
                                            text = "Estimated Delivery: ${order.estimatedDelivery}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (order.awbNumber.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        copyTextToClipboard(context, "AWB Tracking Number", order.awbNumber)
                                        onStatusMessage("AWB ${order.awbNumber} copied!")
                                    },
                                    modifier = Modifier.size(48.dp).testTag("order_copy_awb_${order.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy AWB Number",
                                        tint = MintSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (order.awbNumber.isNotBlank()) {
                            Text(
                                text = "Tracking AWB: ${order.awbNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (order.assignedRiderName.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        RiderFaceAvatar(
                                            faceBase64 = order.assignedRiderFaceBase64,
                                            riderName = order.assignedRiderName,
                                            sizeDp = 50,
                                            modifier = Modifier.testTag("order_rider_avatar_${order.id}")
                                        )
                                        Column {
                                            Text(
                                                text = "Verified Rider: ${order.assignedRiderName}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (order.assignedRiderPhone.isNotBlank()) {
                                                Text(
                                                    text = order.assignedRiderPhone,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (order.assignedRiderFaceBase64.isNotBlank()) {
                                                Text(
                                                    text = "Match rider's face photo before handover",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MintSuccess
                                                )
                                            }
                                        }
                                    }
                                    if (order.assignedRiderPhone.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(order.assignedRiderPhone)}"))
                                                    )
                                                } catch (_: ActivityNotFoundException) {
                                                    onStatusMessage("No phone dialer available.")
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Call", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }

                        if (status == OrderStatus.SHIPPED && deliveryOtp.isNotBlank()) {
                            Surface(
                                color = AmberContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("order_delivery_otp_${order.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Pin,
                                        contentDescription = null,
                                        tint = AmberOnContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Doorstep Delivery OTP: $deliveryOtp",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberOnContainer
                                        )
                                        Text(
                                            text = "Unlocked on pickup confirmation! Share this 4-digit OTP only after matching your rider's face photo & parcel.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AmberOnContainer
                                        )
                                    }
                                }
                            }
                        } else if (status == OrderStatus.PACKING && order.assignedRiderEmail.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("order_otp_pending_pickup_${order.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Pin,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Rider ${order.assignedRiderName} assigned • Your 4-digit Delivery OTP unlocks here automatically as soon as the rider confirms parcel pickup.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (order.trackingUrl.startsWith("https://")) {
                            Button(
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(order.trackingUrl))
                                        )
                                    } catch (_: ActivityNotFoundException) {
                                        onStatusMessage("No browser app found to open live tracking.")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                modifier = Modifier.fillMaxWidth().testTag("order_track_live_${order.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Track Live Parcel")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Ordered Items
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                order.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.quantity}x ${item.productName} (${item.selectedSize}, ${item.selectedColor})",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatInr(item.priceInr * item.quantity),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (order.couponCode.isNotBlank() || order.discountInr > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (order.couponCode.isNotBlank()) "Promo ${order.couponCode}" else "Promo Discount",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintSuccess,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (order.discountInr > 0.0) "- ${formatInr(order.discountInr)}" else "Free Delivery",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${payment.label} • $paymentBadgeLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = when (order.paymentStatus) {
                            "PAID" -> MintSuccess
                            "UPI_VERIFY_PENDING" -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    if (order.upiTxnRef.isNotBlank()) {
                        Text(
                            text = "UTR: ${order.upiTxnRef}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Deliver to: ${order.shippingAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatInr(order.totalInr),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (status == OrderStatus.CANCELLED && order.cancelReason.isNotBlank()) {
                Text(
                    text = "Cancel Reason: ${order.cancelReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (payment == PaymentMethod.ONLINE &&
                (status == OrderStatus.CANCELLED ||
                    (order.refundStatus.isNotBlank() &&
                        order.refundStatus != RefundStatus.NONE.name &&
                        order.refundStatus != RefundStatus.NOT_REQUIRED.name))
            ) {
                val refundEnum = RefundStatus.fromRaw(order.refundStatus)
                val effectiveAmount = if (order.refundAmountInr > 0.0) order.refundAmountInr else order.totalInr
                val boxColor = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> MintContainer
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberContainer
                    RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                }
                val textColor = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> MintSuccess
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberOnContainer
                    RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
                val refundIcon = when (refundEnum) {
                    RefundStatus.REFUND_COMPLETED -> Icons.Rounded.CheckCircle
                    RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> Icons.Rounded.Schedule
                    else -> Icons.Rounded.ErrorOutline
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = boxColor,
                    modifier = Modifier.fillMaxWidth().testTag("order_refund_box_${order.id}")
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
                                tint = textColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Refund: ${refundEnum.label} • ${formatInr(effectiveAmount)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                        if (order.refundUpiId.isNotBlank()) {
                            Text(
                                text = "Refund UPI ID: ${order.refundUpiId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor
                            )
                        }
                        if (order.refundTxnRef.isNotBlank()) {
                            Text(
                                text = "Refund UTR Ref: ${order.refundTxnRef}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                        if (order.refundNote.isNotBlank()) {
                            Text(
                                text = order.refundNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor
                            )
                        }
                        if (refundEnum == RefundStatus.NONE ||
                            refundEnum == RefundStatus.NOT_REQUIRED ||
                            refundEnum == RefundStatus.REFUND_DECLINED ||
                            refundEnum == RefundStatus.REFUND_REQUESTED
                        ) {
                            Button(
                                onClick = onOpenRefundDialog,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.fillMaxWidth().testTag("order_request_refund_${order.id}")
                            ) {
                                Text(
                                    if (refundEnum == RefundStatus.REFUND_REQUESTED) {
                                        "Update Refund UPI ID"
                                    } else {
                                        "Request Refund / Add UPI ID"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (status == OrderStatus.PLACED || status == OrderStatus.PACKING) {
                OutlinedButton(
                    onClick = onOpenCancelDialog,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("order_cancel_button_${order.id}")
                ) {
                    Text("Cancel Order")
                }
            }

            if (status == OrderStatus.DELIVERED) {
                OutlinedButton(
                    onClick = onOpenReturnDialog,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_return_button_${order.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AssignmentReturn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Return / Replacement")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CancelOrderRefundDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmCancel: (reason: String, refundUpiId: String) -> Unit
) {
    val isOnline = order.paymentMethod == PaymentMethod.ONLINE.name
    var selectedReason by remember(order.id) { mutableStateOf(quickCancelReasons.first()) }
    var extraNote by remember(order.id) { mutableStateOf("") }
    var refundUpiId by remember(order.id) { mutableStateOf(order.refundUpiId) }

    val trimmedUpi = refundUpiId.trim()
    val upiValidOrBlank = trimmedUpi.isEmpty() || StorePaymentSettings.upiIdRegex.matches(trimmedUpi)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel Order #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select reason for cancellation:",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickCancelReasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason) }
                        )
                    }
                }

                OutlinedTextField(
                    value = extraNote,
                    onValueChange = { extraNote = it.take(160) },
                    label = { Text("Additional note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (isOnline) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MintContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Online UPI Refund (${formatInr(order.totalInr)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MintSuccess
                            )
                            Text(
                                text = "Enter your UPI ID now to send your refund request automatically, or submit it later from Payment History.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    OutlinedTextField(
                        value = refundUpiId,
                        onValueChange = { refundUpiId = it.take(80) },
                        label = { Text("Refund UPI ID (recommended)") },
                        placeholder = { Text("e.g. yourname@okicici") },
                        singleLine = true,
                        isError = !upiValidOrBlank,
                        modifier = Modifier.fillMaxWidth().testTag("cancel_refund_upi_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val combinedReason = if (extraNote.isBlank()) {
                        selectedReason
                    } else {
                        "$selectedReason — ${extraNote.trim()}"
                    }
                    onConfirmCancel(combinedReason, if (isOnline) trimmedUpi else "")
                },
                enabled = !isBusy && (!isOnline || upiValidOrBlank),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_cancel_order_button")
            ) {
                Text(
                    if (isOnline && trimmedUpi.isNotBlank()) "Cancel & Request Refund" else "Confirm Cancel"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Order")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReturnReplacementDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (OrderReturnType, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(OrderReturnType.REPLACEMENT) }
    var selectedReason by remember { mutableStateOf(quickReturnReasons.first()) }
    var extraDetails by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return or Replace #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose request type:",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrderReturnType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "Select reason:",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReturnReasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason) }
                        )
                    }
                }

                OutlinedTextField(
                    value = extraDetails,
                    onValueChange = { extraDetails = it },
                    label = { Text("Additional note (optional)") },
                    placeholder = { Text("Size needed, issue details...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val combinedReason = if (extraDetails.isBlank()) {
                        selectedReason
                    } else {
                        "$selectedReason — ${extraDetails.trim()}"
                    }
                    onSubmit(selectedType, combinedReason)
                },
                enabled = !isBusy
            ) {
                Text("Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun OrderStageTracker(currentStep: Int) {
    val stages = listOf(
        "Placed" to Icons.Rounded.ReceiptLong,
        "Packing" to Icons.Rounded.Inventory2,
        "Shipped" to Icons.Rounded.LocalShipping,
        "Delivered" to Icons.Rounded.CheckCircle
    )

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stages.forEachIndexed { index, (label, icon) ->
            val reached = index <= currentStep
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(
                                if (index == 0) Color.Transparent
                                else if (index <= currentStep) MintSuccess
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (reached) MintSuccess else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (index < currentStep) Icons.Rounded.Check else icon,
                                contentDescription = label,
                                tint = if (reached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(
                                if (index == stages.lastIndex) Color.Transparent
                                else if (index < currentStep) MintSuccess
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reached) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

private fun formatOrderDate(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}
