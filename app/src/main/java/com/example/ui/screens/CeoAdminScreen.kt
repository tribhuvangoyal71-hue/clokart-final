package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AdminSecurityConfig
import com.example.model.ClokartCatalog
import com.example.model.FOUNDER_EMAIL
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.Product
import com.example.ui.components.ProductVisualArtwork
import com.example.ui.components.encodeUriToCompressedBase64
import com.example.ui.components.formatInr
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CeoAdminScreen(
    isFounderAccount: Boolean,
    currentUserEmail: String,
    vaultUnlocked: Boolean,
    adminConfigLoaded: Boolean,
    adminSecurityConfig: AdminSecurityConfig?,
    adminProductsState: UiState<List<Product>>,
    adminOrdersState: UiState<List<Order>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onLoadConfig: () -> Unit,
    onSetupPassword: (String, String, String) -> Unit,
    onUnlockVault: (String, String) -> Unit,
    onLockVault: () -> Unit,
    onSaveProduct: (Product, () -> Unit) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onSeedCatalog: () -> Unit,
    onUpdateOrderStatus: (Order, OrderStatus, String) -> Unit
) {
    LaunchedEffect(Unit) {
        onLoadConfig()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("CEO Command Center", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Clokart • Founder $FOUNDER_NAME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ceo_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (vaultUnlocked) {
                        IconButton(onClick = onLockVault, modifier = Modifier.testTag("ceo_lock_button")) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock CEO Vault")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (vaultUnlocked && selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.testTag("ceo_add_product_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add New Product")
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                !isFounderAccount -> {
                    CeoAccessDeniedCard(currentUserEmail = currentUserEmail)
                }
                !adminConfigLoaded -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                !vaultUnlocked -> {
                    CeoSecurityGateScreen(
                        existingConfig = adminSecurityConfig,
                        isBusy = isBusy,
                        onSetupPassword = onSetupPassword,
                        onUnlock = onUnlockVault
                    )
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("Inventory") },
                                icon = { Icon(Icons.Rounded.Inventory, contentDescription = null) }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("Orders") },
                                icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) }
                            )
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                text = { Text("Security") },
                                icon = { Icon(Icons.Rounded.Security, contentDescription = null) }
                            )
                        }

                        when (selectedTab) {
                            0 -> CeoInventoryTab(
                                productsState = adminProductsState,
                                isBusy = isBusy,
                                onAddClick = {
                                    editingProduct = null
                                    showProductEditor = true
                                },
                                onEditProduct = { product ->
                                    editingProduct = product
                                    showProductEditor = true
                                },
                                onDeleteProduct = onDeleteProduct,
                                onSeedCatalog = onSeedCatalog
                            )
                            1 -> CeoOrdersTab(
                                ordersState = adminOrdersState,
                                isBusy = isBusy,
                                onUpdateOrderStatus = onUpdateOrderStatus
                            )
                            2 -> CeoSecurityTab(
                                productsState = adminProductsState,
                                ordersState = adminOrdersState,
                                isBusy = isBusy,
                                onUpdatePassword = onSetupPassword,
                                onLockVault = onLockVault
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProductEditor) {
        ProductEditorDialog(
            initialProduct = editingProduct,
            isBusy = isBusy,
            onDismiss = { showProductEditor = false },
            onSave = { product ->
                onSaveProduct(product) {
                    showProductEditor = false
                }
            }
        )
    }
}

@Composable
private fun CeoAccessDeniedCard(currentUserEmail: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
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
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = "Founder Access Only",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "The Clokart CEO Command Center is strictly locked to Founder $FOUNDER_NAME ($FOUNDER_EMAIL). You are currently signed in as $currentUserEmail.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CeoSecurityGateScreen(
    existingConfig: AdminSecurityConfig?,
    isBusy: Boolean,
    onSetupPassword: (String, String, String) -> Unit,
    onUnlock: (String, String) -> Unit
) {
    var ceoEmail by remember { mutableStateOf(existingConfig?.ceoEmail ?: FOUNDER_EMAIL) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val isFirstSetup = existingConfig == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isFirstSetup) "Create CEO Security Vault" else "CEO Security Login",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Exclusive control for $FOUNDER_NAME",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = if (isFirstSetup) {
                        "Set your private CEO Security Email & Master Password. Only you know this password to add/remove products, change prices, and manage Clokart orders."
                    } else {
                        "Enter your private CEO Security Email and Master Password to unlock full Clokart store controls."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = ceoEmail,
                    onValueChange = { ceoEmail = it },
                    label = { Text("CEO Security Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_email_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("CEO Master Security Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_password_input")
                )

                if (isFirstSetup) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Master Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ceo_confirm_password_input")
                    )
                }

                Button(
                    onClick = {
                        if (isFirstSetup) {
                            onSetupPassword(ceoEmail, password, confirmPassword)
                        } else {
                            onUnlock(ceoEmail, password)
                        }
                    },
                    enabled = !isBusy && ceoEmail.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("ceo_unlock_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isFirstSetup) "Save Password & Unlock Console" else "Unlock CEO Console")
                }
            }
        }
    }
}

