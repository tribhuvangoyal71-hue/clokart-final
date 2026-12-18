package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppGuideScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    isDeliveryRider: Boolean,
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenPaymentHistory: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenAiSupport: () -> Unit,
    onOpenDeliveryApp: () -> Unit,
    onOpenCustomers: () -> Unit = {},
    onOpenCustomerPayments: () -> Unit = {},
    onOpenEmployees: () -> Unit = {},
    onOpenSuppliers: () -> Unit = {},
    onOpenWarehouses: () -> Unit = {},
    onOpenRiders: () -> Unit = {},
    onOpenCeoVault: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Trivokart App Guide & Map", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Har feature ko kaise aur kahan se use karein",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("app_guide_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
                        Column {
                            Text(
                                text = "Complete Step-by-Step User Manual",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "Har button, UPI payment history, cancellation refund, delivery rider workflow aur AI support ki poori jaankari.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            item {
                GuideSectionCard(
                    icon = Icons.Rounded.Category,
                    title = "1. Categories & Multi-Angle Product Photos",
                    steps = listOf(
                        "Neeche 'Categories' tab dabayein -> Left side me vertical category list (Clothes, Watches, Electric, etc.) aur right side me uske products khulenge.",
                        "Kisi bhi product par tap karein -> Upar swipe karke ek hi product ke kai real angle photos dekhein.",
                        "Product details ke neeche scroll karne par same category ke aur baki Trivokart ke best products automatically dikhte hain."
                    ),
                    actionLabel = "Open Categories",
                    onAction = onOpenCategories
                )
            }

            item {
                GuideSectionCard(
                    icon = Icons.Rounded.Payments,
                    title = "2. UPI Payment Karne ke Baad History Kahan Dikhe?",
                    steps = listOf(
                        "Checkout par 'Pay via Real UPI' choose karein -> Apne GPay / PhonePe / Paytm se pay karke 12-digit UTR number enter karein aur 'Place Order' dabayein.",
                        "Payment History dekhne ke liye: Home screen par 'Payments & Refunds' card OR Profile -> 'Payment & Refund History' OR My Orders -> 'View Payment History' par tap karein.",
                        "Status meaning: 'UPI Verify Pending' ka matlab aapka UTR company ko mil gaya hai. Verification hote hi yeh 'PAID' ho jaata hai."
                    ),
                    actionLabel = "Open Payment & Refund History",
                    onAction = onOpenPaymentHistory
                )
            }

            item {
                GuideSectionCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "3. Order Cancel Karne ke Baad Refund Kaise Milega?",
                    steps = listOf(
                        "Neeche 'My Orders' tab me jaayein aur apne PLACED ya PACKING order par 'Cancel Order' dabayein.",
                        "Agar aapne UPI se payment kiya tha, to 'Your Refund UPI ID' (jaise yourname@okicici) zaroor bharein.",
                        "Agar aap pahle hi cancel kar chuke hain aur UPI ID nahi daala tha, to cancelled order card par 'Claim / Request Refund' button dabayein.",
                        "CEO aapke Refund UPI par paise wapas bhejkar Refund UTR update karenge, jise aap 'My Orders' aur 'Payment History' me live dekh sakte hain."
                    ),
                    actionLabel = "Open My Orders",
                    onAction = onOpenOrders
                )
            }

            item {
                GuideSectionCard(
                    icon = Icons.Rounded.SupportAgent,
                    title = "4. Live AI Customer Support (24x7 Loyalty Assistant)",
                    steps = listOf(
                        "Home screen par 'Trivokart AI Customer Support' par tap karein.",
                        "Aap apne UPI payments, pending verification, order cancellation refunds, delivery OTP, aur products ke baare me Hindi/Hinglish/English me kuch bhi pooch sakte hain.",
                        "AI sirf aapke aur store ke public data ka istemal karta hai — CEO Vault ya company profits bilkul private rehte hain."
                    ),
                    actionLabel = "Chat with Live AI Support",
                    onAction = onOpenAiSupport
                )
            }

            item {
                GuideSectionCard(
                    icon = Icons.Rounded.DirectionsBike,
                    title = "5. Delivery Riders & Random Bikers Guide (Outside CEO Vault)",
                    steps = listOf(
                        "Koi bhi biker Login screen par 'Trivokart Delivery' switch karke ya Profile -> 'Delivery Partner Portal' se join kar sakta hai.",
                        "Email + 10-digit Mobile + Live Face Selfie submit karein -> Company (CEO/Employee) ke dwara phone par mila 6-digit OTP daalte hi Rider account ban jaata hai.",
                        "Active Shift me Rider ko Pickup Warehouse address, Google Maps button (Warehouse & Customer dono ke liye), Customer SMS OTP aur 'Slide to Deliver' milta hai.",
                        "COD order deliver hone ke baad rider ka cash Company UPI ya Office Cash deposit ke zariye secure rehta hai."
                    ),
                    actionLabel = if (isDeliveryRider) "Open Active Delivery Shift" else "Open Delivery Partner Portal",
                    onAction = onOpenDeliveryApp
                )
            }

            if (isFounder || isAuthorizedEmployee) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MintContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MintSuccess)
                                Text(
                                    text = "Private Operations Map (CEO & Staff Only)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MintSuccess
                                )
                            }
                            Text(
                                text = "Customers ko yeh sections kabhi nahi dikhte. Har section ke liye alag dedicated page bana hai:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NavPillButton("Customers", Icons.Rounded.People, onOpenCustomers)
                                NavPillButton("Payments & Refunds", Icons.Rounded.Payments, onOpenCustomerPayments)
                                NavPillButton("Employees & Salary", Icons.Rounded.Badge, onOpenEmployees)
                                NavPillButton("Suppliers & Receipts", Icons.Rounded.Factory, onOpenSuppliers)
                                NavPillButton("Warehouses", Icons.Rounded.Warehouse, onOpenWarehouses)
                                NavPillButton("Delivery Riders", Icons.Rounded.DirectionsBike, onOpenRiders)
                                if (isFounder) {
                                    NavPillButton("CEO Command Center", Icons.Rounded.AdminPanelSettings, onOpenCeoVault)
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
private fun GuideSectionCard(
    icon: ImageVector,
    title: String,
    steps: List<String>,
    actionLabel: String,
    onAction: () -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    }
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            steps.forEachIndexed { idx, step ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun NavPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
