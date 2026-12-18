package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FOUNDER_NAME
import com.example.model.SalaryEntryType
import com.example.model.SalaryPaymentMode
import com.example.model.SalaryPayout
import com.example.model.StaffEmployee
import com.example.model.StaffRole
import com.example.model.StorePaymentSettings
import com.example.ui.components.ScreenGuideBanner
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.decodeBase64ToImageBitmap
import com.example.ui.components.encodeUriToCompressedBase64
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun EmployeeAvatarPhoto(
    photoBase64: String,
    employeeName: String,
    sizeDp: Int = 52,
    modifier: Modifier = Modifier
) {
    val decoded = remember(photoBase64) { decodeBase64ToImageBitmap(photoBase64) }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = modifier.size(sizeDp.dp)
    ) {
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentDescription = "Photo of $employeeName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                val initials = employeeName.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                if (initials.isNotBlank()) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = employeeName,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEmployeesDirectoryScreen(
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    staffEmployeesState: UiState<List<StaffEmployee>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenEmployeeDetail: (String) -> Unit,
    onSaveEmployee: (
        name: String,
        email: String,
        phone: String,
        role: StaffRole,
        active: Boolean,
        upiId: String,
        photoBase64: String,
        monthlySalaryInr: Double,
        departmentNote: String
    ) -> Unit,
    onToggleEmployeeActive: (StaffEmployee) -> Unit,
    onDeleteEmployee: (StaffEmployee) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee
    var searchQuery by remember { mutableStateOf("") }
    var editingEmployee by remember { mutableStateOf<StaffEmployee?>(null) }
    var showEmployeeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Office Employees Directory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Private • Tap any profile for Salary & Receipts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_employees_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isFounder) {
                        IconButton(
                            onClick = {
                                editingEmployee = null
                                showEmployeeDialog = true
                            },
                            modifier = Modifier.testTag("admin_add_employee_top")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = "Add Employee")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Employee directory, phone numbers, Gmail IDs, and salary ledgers are strictly private to CEO $FOUNDER_NAME and authorized staff.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val employees = (staffEmployeesState as? UiState.Success)?.data ?: emptyList()
        val filtered = remember(employees, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) employees
            else employees.filter {
                it.name.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.phone.lowercase().contains(q) ||
                    StaffRole.fromRaw(it.role).label.lowercase().contains(q) ||
                    it.departmentNote.lowercase().contains(q)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenGuideBanner(
                    title = "How to Use Office Employees & Salary Ledger",
                    steps = listOf(
                        "Add each employee with Photo, Full Name, Phone, Verified Gmail, Role, UPI ID, and Monthly Salary (CEO only).",
                        "Tap any employee card to open their dedicated Salary, Bonus, Advance & Receipt Ledger page.",
                        "Non-CEO employees can view the team directory and inspect/confirm only their own salary receipts."
                    ),
                    testTag = "admin_employees_guide"
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminMetricTile("Total Staff", employees.size.toString(), Modifier.weight(1f))
                    AdminMetricTile("Active", employees.count { it.active }.toString(), Modifier.weight(1f), highlightSuccess = true)
                    AdminMetricTile(
                        "Monthly Payroll",
                        formatInr(employees.filter { it.active }.sumOf { it.monthlySalaryInr }),
                        Modifier.weight(1f)
                    )
                }
            }

            if (isFounder) {
                item {
                    Button(
                        onClick = {
                            editingEmployee = null
                            showEmployeeDialog = true
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_employee_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add New Office Employee (Photo, Phone, Gmail, Salary)")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Employee by Name, Email, Phone or Role") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_employees_search")
                )
            }

            when (staffEmployeesState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(staffEmployeesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Text("No Employees Listed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Add your office managers, dispatchers, and finance staff above so they can log in and manage operations.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.email }) { emp ->
                            val role = StaffRole.fromRaw(emp.role)
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenEmployeeDetail(emp.email) }
                                    .testTag("admin_employee_card_${emp.email}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        EmployeeAvatarPhoto(
                                            photoBase64 = emp.photoBase64,
                                            employeeName = emp.name,
                                            sizeDp = 54
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = emp.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (emp.active) MintContainer else MaterialTheme.colorScheme.errorContainer
                                                ) {
                                                    Text(
                                                        text = if (emp.active) "ACTIVE" else "PAUSED",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (emp.active) MintSuccess else MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = role.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${emp.email} • ${emp.phone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (emp.monthlySalaryInr > 0.0 || emp.upiId.isNotBlank()) {
                                                Text(
                                                    text = buildString {
                                                        if (emp.monthlySalaryInr > 0.0) append("Base Salary: ${formatInr(emp.monthlySalaryInr)}/mo")
                                                        if (emp.upiId.isNotBlank()) {
                                                            if (isNotEmpty()) append(" • ")
                                                            append("UPI: ${emp.upiId}")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MintSuccess,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        if (emp.phone.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(emp.phone)}"))
                                                        )
                                                    } catch (_: ActivityNotFoundException) {
                                                        copyTextToClipboard(context, "Phone", emp.phone)
                                                        onShowStatus("No dialer app; copied ${emp.phone}")
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Call, contentDescription = "Call ${emp.name}", tint = MintSuccess)
                                            }
                                        }
                                    }

                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tap profile to open Salary & Receipts →",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isFounder) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        editingEmployee = emp
                                                        showEmployeeDialog = true
                                                    },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${emp.name}", modifier = Modifier.size(18.dp))
                                                }
                                                Switch(
                                                    checked = emp.active,
                                                    onCheckedChange = { onToggleEmployeeActive(emp) },
                                                    enabled = !isBusy
                                                )
                                                IconButton(
                                                    onClick = { onDeleteEmployee(emp) },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete ${emp.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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

    if (showEmployeeDialog && isFounder) {
        AddOrEditEmployeeDialog(
            initial = editingEmployee,
            isBusy = isBusy,
            onDismiss = { showEmployeeDialog = false },
            onSave = { name, email, phone, role, active, upiId, photoBase64, monthlySalary, deptNote ->
                onSaveEmployee(name, email, phone, role, active, upiId, photoBase64, monthlySalary, deptNote)
                showEmployeeDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEmployeeDetailScreen(
    employeeEmailParam: String,
    currentUserEmail: String,
    isFounder: Boolean,
    isAuthorizedEmployee: Boolean,
    staffEmployeesState: UiState<List<StaffEmployee>>,
    adminSalaryPayoutsState: UiState<List<SalaryPayout>>,
    mySalaryPayoutsState: UiState<List<SalaryPayout>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveEmployee: (
        name: String,
        email: String,
        phone: String,
        role: StaffRole,
        active: Boolean,
        upiId: String,
        photoBase64: String,
        monthlySalaryInr: Double,
        departmentNote: String
    ) -> Unit,
    onRecordSalaryOrReceipt: (
        employee: StaffEmployee,
        salaryMonth: String,
        baseSalaryInr: Double,
        bonusInr: Double,
        deductionInr: Double,
        paymentMode: SalaryPaymentMode,
        transactionRef: String,
        employeeUpiId: String,
        notes: String,
        entryType: SalaryEntryType,
        onDone: () -> Unit
    ) -> Unit,
    onConfirmSalaryReceipt: (SalaryPayout) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = isFounder || isAuthorizedEmployee
    val targetEmailClean = employeeEmailParam.trim().lowercase()
    val employees = (staffEmployeesState as? UiState.Success)?.data ?: emptyList()
    val employee = remember(employees, targetEmailClean) {
        employees.firstOrNull { it.email.trim().lowercase() == targetEmailClean }
    }
    val isViewingOwnLedger = !isFounder && currentUserEmail.trim().lowercase() == targetEmailClean
    val canViewLedger = isFounder || isViewingOwnLedger

    var showEditDialog by remember { mutableStateOf(false) }
    var showPayEntryDialog by remember { mutableStateOf(false) }
    var selectedTypeFilter by remember { mutableStateOf("ALL") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = employee?.name?.ifBlank { targetEmailClean } ?: "Employee Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Profile, Salary & Payment/Receipt Ledger",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_employee_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            StaffOnlyAccessDeniedBox(
                title = "Management Access Only",
                subtitle = "Employee details and salary ledgers are strictly private to CEO $FOUNDER_NAME and authorized staff.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val allEntries: List<SalaryPayout> = when {
            isFounder -> ((adminSalaryPayoutsState as? UiState.Success)?.data ?: emptyList())
                .filter { it.employeeEmail.trim().lowercase() == targetEmailClean }
            isViewingOwnLedger -> (mySalaryPayoutsState as? UiState.Success)?.data ?: emptyList()
            else -> emptyList()
        }
        val filteredEntries = remember(allEntries, selectedTypeFilter) {
            if (selectedTypeFilter == "ALL") allEntries
            else allEntries.filter { it.entryType == selectedTypeFilter }
        }
        val totalDisbursed = remember(allEntries) { allEntries.sumOf { it.netPaidInr } }
        val confirmedCount = remember(allEntries) { allEntries.count { it.status == "CONFIRMED_BY_EMPLOYEE" } }
        val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Employee Profile Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            EmployeeAvatarPhoto(
                                photoBase64 = employee?.photoBase64.orEmpty(),
                                employeeName = employee?.name ?: targetEmailClean,
                                sizeDp = 72
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = employee?.name ?: targetEmailClean,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = employee?.let { StaffRole.fromRaw(it.role).label } ?: "Staff Member",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = employee?.email ?: targetEmailClean,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!employee?.phone.isNullOrBlank()) {
                                    Text(
                                        text = "Mobile: ${employee?.phone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (employee != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Base Monthly Salary: ${if (employee.monthlySalaryInr > 0.0) formatInr(employee.monthlySalaryInr) else "Not set"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MintSuccess
                                    )
                                    Text(
                                        text = "Salary UPI ID: ${employee.upiId.ifBlank { "Not saved" }}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (employee.departmentNote.isNotBlank()) {
                                        Text(
                                            text = "Department / Responsibilities: ${employee.departmentNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!employee?.phone.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val phone = employee!!.phone
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
                                        } catch (_: ActivityNotFoundException) {
                                            copyTextToClipboard(context, "Phone", phone)
                                            onShowStatus("Copied $phone")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Call")
                                }
                            }
                            if (isFounder && employee != null) {
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("admin_employee_detail_edit")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit Info")
                                }
                            }
                        }

                        if (isFounder && employee != null) {
                            Button(
                                onClick = { showPayEntryDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                modifier = Modifier.fillMaxWidth().testTag("admin_employee_add_ledger_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Salary, Bonus, Advance or Receipt Entry")
                            }
                        }
                    }
                }
            }

            if (!canViewLedger) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            Text("Confidential Payroll Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Salary payouts, bonuses, and payment receipts for ${employee?.name ?: targetEmailClean} are visible only to CEO $FOUNDER_NAME and the employee themselves.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminMetricTile("Total Paid", formatInr(totalDisbursed), Modifier.weight(1f), highlightSuccess = true)
                        AdminMetricTile("Entries", "${allEntries.size}", Modifier.weight(1f))
                        AdminMetricTile("Confirmed", "$confirmedCount", Modifier.weight(1f))
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedTypeFilter == "ALL",
                                onClick = { selectedTypeFilter = "ALL" },
                                label = { Text("All (${allEntries.size})") }
                            )
                        }
                        items(SalaryEntryType.entries) { entryType ->
                            val count = allEntries.count { it.entryType == entryType.name }
                            FilterChip(
                                selected = selectedTypeFilter == entryType.name,
                                onClick = { selectedTypeFilter = entryType.name },
                                label = { Text("${entryType.label} ($count)") }
                            )
                        }
                    }
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                Text("No Salary / Receipt Entries Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (isFounder) {
                                        "Tap the green button above to record a monthly salary, bonus, advance, or expense receipt for ${employee?.name ?: targetEmailClean}."
                                    } else {
                                        "Salary payouts and expense receipts credited by CEO $FOUNDER_NAME appear here automatically."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { payout ->
                        val entryEnum = SalaryEntryType.fromRaw(payout.entryType)
                        val isConfirmed = payout.status == "CONFIRMED_BY_EMPLOYEE"
                        val dateStr = formatter.format(payout.createdAt?.toDate() ?: Date())

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth().testTag("employee_ledger_entry_${payout.id}")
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
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = entryEnum.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = formatInr(payout.netPaidInr),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MintSuccess
                                    )
                                }
                                Text(
                                    text = "${payout.salaryMonth} • $dateStr",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Mode: ${SalaryPaymentMode.fromRaw(payout.paymentMode).label}" +
                                        if (payout.transactionRef.isNotBlank()) " • Ref/UTR: ${payout.transactionRef}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (payout.bonusInr > 0.0 || payout.deductionInr > 0.0) {
                                    Text(
                                        text = "Base ${formatInr(payout.baseSalaryInr)} + Bonus ${formatInr(payout.bonusInr)} - Deduction ${formatInr(payout.deductionInr)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (payout.notes.isNotBlank()) {
                                    Text(
                                        text = payout.notes,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isConfirmed) MintContainer else AmberContainer
                                    ) {
                                        Text(
                                            text = if (isConfirmed) "Confirmed by Employee ✓" else "Paid • Pending Employee Confirm",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isConfirmed) MintSuccess else AmberOnContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (isViewingOwnLedger && !isConfirmed) {
                                        Button(
                                            onClick = { onConfirmSalaryReceipt(payout) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Confirm Receipt", style = MaterialTheme.typography.labelSmall)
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

    if (showEditDialog && isFounder && employee != null) {
        AddOrEditEmployeeDialog(
            initial = employee,
            isBusy = isBusy,
            onDismiss = { showEditDialog = false },
            onSave = { name, email, phone, role, active, upiId, photoBase64, monthlySalary, deptNote ->
                onSaveEmployee(name, email, phone, role, active, upiId, photoBase64, monthlySalary, deptNote)
                showEditDialog = false
            }
        )
    }

    if (showPayEntryDialog && isFounder && employee != null) {
        RecordEmployeeLedgerDialog(
            employee = employee,
            isBusy = isBusy,
            onDismiss = { showPayEntryDialog = false },
            onSubmit = { month, baseAmt, bonusAmt, deductAmt, mode, ref, upi, notes, type ->
                onRecordSalaryOrReceipt(
                    employee,
                    month,
                    baseAmt,
                    bonusAmt,
                    deductAmt,
                    mode,
                    ref,
                    upi,
                    notes,
                    type
                ) {
                    showPayEntryDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditEmployeeDialog(
    initial: StaffEmployee?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, StaffRole, Boolean, String, String, Double, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var email by remember(initial) { mutableStateOf(initial?.email ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var upiId by remember(initial) { mutableStateOf(initial?.upiId ?: "") }
    var salaryText by remember(initial) {
        mutableStateOf(if ((initial?.monthlySalaryInr ?: 0.0) > 0.0) initial!!.monthlySalaryInr.toInt().toString() else "")
    }
    var departmentNote by remember(initial) { mutableStateOf(initial?.departmentNote ?: "") }
    var role by remember(initial) { mutableStateOf(initial?.let { StaffRole.fromRaw(it.role) } ?: StaffRole.DISPATCH_MANAGER) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }
    var photoBase64 by remember(initial) { mutableStateOf(initial?.photoBase64 ?: "") }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    encodeUriToCompressedBase64(context, uri, targetMax = 360, maxBytes = 110_000)
                }
                if (encoded != null) {
                    photoBase64 = encoded
                }
                isProcessingPhoto = false
            }
        }
    }

    val cleanEmail = email.trim().lowercase()
    val cleanUpi = upiId.trim()
    val emailValid = cleanEmail.matches(Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))
    val phoneValid = phone.trim().length >= 8 && phone.count { it.isDigit() } >= 10
    val upiValidOrBlank = cleanUpi.isEmpty() || StorePaymentSettings.upiIdRegex.matches(cleanUpi)
    val parsedSalary = salaryText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val formValid = name.trim().length >= 2 && emailValid && phoneValid && upiValidOrBlank

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Office Employee" else "Edit Employee Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmployeeAvatarPhoto(photoBase64 = photoBase64, employeeName = name.ifBlank { "E" }, sizeDp = 62)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !isProcessingPhoto && !isBusy,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isProcessingPhoto) "Loading..." else if (photoBase64.isNotBlank()) "Change Photo" else "Pick Employee Photo")
                        }
                        if (photoBase64.isNotBlank()) {
                            TextButton(
                                onClick = { photoBase64 = "" },
                                contentPadding = PaddingValues(0.dp)
                            ) { Text("Remove photo", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Employee Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_dir_form_name")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    enabled = initial == null,
                    label = { Text("Employee Gmail ID *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_dir_form_email")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("10-Digit Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_dir_form_phone")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = salaryText,
                        onValueChange = { salaryText = it.filter { ch -> ch.isDigit() }.take(7) },
                        label = { Text("Monthly Salary (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it.take(80) },
                        label = { Text("Salary UPI ID") },
                        singleLine = true,
                        isError = !upiValidOrBlank,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = departmentNote,
                    onValueChange = { departmentNote = it.take(160) },
                    label = { Text("Department / Notes (Optional)") },
                    placeholder = { Text("e.g. Warehouse Dispatch & Rider Support") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                onClick = {
                    onSave(
                        name.trim(),
                        cleanEmail,
                        phone.trim(),
                        role,
                        active,
                        cleanUpi,
                        photoBase64,
                        parsedSalary,
                        departmentNote.trim()
                    )
                },
                enabled = !isBusy && !isProcessingPhoto && formValid,
                modifier = Modifier.testTag("employee_dir_form_save")
            ) {
                Text(if (initial == null) "Save Employee" else "Update Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordEmployeeLedgerDialog(
    employee: StaffEmployee,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        salaryMonth: String,
        baseSalaryInr: Double,
        bonusInr: Double,
        deductionInr: Double,
        mode: SalaryPaymentMode,
        txnRef: String,
        upiId: String,
        notes: String,
        entryType: SalaryEntryType
    ) -> Unit
) {
    val defaultMonth = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().time)
    }
    var entryType by remember { mutableStateOf(SalaryEntryType.SALARY) }
    var salaryMonth by remember { mutableStateOf(defaultMonth) }
    var baseSalaryText by remember(employee.email) {
        mutableStateOf(
            if (employee.monthlySalaryInr > 0.0) employee.monthlySalaryInr.toInt().toString() else ""
        )
    }
    var bonusText by remember { mutableStateOf("0") }
    var deductionText by remember { mutableStateOf("0") }
    var paymentMode by remember { mutableStateOf(SalaryPaymentMode.UPI_TRANSFER) }
    var transactionRef by remember { mutableStateOf("") }
    var employeeUpiId by remember(employee.upiId) { mutableStateOf(employee.upiId) }
    var notes by remember { mutableStateOf("") }

    val baseAmt = baseSalaryText.toDoubleOrNull() ?: 0.0
    val bonusAmt = bonusText.toDoubleOrNull() ?: 0.0
    val deductAmt = deductionText.toDoubleOrNull() ?: 0.0
    val netAmt = baseAmt + bonusAmt - deductAmt
    val formValid = salaryMonth.trim().length >= 3 && netAmt >= 0.0 && (baseAmt > 0.0 || bonusAmt > 0.0 || deductAmt > 0.0) &&
        transactionRef.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Entry • ${employee.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Entry Type:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalaryEntryType.entries.forEach { item ->
                        FilterChip(
                            selected = entryType == item,
                            onClick = {
                                entryType = item
                                if (item != SalaryEntryType.SALARY && baseSalaryText == employee.monthlySalaryInr.toInt().toString()) {
                                    baseSalaryText = ""
                                } else if (item == SalaryEntryType.SALARY && baseSalaryText.isBlank() && employee.monthlySalaryInr > 0.0) {
                                    baseSalaryText = employee.monthlySalaryInr.toInt().toString()
                                }
                            },
                            label = { Text(item.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = salaryMonth,
                    onValueChange = { salaryMonth = it.take(40) },
                    label = { Text("Month / Period Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseSalaryText,
                    onValueChange = { baseSalaryText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                    label = {
                        Text(
                            if (entryType == SalaryEntryType.SALARY) "Base Salary (₹)"
                            else "${entryType.label} Amount (₹)"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_ledger_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bonusText,
                        onValueChange = { bonusText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        label = { Text("Bonus (+₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deductionText,
                        onValueChange = { deductionText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                        label = { Text("Deduct (-₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Payment Mode:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SalaryPaymentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = employeeUpiId,
                    onValueChange = { employeeUpiId = it.take(80) },
                    label = { Text("Employee UPI ID (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = transactionRef,
                    onValueChange = { transactionRef = it.take(80) },
                    label = { Text("Receipt / UTR / Cash Reference *") },
                    placeholder = { Text("e.g. UTR5123456 or CASH-REC-01") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_ledger_ref_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Description / Receipt Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Net Entry Amount: ${formatInr(netAmt)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MintSuccess
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        salaryMonth.trim(),
                        baseAmt,
                        bonusAmt,
                        deductAmt,
                        paymentMode,
                        transactionRef.trim(),
                        employeeUpiId.trim(),
                        notes.trim(),
                        entryType
                    )
                },
                enabled = !isBusy && formValid,
                colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                modifier = Modifier.testTag("employee_ledger_save_button")
            ) {
                Text("Save Ledger Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
