package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FOUNDER_NAME
import com.example.model.StorePaymentSettings
import com.example.model.Supplier
import com.example.model.SupplierPaymentMode
import com.example.model.SupplierTransaction
import com.example.model.SupplierTransactionType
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSuppliersScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    suppliersState: UiState<List<Supplier>>,
    transactionsState: UiState<List<SupplierTransaction>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveSupplier: (Supplier, () -> Unit) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit,
    onRecordTransaction: (
        supplier: Supplier,
        txnType: SupplierTransactionType,
        amountInr: Double,
        paymentMode: SupplierPaymentMode,
        referenceNo: String,
        notes: String,
        onSaved: () -> Unit
    ) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee

    var selectedSupplierFilterId by remember { mutableStateOf("ALL") }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showTxnDialog by remember { mutableStateOf(false) }
    var preselectedSupplierForTxn by remember { mutableStateOf<Supplier?>(null) }
    val suppliers = (suppliersState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Suppliers & Wholesale Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Private • Purchase Bills, Payments & Receipts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_suppliers_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (hasAccess) {
                        IconButton(
                            onClick = {
                                editingSupplier = null
                                showSupplierDialog = true
                            },
                            modifier = Modifier.testTag("admin_add_supplier_top")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Supplier")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Supplier contacts, wholesale bills, payments sent, and receipts are strictly restricted to CEO $FOUNDER_NAME and active staff.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()

        val filteredTxns = remember(transactions, selectedSupplierFilterId) {
            if (selectedSupplierFilterId == "ALL") transactions
            else transactions.filter { it.supplierId == selectedSupplierFilterId }
        }
        val totalBills = remember(filteredTxns) {
            filteredTxns.filter { it.txnType == SupplierTransactionType.PURCHASE_BILL.name }.sumOf { it.amountInr }
        }
        val totalPaid = remember(filteredTxns) {
            filteredTxns.filter { it.txnType == SupplierTransactionType.PAYMENT_SENT.name }.sumOf { it.amountInr }
        }
        val totalReceipts = remember(filteredTxns) {
            filteredTxns.filter { it.txnType == SupplierTransactionType.RECEIPT_RECEIVED.name }.sumOf { it.amountInr }
        }
        val netBalance = (totalBills - totalPaid - totalReceipts).coerceAtLeast(0.0)
        val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenGuideBanner(
                    title = "How to Use Suppliers & Receipts Page",
                    steps = listOf(
                        "Tap '+ Add Supplier' to save your wholesalers/factories with phone, UPI ID, GST & goods category.",
                        "Tap 'Record Bill / Payment / Receipt' to log stock invoices, UPI/bank payments sent to suppliers, or receipts received.",
                        "Tap any supplier card below to filter the ledger exclusively for that supplier."
                    ),
                    testTag = "admin_suppliers_guide"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminMetricTile("Purchase Bills", formatInr(totalBills), Modifier.weight(1f))
                        AdminMetricTile("Paid Out", formatInr(totalPaid), Modifier.weight(1f), highlightSuccess = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminMetricTile("Receipts / Credit", formatInr(totalReceipts), Modifier.weight(1f))
                        AdminMetricTile("Net Payable", formatInr(netBalance), Modifier.weight(1f))
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            editingSupplier = null
                            showSupplierDialog = true
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("admin_add_supplier_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Supplier", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            preselectedSupplierForTxn = suppliers.firstOrNull { it.id == selectedSupplierFilterId }
                                ?: suppliers.firstOrNull()
                            showTxnDialog = true
                        },
                        enabled = !isBusy && suppliers.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                        modifier = Modifier.weight(1f).testTag("admin_record_supplier_txn_button")
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Bill / Pay / Receipt", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            item {
                Text(
                    text = "Registered Suppliers (${suppliers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (suppliersState is UiState.Loading && suppliers.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (suppliers.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Factory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                            Text("No Suppliers Added Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Add your wholesalers or manufacturers above to start tracking bills, UPI payments, and receipts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSupplierFilterId == "ALL",
                                onClick = { selectedSupplierFilterId = "ALL" },
                                label = { Text("All Suppliers (${transactions.size})") }
                            )
                        }
                        items(suppliers, key = { "chip_${it.id}" }) { sup ->
                            val cnt = transactions.count { it.supplierId == sup.id }
                            FilterChip(
                                selected = selectedSupplierFilterId == sup.id,
                                onClick = { selectedSupplierFilterId = sup.id },
                                label = { Text("${sup.name} ($cnt)") }
                            )
                        }
                    }
                }

                items(suppliers, key = { it.id }) { sup ->
                    val isSelected = selectedSupplierFilterId == sup.id
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedSupplierFilterId = if (isSelected) "ALL" else sup.id
                            }
                            .testTag("admin_supplier_card_${sup.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sup.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val subtitle = listOf(sup.contactPerson, sup.phone, sup.categoryNote).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (subtitle.isNotBlank()) {
                                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (sup.upiId.isNotBlank() || sup.gstNumber.isNotBlank()) {
                                        Text(
                                            text = listOf(
                                                sup.upiId.takeIf { it.isNotBlank() }?.let { "UPI: $it" },
                                                sup.gstNumber.takeIf { it.isNotBlank() }?.let { "GST: $it" }
                                            ).filterNotNull().joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Row {
                                    if (sup.phone.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                try {
                                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(sup.phone)}")))
                                                } catch (_: ActivityNotFoundException) {
                                                    copyTextToClipboard(context, "Supplier Phone", sup.phone)
                                                    onShowStatus("Copied ${sup.phone}")
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = "Call ${sup.name}", tint = MintSuccess)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            editingSupplier = sup
                                            showSupplierDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${sup.name}", modifier = Modifier.size(18.dp))
                                    }
                                    if (isFounder) {
                                        IconButton(onClick = { onDeleteSupplier(sup) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete ${sup.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (sup.upiId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        copyTextToClipboard(context, "Supplier UPI", sup.upiId)
                                        onShowStatus("Copied Supplier UPI ${sup.upiId}")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy UPI: ${sup.upiId}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider()
                Text(
                    text = "Payments, Bills & Receipts History (${filteredTxns.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (filteredTxns.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            Text("No Supplier Transactions Recorded Yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                items(filteredTxns, key = { it.id }) { txn ->
                    val typeEnum = SupplierTransactionType.fromRaw(txn.txnType)
                    val dateStr = formatter.format(txn.createdAt?.toDate() ?: Date())
                    val isBill = typeEnum == SupplierTransactionType.PURCHASE_BILL
                    val badgeColor = when (typeEnum) {
                        SupplierTransactionType.PURCHASE_BILL -> AmberContainer
                        SupplierTransactionType.PAYMENT_SENT -> MintContainer
                        SupplierTransactionType.RECEIPT_RECEIVED -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val badgeTextColor = when (typeEnum) {
                        SupplierTransactionType.PURCHASE_BILL -> AmberOnContainer
                        SupplierTransactionType.PAYMENT_SENT -> MintSuccess
                        SupplierTransactionType.RECEIPT_RECEIVED -> MaterialTheme.colorScheme.primary
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().testTag("supplier_txn_${txn.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor) {
                                    Text(
                                        text = typeEnum.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeTextColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = formatInr(txn.amountInr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isBill) AmberOnContainer else MintSuccess
                                )
                            }
                            Text(
                                text = txn.supplierName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$dateStr • ${SupplierPaymentMode.fromRaw(txn.paymentMode).label}" +
                                    if (txn.referenceNo.isNotBlank()) " • Ref: ${txn.referenceNo}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (txn.notes.isNotBlank()) {
                                Text(txn.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupplierDialog) {
        AddOrEditSupplierDialog(
            initial = editingSupplier,
            isBusy = isBusy,
            onDismiss = { showSupplierDialog = false },
            onSave = { sup ->
                onSaveSupplier(sup) {
                    showSupplierDialog = false
                }
            }
        )
    }

    if (showTxnDialog && suppliers.isNotEmpty()) {
        RecordSupplierTxnDialog(
            suppliers = suppliers,
            initialSupplier = preselectedSupplierForTxn ?: suppliers.first(),
            isBusy = isBusy,
            onDismiss = { showTxnDialog = false },
            onSubmit = { sup, type, amt, mode, ref, notes ->
                onRecordTransaction(sup, type, amt, mode, ref, notes) {
                    showTxnDialog = false
                }
            }
        )
    }
}

@Composable
private fun AddOrEditSupplierDialog(
    initial: Supplier?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var contactPerson by remember(initial) { mutableStateOf(initial?.contactPerson ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var email by remember(initial) { mutableStateOf(initial?.email ?: "") }
    var upiId by remember(initial) { mutableStateOf(initial?.upiId ?: "") }
    var gstNumber by remember(initial) { mutableStateOf(initial?.gstNumber ?: "") }
    var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
    var categoryNote by remember(initial) { mutableStateOf(initial?.categoryNote ?: "") }

    val cleanUpi = upiId.trim()
    val upiValid = cleanUpi.isEmpty() || StorePaymentSettings.upiIdRegex.matches(cleanUpi)
    val valid = name.trim().length >= 2 && phone.trim().length >= 8 && upiValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Supplier / Wholesaler" else "Edit Supplier") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Supplier / Firm Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_form_name")
                )
                OutlinedTextField(
                    value = contactPerson,
                    onValueChange = { contactPerson = it.take(80) },
                    label = { Text("Contact Person Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("Phone Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_form_phone")
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it.take(80) },
                    label = { Text("Supplier Payment UPI ID") },
                    singleLine = true,
                    isError = !upiValid,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstNumber,
                    onValueChange = { gstNumber = it.uppercase().take(20) },
                    label = { Text("GST Number (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = categoryNote,
                    onValueChange = { categoryNote = it.take(100) },
                    label = { Text("Supplied Goods (e.g. Clothes, Watches)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(100) },
                    label = { Text("Email (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(220) },
                    label = { Text("Shop / Factory Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Supplier(
                            id = initial?.id ?: "",
                            name = name.trim(),
                            contactPerson = contactPerson.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            upiId = cleanUpi,
                            gstNumber = gstNumber.trim(),
                            address = address.trim(),
                            categoryNote = categoryNote.trim(),
                            active = initial?.active ?: true
                        )
                    )
                },
                enabled = !isBusy && valid,
                modifier = Modifier.testTag("supplier_form_save")
            ) {
                Text("Save Supplier")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordSupplierTxnDialog(
    suppliers: List<Supplier>,
    initialSupplier: Supplier,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Supplier, SupplierTransactionType, Double, SupplierPaymentMode, String, String) -> Unit
) {
    var selectedSupplierId by remember { mutableStateOf(initialSupplier.id) }
    var txnType by remember { mutableStateOf(SupplierTransactionType.PAYMENT_SENT) }
    var amountText by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf(SupplierPaymentMode.UPI_TRANSFER) }
    var referenceNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val selectedSupplier = suppliers.firstOrNull { it.id == selectedSupplierId } ?: initialSupplier
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val valid = parsedAmount > 0.0 && referenceNo.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Supplier Bill / Payment / Receipt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Supplier:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suppliers.forEach { sup ->
                        FilterChip(
                            selected = sup.id == selectedSupplierId,
                            onClick = { selectedSupplierId = sup.id },
                            label = { Text(sup.name) }
                        )
                    }
                }
                Text("Transaction Type:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupplierTransactionType.entries.forEach { item ->
                        FilterChip(
                            selected = txnType == item,
                            onClick = { txnType = item },
                            label = { Text(item.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(9) },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_txn_amount")
                )
                Text("Mode:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupplierPaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = referenceNo,
                    onValueChange = { referenceNo = it.take(80) },
                    label = { Text("Invoice No / UTR / Receipt Ref *") },
                    placeholder = { Text("e.g. INV-2026-08 or UTR4190...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_txn_ref")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Notes / Stock Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedSupplier,
                        txnType,
                        parsedAmount,
                        paymentMode,
                        referenceNo.trim(),
                        notes.trim()
                    )
                },
                enabled = !isBusy && valid,
                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                modifier = Modifier.testTag("supplier_txn_save")
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