@Composable
private fun CeoInventoryTab(
    productsState: UiState<List<Product>>,
    isBusy: Boolean,
    onAddClick: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onSeedCatalog: () -> Unit
) {
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }

    when (productsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = productsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val allProducts = productsState.data
            val filtered = remember(allProducts, selectedCategoryFilter) {
                if (selectedCategoryFilter == "ALL") allProducts
                else allProducts.filter { it.categoryId == selectedCategoryFilter }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Inventory Control (${allProducts.size} Products)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onAddClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Product")
                                }
                                OutlinedButton(
                                    onClick = onSeedCatalog,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Load Starter")
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategoryFilter == "ALL",
                                onClick = { selectedCategoryFilter = "ALL" },
                                label = { Text("All (${allProducts.size})") }
                            )
                        }
                        items(ClokartCatalog.categories) { cat ->
                            FilterChip(
                                selected = selectedCategoryFilter == cat.id,
                                onClick = { selectedCategoryFilter = cat.id },
                                label = { Text(cat.shortTitle) }
                            )
                        }
                    }
                }

                items(filtered, key = { it.id }) { product ->
                    val cat = ClokartCatalog.categoryById(product.categoryId)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductVisualArtwork(
                                categoryId = product.categoryId,
                                imageBase64 = product.imageBase64,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                iconSizeDp = 24
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${cat.shortTitle} • ${product.subCategory}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cat.accentColor
                                )
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatInr(product.priceInr)} • Stock: ${product.stockCount} • ${if (product.active) "Live" else "Hidden"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onEditProduct(product) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${product.name}", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteProduct(product) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove ${product.name}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CeoOrdersTab(
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    onUpdateOrderStatus: (Order, OrderStatus, String) -> Unit
) {
    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = ordersState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val orders = ordersState.data
            if (orders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No customer orders placed yet.", style = MaterialTheme.typography.titleMedium)
                }
                return
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(orders, key = { it.id }) { order ->
                    val status = OrderStatus.fromRaw(order.status)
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
                                text = "Current Status: ${status.label} • Payment: ${order.paymentMethod} (${order.paymentStatus})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status == OrderStatus.DELIVERED) MintSuccess else MaterialTheme.colorScheme.primary
                            )

                            if (status != OrderStatus.CANCELLED) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        OrderStatus.PACKING to "Mark Packing",
                                        OrderStatus.SHIPPED to "Mark Shipped",
                                        OrderStatus.DELIVERED to "Mark Delivered"
                                    ).forEach { (targetStatus, btnLabel) ->
                                        val isCurrent = status == targetStatus
                                        OutlinedButton(
                                            onClick = {
                                                val note = when (targetStatus) {
                                                    OrderStatus.PACKING -> "Packed & quality checked by Clokart team"
                                                    OrderStatus.SHIPPED -> "Shipped via Clokart Express Courier"
                                                    OrderStatus.DELIVERED -> "Delivered successfully to customer"
                                                    else -> "Updated by Clokart CEO"
                                                }
                                                onUpdateOrderStatus(order, targetStatus, note)
                                            },
                                            enabled = !isBusy && !isCurrent,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(btnLabel, style = MaterialTheme.typography.labelSmall)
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

@Composable
private fun CeoSecurityTab(
    productsState: UiState<List<Product>>,
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    onUpdatePassword: (String, String, String) -> Unit,
    onLockVault: () -> Unit
) {
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()
    val totalRevenue = orders.filter { it.status != OrderStatus.CANCELLED.name }.sumOf { it.totalInr }

    var newEmail by remember { mutableStateOf(FOUNDER_EMAIL) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Products", products.size.toString(), Modifier.weight(1f))
            StatCard("Orders", orders.size.toString(), Modifier.weight(1f))
            StatCard("Sales", formatInr(totalRevenue), Modifier.weight(1f))
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Update CEO Security Credentials", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = { Text("CEO Security Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Master Password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm New Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onUpdatePassword(newEmail, newPassword, confirmPassword)
                        newPassword = ""
                        confirmPassword = ""
                    },
                    enabled = !isBusy && newPassword.length >= 6 && newPassword == confirmPassword,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Update CEO Password")
                }
            }
        }

        OutlinedButton(
            onClick = onLockVault,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Lock CEO Console")
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MintContainer),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MintSuccess, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initialProduct: Product?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf(initialProduct?.categoryId ?: ClokartCatalog.categories.first().id) }
    val selectedCategory = remember(selectedCategoryId) { ClokartCatalog.categoryById(selectedCategoryId) }

    var name by remember { mutableStateOf(initialProduct?.name ?: "") }
    var description by remember { mutableStateOf(initialProduct?.description ?: "") }
    var subCategory by remember { mutableStateOf(initialProduct?.subCategory ?: selectedCategory.subCategories.first()) }
    var priceText by remember { mutableStateOf(initialProduct?.priceInr?.toInt()?.toString() ?: "") }
    var mrpText by remember { mutableStateOf(initialProduct?.originalPriceInr?.toInt()?.toString() ?: "") }
    var stockText by remember { mutableStateOf(initialProduct?.stockCount?.toString() ?: "25") }
    var sizesText by remember { mutableStateOf((initialProduct?.sizes ?: selectedCategory.defaultSizes).joinToString(", ")) }
    var colorsText by remember { mutableStateOf((initialProduct?.colors ?: selectedCategory.defaultColors).joinToString(", ")) }
    var designsText by remember { mutableStateOf((initialProduct?.designs ?: selectedCategory.defaultDesigns).joinToString(", ")) }
    var featured by remember { mutableStateOf(initialProduct?.featured ?: false) }
    var active by remember { mutableStateOf(initialProduct?.active ?: true) }
    var imageBase64 by remember { mutableStateOf(initialProduct?.imageBase64 ?: "") }
    var isProcessingImage by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf<String?>(null) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingImage = true
            imageError = null
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    encodeUriToCompressedBase64(context, uri)
                }
                if (encoded != null) {
                    imageBase64 = encoded
                } else {
                    imageError = "Could not load selected image. Please try another photo."
                }
                isProcessingImage = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProduct == null) "Add New Product" else "Edit Product & Price") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        ProductVisualArtwork(
                            categoryId = selectedCategoryId,
                            imageBase64 = imageBase64,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            iconSizeDp = 30
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (imageBase64.isNotBlank()) "Product Photo Added" else "Product Picture",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isProcessingImage && !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("editor_upload_photo_button")
                                ) {
                                    if (isProcessingImage) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (imageBase64.isNotBlank()) "Change Photo" else "Upload Picture")
                                }
                                if (imageBase64.isNotBlank()) {
                                    IconButton(
                                        onClick = { imageBase64 = "" },
                                        enabled = !isProcessingImage && !isBusy,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("editor_remove_photo_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            if (imageError != null) {
                                Text(
                                    text = imageError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = categoryDropdownExpanded,
                    onExpandedChange = { categoryDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory.title,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category (10 Types)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false }
                    ) {
                        ClokartCatalog.categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.title) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    subCategory = cat.subCategories.first()
                                    if (initialProduct == null) {
                                        sizesText = cat.defaultSizes.joinToString(", ")
                                        colorsText = cat.defaultColors.joinToString(", ")
                                        designsText = cat.defaultDesigns.joinToString(", ")
                                    }
                                    categoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subCategory,
                    onValueChange = { subCategory = it },
                    label = { Text("Subcategory (e.g. ${selectedCategory.subCategories.first()})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_product_name")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Selling Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("editor_product_price")
                    )
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it },
                        label = { Text("MRP (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it },
                    label = { Text("Stock Count") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Product Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = sizesText,
                    onValueChange = { sizesText = it },
                    label = { Text("Sizes (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = colorsText,
                    onValueChange = { colorsText = it },
                    label = { Text("Colors (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = designsText,
                    onValueChange = { designsText = it },
                    label = { Text("Designs / Styles (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = featured, onCheckedChange = { featured = it })
                    Text("Feature on Home Screen", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Visible to Customers (Active)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val parsedMrp = (mrpText.toDoubleOrNull() ?: parsedPrice).coerceAtLeast(parsedPrice)
                    val parsedStock = (stockText.toLongOrNull() ?: 10L).coerceAtLeast(0L)
                    onSave(
                        Product(
                            id = initialProduct?.id ?: "",
                            name = name.trim(),
                            description = description.trim(),
                            categoryId = selectedCategoryId,
                            subCategory = subCategory.trim().ifBlank { selectedCategory.subCategories.first() },
                            priceInr = parsedPrice,
                            originalPriceInr = parsedMrp,
                            sizes = sizesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Standard") },
                            colors = colorsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Default") },
                            designs = designsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Classic") },
                            stockCount = parsedStock,
                            active = active,
                            featured = featured,
                            imageKey = selectedCategoryId,
                            imageBase64 = imageBase64,
                            createdBy = initialProduct?.createdBy ?: ""
                        )
                    )
                },
                enabled = !isBusy && !isProcessingImage && name.trim().length >= 2 && parsedPrice > 0.0,
                modifier = Modifier.testTag("editor_save_product_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
