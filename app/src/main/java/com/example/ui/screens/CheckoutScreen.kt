package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.model.CartItem
import com.example.model.ClokartPromotions
import com.example.model.PaymentMethod
import com.example.model.StorePaymentSettings
import com.example.model.UserProfile
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    cartItems: List<CartItem>,
    initialProfile: UserProfile?,
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    isBusy: Boolean,
    appliedCouponCode: String = "",
    merchantUpiSettings: StorePaymentSettings? = null,
    onBack: () -> Unit,
    onPlaceOrder: (UserProfile, PaymentMethod, String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var fullName by remember { mutableStateOf(initialProfile?.fullName?.ifBlank { currentUserName } ?: currentUserName) }
    var phone by remember { mutableStateOf(initialProfile?.phone ?: "") }
    var addressLine by remember { mutableStateOf(initialProfile?.addressLine ?: "") }
    var city by remember { mutableStateOf(initialProfile?.city ?: "") }
    var state by remember { mutableStateOf(initialProfile?.state ?: "") }
    var pincode by remember { mutableStateOf(initialProfile?.pincode ?: "") }

    LaunchedEffect(initialProfile) {
        if (initialProfile != null) {
            if (fullName.isBlank()) fullName = initialProfile.fullName
            if (phone.isBlank()) phone = initialProfile.phone
            if (addressLine.isBlank()) addressLine = initialProfile.addressLine
            if (city.isBlank()) city = initialProfile.city
            if (state.isBlank()) state = initialProfile.state
            if (pincode.isBlank()) pincode = initialProfile.pincode
        }
    }

    val upiConfigured = merchantUpiSettings?.hasValidUpi() == true
    var paymentMethod by remember { mutableStateOf(if (upiConfigured) PaymentMethod.ONLINE else PaymentMethod.COD) }
    var onlineChannel by remember { mutableStateOf("GPay / UPI") }
    var upiTxnRef by remember { mutableStateOf("") }
    var upiPaidDirectly by remember { mutableStateOf(false) }
    var upiFeedback by remember { mutableStateOf<String?>(null) }

    val subtotal = cartItems.sumOf { it.priceInr * it.quantity }
    val pricing = ClokartPromotions.calculatePricing(subtotal, appliedCouponCode)
    val deliveryFee = pricing.deliveryFeeInr
    val total = pricing.totalInr

    val upiPaymentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val rawResponse = result.data?.getStringExtra("response").orEmpty()
        val parsedStatus = parseUpiField(rawResponse, "Status")
            .ifBlank { result.data?.getStringExtra("Status").orEmpty() }
            .trim()
            .uppercase(Locale.US)
        val parsedRef = parseUpiField(rawResponse, "txnRef")
            .ifBlank { parseUpiField(rawResponse, "ApprovalRefNo") }
            .ifBlank { parseUpiField(rawResponse, "txnId") }
            .trim()

        if (parsedRef.isNotBlank() && upiTxnRef.isBlank()) {
            upiTxnRef = parsedRef
        }

        when {
            result.resultCode == Activity.RESULT_OK && parsedStatus == "SUCCESS" -> {
                upiPaidDirectly = true
                upiFeedback = "UPI app returned SUCCESS! Tap 'Confirm UPI Order' — CEO will verify credit before dispatch."
            }
            parsedStatus == "SUBMITTED" || parsedStatus == "PENDING" -> {
                upiPaidDirectly = false
                upiFeedback = "UPI payment submitted. Enter 12-digit UTR below & place order for verification."
            }
            parsedStatus == "FAILURE" || parsedStatus == "FAILED" -> {
                upiPaidDirectly = false
                upiFeedback = "UPI payment failed or was cancelled. Retry or choose Cash on Delivery."
            }
            else -> {
                upiPaidDirectly = false
                upiFeedback = if (result.resultCode == Activity.RESULT_CANCELED) {
                    "UPI app closed before completion. If amount debited, enter UTR below."
                } else {
                    "If you completed payment in your UPI app, enter the 12-digit UTR ref below."
                }
            }
        }
    }

    val addressValid = fullName.isNotBlank() &&
        phone.trim().length >= 5 &&
        addressLine.isNotBlank() &&
        city.isNotBlank() &&
        pincode.isNotBlank()

    val onlinePaymentReady = if (paymentMethod == PaymentMethod.ONLINE) {
        upiConfigured && (upiPaidDirectly || upiTxnRef.trim().length >= 6)
    } else {
        true
    }

    val canSubmit = !isBusy && cartItems.isNotEmpty() && addressValid && onlinePaymentReady

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Delivery Address & Payment") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ScreenGuideBanner(
                title = "UPI Payment & UTR Guide",
                steps = listOf(
                    "'Open UPI App & Pay' dabakar GPay / PhonePe / Paytm se pay karein.",
                    "Agar paise bank se kat jaayein, apni UPI app ka 12-digit UTR number neeche likhkar 'Confirm UPI Order' zaroor dabayein.",
                    "Order place hote hi transaction turant 'My Payment & Refund History' aur 'My Orders' me dikhne lagega (shuru me UPI Verification Pending dikhega)."
                ),
                testTag = "checkout_guide_banner"
            )

            // Section 1: Customer Delivery Address
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Customer Delivery Details", style = MaterialTheme.typography.titleMedium)
                    }

                    Text(
                        text = "Signed in as $currentUserEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
                    )

                    OutlinedTextField(
                        value = addressLine,
                        onValueChange = { addressLine = it },
                        label = { Text("House / Flat / Street / Landmark") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("checkout_city_input")
                        )
                        OutlinedTextField(
                            value = pincode,
                            onValueChange = { pincode = it },
                            label = { Text("Pincode") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("checkout_pincode_input")
                        )
                    }

                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Section 2: Payment Method (Asli UPI Deep Link & Cash on Delivery)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Payment Method", style = MaterialTheme.typography.titleMedium)
                    }

                    // Real UPI Payment Option
                    Surface(
                        onClick = { paymentMethod = PaymentMethod.ONLINE },
                        shape = RoundedCornerShape(16.dp),
                        color = if (paymentMethod == PaymentMethod.ONLINE) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("payment_option_online")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = paymentMethod == PaymentMethod.ONLINE,
                                    onClick = { paymentMethod = PaymentMethod.ONLINE }
                                )
                                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(PaymentMethod.ONLINE.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        PaymentMethod.ONLINE.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (paymentMethod == PaymentMethod.ONLINE) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    listOf("GPay / UPI", "PhonePe", "Paytm", "BHIM").forEach { channel ->
                                        FilterChip(
                                            selected = onlineChannel == channel,
                                            onClick = { onlineChannel = channel },
                                            label = { Text(channel) }
                                        )
                                    }
                                }

                                if (upiConfigured && merchantUpiSettings != null) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = merchantUpiSettings.payeeName.ifBlank { "Trivokart Official" },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "UPI ID: ${merchantUpiSettings.upiId}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        copyTextToClipboard(
                                                            context,
                                                            "Trivokart UPI ID",
                                                            merchantUpiSettings.upiId
                                                        )
                                                        upiFeedback = "UPI ID ${merchantUpiSettings.upiId} copied!"
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copy UPI ID"
                                                    )
                                                }
                                            }

                                            if (merchantUpiSettings.merchantNote.isNotBlank()) {
                                                Text(
                                                    text = merchantUpiSettings.merchantNote,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    val txnRef = "TRV${System.currentTimeMillis()}"
                                                    val amountStr = String.format(Locale.US, "%.2f", total)
                                                    val upiUri = Uri.Builder()
                                                        .scheme("upi")
                                                        .authority("pay")
                                                        .appendQueryParameter("pa", merchantUpiSettings.upiId.trim())
                                                        .appendQueryParameter("pn", merchantUpiSettings.payeeName.ifBlank { "Trivokart" })
                                                        .appendQueryParameter("tr", txnRef)
                                                        .appendQueryParameter("tn", "Trivokart Order Payment")
                                                        .appendQueryParameter("am", amountStr)
                                                        .appendQueryParameter("cu", "INR")
                                                        .build()
                                                    val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                                    try {
                                                        upiPaymentLauncher.launch(intent)
                                                    } catch (_: ActivityNotFoundException) {
                                                        upiFeedback = "No UPI app detected on this device. Copy UPI ID above to pay & enter UTR, or choose Cash on Delivery."
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("launch_upi_app_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text("Open UPI App & Pay ${formatInr(total)}")
                                            }

                                            OutlinedTextField(
                                                value = upiTxnRef,
                                                onValueChange = { upiTxnRef = it },
                                                label = { Text("UPI UTR / Transaction Ref (min 6 chars)") },
                                                placeholder = { Text("e.g. 429108553129") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("checkout_utr_input")
                                            )

                                            if (upiFeedback != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (upiPaidDirectly) MintContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = upiFeedback!!,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (upiPaidDirectly) MintSuccess else MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Official Trivokart UPI ID abhi CEO ne configure nahi kiya hai. Kripya Cash on Delivery (COD) select karein.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cash on Delivery Option
                    Surface(
                        onClick = { paymentMethod = PaymentMethod.COD },
                        shape = RoundedCornerShape(16.dp),
                        color = if (paymentMethod == PaymentMethod.COD) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("payment_option_cod")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            RadioButton(
                                selected = paymentMethod == PaymentMethod.COD,
                                onClick = { paymentMethod = PaymentMethod.COD }
                            )
                            Icon(Icons.Rounded.Payments, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(PaymentMethod.COD.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    PaymentMethod.COD.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Order Summary
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Order Summary (${cartItems.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleMedium)
                    cartItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.quantity}x ${item.productName}",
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
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Delivery", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (deliveryFee == 0.0) "FREE" else formatInr(deliveryFee),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (deliveryFee == 0.0) MintSuccess else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (pricing.discountInr > 0.0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Coupon (${pricing.appliedCouponCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MintSuccess
                            )
                            Text(
                                text = "- ${formatInr(pricing.discountInr)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MintSuccess
                            )
                        }
                    } else if (pricing.appliedCouponCode == "FREESHIP") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Promo FREESHIP",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MintSuccess
                            )
                            Text(
                                text = "Free Delivery",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MintSuccess
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = formatInr(total),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (canSubmit) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MintContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSuccess)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (paymentMethod == PaymentMethod.ONLINE && upiPaidDirectly) {
                                "UPI app returned SUCCESS! Ready to reserve stock & submit for CEO verification."
                            } else if (paymentMethod == PaymentMethod.ONLINE) {
                                "UTR recorded! Ready to place order for CEO UPI verification."
                            } else {
                                "Ready to reserve stock & place COD order."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MintSuccess
                        )
                    }
                }
            } else if (paymentMethod == PaymentMethod.ONLINE && addressValid && upiConfigured && !onlinePaymentReady) {
                Text(
                    text = "Pay via UPI app above OR enter your 12-digit UTR number to confirm Real UPI order.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    onPlaceOrder(
                        UserProfile(
                            userId = currentUserId,
                            fullName = fullName.trim(),
                            email = currentUserEmail,
                            phone = phone.trim(),
                            addressLine = addressLine.trim(),
                            city = city.trim(),
                            state = state.trim(),
                            pincode = pincode.trim()
                        ),
                        paymentMethod,
                        onlineChannel,
                        upiTxnRef.trim(),
                        upiPaidDirectly
                    )
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("place_order_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (paymentMethod == PaymentMethod.ONLINE) {
                            "Confirm UPI Order (${formatInr(total)})"
                        } else {
                            "Place COD Order (${formatInr(total)})"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun parseUpiField(rawResponse: String, key: String): String {
    if (rawResponse.isBlank()) return ""
    return rawResponse.split("&")
        .mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) pair.substring(0, idx) to pair.substring(idx + 1) else null
        }
        .firstOrNull { (k, _) -> k.equals(key, ignoreCase = true) }
        ?.second
        .orEmpty()
}
