package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.LocationOn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CartItem
import com.example.model.PaymentMethod
import com.example.model.UserProfile
import com.example.ui.components.formatInr
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckoutScreen(
    cartItems: List<CartItem>,
    initialProfile: UserProfile?,
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onPlaceOrder: (UserProfile, PaymentMethod, String) -> Unit
) {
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

    var paymentMethod by remember { mutableStateOf(PaymentMethod.ONLINE) }
    var onlineChannel by remember { mutableStateOf("UPI") }

    val subtotal = cartItems.sumOf { it.priceInr * it.quantity }
    val deliveryFee = if (subtotal >= 999.0) 0.0 else 49.0
    val total = subtotal + deliveryFee

    val canSubmit = !isBusy &&
        cartItems.isNotEmpty() &&
        fullName.isNotBlank() &&
        phone.trim().length >= 5 &&
        addressLine.isNotBlank() &&
        city.isNotBlank() &&
        pincode.isNotBlank()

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

            // Section 2: Payment Method (Online & Cash on Delivery)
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

                    // Online Payment Option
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
                        Column(modifier = Modifier.padding(12.dp)) {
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
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 12.dp)
                                ) {
                                    listOf("UPI", "Card", "NetBanking").forEach { channel ->
                                        FilterChip(
                                            selected = onlineChannel == channel,
                                            onClick = { onlineChannel = channel },
                                            label = { Text(channel) }
                                        )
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
                            text = "Ready to place order via ${paymentMethod.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintSuccess
                        )
                    }
                }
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
                        onlineChannel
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
                            "Pay ${formatInr(total)} & Place Order"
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
