package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.RefundStatus
import com.example.model.SalaryPaymentMode
import com.example.model.SalaryPayout
import com.example.model.StaffEmployee
import com.example.model.StaffRole
import com.example.model.StorePaymentSettings
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CeoSalaryTab(
    staffEmployeesState: UiState<List<StaffEmployee>>,
    salaryPayoutsState: UiState<List<SalaryPayout>>,
    isBusy: Boolean,
    onPaySalary: (
        employee: StaffEmployee,
        salaryMonth: String,
        baseSalaryInr: Double,
        bonusInr: Double,
        deductionInr: Double,
        paymentMode: SalaryPaymentMode,
        transactionRef: String,
        employeeUpiId: String,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val employees = (staffEmployeesState as? UiState.Success)?.data ?: emptyList()
    val activeEmployees = remember(employees) { employees.filter { it.active } }

    var showPayDialog by remember { mutableStateOf(false) }
    var selectedEmployeeFilter by remember { mutableStateOf("ALL") }

    when (salaryPayoutsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = salaryPayoutsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val payouts = salaryPayoutsState.data
            val filteredPayouts = remember(payouts, selectedEmployeeFilter) {
                if (selectedEmployeeFilter == "ALL") payouts
                else payouts.filter { it.employeeEmail.equals(selectedEmployeeFilter, ignoreCase = true) }
            }
            val totalDisbursed = remember(payouts) { payouts.sumOf { it.netPaidInr } }
            val confirmedCount = remember(payouts) { payouts.count { it.status == "CONFIRMED_BY_EMPLOYEE" } }
            val awaitingCount = remember(payouts) { payouts.count { it.status != "CONFIRMED_BY_EMPLOYEE" } }
            val distinctStaffFilter = remember(payouts, employees) {
                (employees.map { it.email.trim().lowercase() to it.name } +
                    payouts.map { it.employeeEmail.trim().lowercase() to it.employeeName })
                    .distinctBy { it.first }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MintContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MintSuccess)
                            Text(
                                text = "Strictly Separate Employee Salary Ledger: Visible only to CEO & the paid employee for their own payouts. Completely isolated from Customer Payment History.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = IndigoPrimary)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "TOTAL EMPLOYEE SALARIES PAID",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatInr(totalDisbursed),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("ceo_total_salary_paid")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Payouts Recorded",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "${payouts.size}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Staff Confirmed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "$confirmedCount / ${payouts.size}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Awaiting Receipt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "$awaitingCount",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { showPayDialog = true },
                                enabled = !isBusy && activeEmployees.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("ceo_pay_salary_button")
                            ) {
                                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pay Employee Salary")
                            }
                            if (activeEmployees.isEmpty()) {
                                Text(
                                    text = "Add at least one active employee under Orders -> Authorized Employees to pay salary.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                if (distinctStaffFilter.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedEmployeeFilter == "ALL",
                                    onClick = { selectedEmployeeFilter = "ALL" },
                                    label = { Text("All Staff (${payouts.size})") }
                                )
                            }
                            items(distinctStaffFilter) { (email, name) ->
                                FilterChip(
                                    selected = selectedEmployeeFilter == email,
                                    onClick = { selectedEmployeeFilter = email },
                                    label = { Text(name.ifBlank { email }) }
                                )
                            }
                        }
                    }
                }

                if (filteredPayouts.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "No Salary Payouts Recorded Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap 'Pay Employee Salary' above to pay via UPI/Bank/Cash and maintain a permanent payroll history.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredPayouts, key = { it.id }) { payout ->
                        SalaryPayoutCard(
                            payout = payout,
                            showConfirmButton = false,
                            isBusy = isBusy,
                            onConfirmReceipt = {},
                            onCopyRef = { ref ->
                                copyTextToClipboard(context, "Salary Transaction Ref", ref)
                                onShowStatus("Salary reference $ref copied!")
                            }
                        )
                    }
                }
            }
        }
    }

    if (showPayDialog && activeEmployees.isNotEmpty()) {
        PayEmployeeSalaryDialog(
            employees = activeEmployees,
            isBusy = isBusy,
            onDismiss = { showPayDialog = false },
            onPay = { emp, month, base, bonus, ded, mode, ref, upi, notes ->
                onPaySalary(emp, month, base, bonus, ded, mode, ref, upi, notes) {
                    showPayDialog = false
                }
            },
            onShowStatus = onShowStatus
        )
    }
}

@Composable
fun EmployeeSalaryHistoryTab(
    staffProfile: StaffEmployee?,
    salaryPayoutsState: UiState<List<SalaryPayout>>,
    isBusy: Boolean,
    onConfirmSalaryReceipt: (SalaryPayout) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current

    when (salaryPayoutsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = salaryPayoutsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val payouts = salaryPayoutsState.data
            val totalEarned = remember(payouts) { payouts.sumOf { it.netPaidInr } }
            val pendingConfirmCount = remember(payouts) { payouts.count { it.status == "PAID" } }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "My Confidential Salary History",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "${staffProfile?.name ?: "Staff"} • Total Received: ${formatInr(totalEarned)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            if (!staffProfile?.upiId.isNullOrBlank()) {
                                Text(
                                    text = "Registered Payout UPI: ${staffProfile?.upiId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                            if (pendingConfirmCount > 0) {
                                Text(
                                    text = "$pendingConfirmCount salary payout(s) waiting for your receipt confirmation below.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }

                if (payouts.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CurrencyRupee,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "No Salary Payouts Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "When CEO Tribhuvan Goyal records your salary payment, your monthly payslip & UTR history will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(payouts, key = { it.id }) { payout ->
                        SalaryPayoutCard(
                            payout = payout,
                            showConfirmButton = payout.status == "PAID",
                            isBusy = isBusy,
                            onConfirmReceipt = { onConfirmSalaryReceipt(payout) },
                            onCopyRef = { ref ->
                                copyTextToClipboard(context, "Salary Reference", ref)
                                onShowStatus("Salary reference $ref copied!")
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SalaryPayoutCard(
    payout: SalaryPayout,
    showConfirmButton: Boolean,
    isBusy: Boolean,
    onConfirmReceipt: () -> Unit,
    onCopyRef: (String) -> Unit
) {
    val isConfirmed = payout.status == "CONFIRMED_BY_EMPLOYEE"
    val modeEnum = SalaryPaymentMode.fromRaw(payout.paymentMode)
    val dateStr = formatSalaryTimestamp(payout.createdAt)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().testTag("salary_payout_card_${payout.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${payout.employeeName} • ${payout.salaryMonth}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${StaffRole.fromRaw(payout.employeeRole).label} • ${payout.employeeEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(payout.netPaidInr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MintSuccess
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isConfirmed) MintContainer else AmberContainer
                    ) {
                        Text(
                            text = if (isConfirmed) "Confirmed by Staff" else "Paid",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isConfirmed) MintSuccess else AmberOnContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Base: ${formatInr(payout.baseSalaryInr)}", style = MaterialTheme.typography.labelSmall)
                    Text("Bonus: +${formatInr(payout.bonusInr)}", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                    Text("Ded: -${formatInr(payout.deductionInr)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${modeEnum.label}${if (payout.employeeUpiId.isNotBlank()) " • ${payout.employeeUpiId}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (payout.transactionRef.isNotBlank()) {
                        Text(
                            text = "Ref / UTR: ${payout.transactionRef}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (payout.transactionRef.isNotBlank()) {
                    IconButton(onClick = { onCopyRef(payout.transactionRef) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Salary Reference",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (payout.notes.isNotBlank()) {
                Text(
                    text = "Note: ${payout.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (showConfirmButton) {
                Button(
                    onClick = onConfirmReceipt,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MintSuccess),
                    modifier = Modifier.fillMaxWidth().testTag("employee_confirm_salary_${payout.id}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Confirm Salary Received")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayEmployeeSalaryDialog(
    employees: List<StaffEmployee>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPay: (
        StaffEmployee,
        String,
        Double,
        Double,
        Double,
        SalaryPaymentMode,
        String,
        String,
        String
    ) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val defaultMonth = remember { SimpleDateFormat("MMMM yyyy", Locale.US).format(Date()) }
    var selectedEmail by remember { mutableStateOf(employees.first().email) }
    val selectedEmployee = employees.firstOrNull { it.email.equals(selectedEmail, ignoreCase = true) } ?: employees.first()

    var salaryMonth by remember { mutableStateOf(defaultMonth) }
    var baseSalaryText by remember { mutableStateOf("") }
    var bonusText by remember { mutableStateOf("0") }
    var deductionText by remember { mutableStateOf("0") }
    var paymentMode by remember { mutableStateOf(SalaryPaymentMode.UPI_TRANSFER) }
    var employeeUpiId by remember(selectedEmployee.email) { mutableStateOf(selectedEmployee.upiId) }
    var transactionRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val baseVal = baseSalaryText.toDoubleOrNull() ?: 0.0
    val bonusVal = bonusText.toDoubleOrNull() ?: 0.0
    val deductionVal = deductionText.toDoubleOrNull() ?: 0.0
    val netPayable = (baseVal + bonusVal - deductionVal).coerceAtLeast(0.0)
    val cleanUpi = employeeUpiId.trim()
    val upiValidOrNotNeeded = paymentMode != SalaryPaymentMode.UPI_TRANSFER ||
        cleanUpi.isBlank() ||
        StorePaymentSettings.upiIdRegex.matches(cleanUpi)
    val refValid = transactionRef.trim().length >= 3 || paymentMode == SalaryPaymentMode.CASH_IN_HAND
    val canSubmit = !isBusy && salaryMonth.trim().length >= 3 && baseVal > 0.0 && netPayable > 0.0 && upiValidOrNotNeeded && refValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay Employee Salary") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Authorized Employee:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    employees.forEach { emp ->
                        FilterChip(
                            selected = emp.email.equals(selectedEmail, ignoreCase = true),
                            onClick = { selectedEmail = emp.email },
                            label = { Text(emp.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = salaryMonth,
                    onValueChange = { salaryMonth = it.take(40) },
                    label = { Text("Salary Month (e.g. December 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_month_input")
                )

                OutlinedTextField(
                    value = baseSalaryText,
                    onValueChange = { baseSalaryText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                    label = { Text("Base Salary (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_base_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bonusText,
                        onValueChange = { bonusText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                        label = { Text("Bonus (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deductionText,
                        onValueChange = { deductionText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                        label = { Text("Deduction (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MintContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net Payable Salary", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MintSuccess)
                        Text(formatInr(netPayable), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MintSuccess)
                    }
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

                if (paymentMode == SalaryPaymentMode.UPI_TRANSFER) {
                    OutlinedTextField(
                        value = employeeUpiId,
                        onValueChange = { employeeUpiId = it.take(80) },
                        label = { Text("Employee UPI ID (for direct pay)") },
                        placeholder = { Text("e.g. staff@okicici") },
                        singleLine = true,
                        isError = cleanUpi.isNotBlank() && !StorePaymentSettings.upiIdRegex.matches(cleanUpi),
                        modifier = Modifier.fillMaxWidth().testTag("salary_employee_upi_input")
                    )

                    if (StorePaymentSettings.upiIdRegex.matches(cleanUpi) && netPayable > 0.0) {
                        OutlinedButton(
                            onClick = {
                                val upiUri = Uri.Builder()
                                    .scheme("upi")
                                    .authority("pay")
                                    .appendQueryParameter("pa", cleanUpi)
                                    .appendQueryParameter("pn", selectedEmployee.name)
                                    .appendQueryParameter("tn", "Trivokart Salary ${salaryMonth.trim()}")
                                    .appendQueryParameter("am", String.format(Locale.US, "%.2f", netPayable))
                                    .appendQueryParameter("cu", "INR")
                                    .build()
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, upiUri))
                                } catch (_: ActivityNotFoundException) {
                                    onShowStatus("No UPI app detected on this device.")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open UPI App & Pay ${formatInr(netPayable)}")
                        }
                    }
                }

                OutlinedTextField(
                    value = transactionRef,
                    onValueChange = { transactionRef = it.take(80) },
                    label = {
                        Text(
                            if (paymentMode == SalaryPaymentMode.CASH_IN_HAND) {
                                "Voucher / Receipt Ref (optional)"
                            } else {
                                "UTR / Bank Transaction Ref *"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_txn_ref_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val effectiveRef = transactionRef.trim().ifBlank {
                        "CASH-${System.currentTimeMillis().toString().takeLast(6)}"
                    }
                    onPay(
                        selectedEmployee,
                        salaryMonth.trim(),
                        baseVal,
                        bonusVal,
                        deductionVal,
                        paymentMode,
                        effectiveRef,
                        cleanUpi,
                        notes.trim()
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("salary_submit_button")
            ) {
                Text("Record Salary Payout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CeoOrderRefundCard(
    order: Order,
    isBusy: Boolean,
    onOpenProcessDialog: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val refundEnum = RefundStatus.fromRaw(order.refundStatus)
    val refundAmt = if (order.refundAmountInr > 0.0) order.refundAmountInr else order.totalInr
    val containerColor = when (refundEnum) {
        RefundStatus.REFUND_COMPLETED -> MintContainer
        RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberContainer
        RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    }
    val contentColor = when (refundEnum) {
        RefundStatus.REFUND_COMPLETED -> MintSuccess
        RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> AmberOnContainer
        RefundStatus.REFUND_DECLINED -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth().testTag("ceo_order_refund_box_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Refund: ${refundEnum.label}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = formatInr(refundAmt),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            if (order.cancelReason.isNotBlank()) {
                Text(
                    text = "Cancel Reason: ${order.cancelReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
            if (order.refundUpiId.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Customer Refund UPI: ${order.refundUpiId}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            copyTextToClipboard(context, "Customer Refund UPI", order.refundUpiId)
                            onShowStatus("Copied ${order.refundUpiId}")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Customer Refund UPI",
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (order.refundTxnRef.isNotBlank()) {
                Text(
                    text = "Refund UTR Ref: ${order.refundTxnRef}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            if (order.refundNote.isNotBlank()) {
                Text(
                    text = order.refundNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor
                )
            }

            if (refundEnum != RefundStatus.REFUND_COMPLETED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (StorePaymentSettings.upiIdRegex.matches(order.refundUpiId.trim())) {
                        OutlinedButton(
                            onClick = {
                                val upiUri = Uri.Builder()
                                    .scheme("upi")
                                    .authority("pay")
                                    .appendQueryParameter("pa", order.refundUpiId.trim())
                                    .appendQueryParameter("pn", order.customerName.ifBlank { "Trivokart Customer" })
                                    .appendQueryParameter("tn", "Trivokart Refund #${order.id.takeLast(6).uppercase()}")
                                    .appendQueryParameter("am", String.format(Locale.US, "%.2f", refundAmt))
                                    .appendQueryParameter("cu", "INR")
                                    .build()
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, upiUri))
                                } catch (_: ActivityNotFoundException) {
                                    onShowStatus("No UPI app detected; pay manually and enter Refund UTR.")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send UPI", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Button(
                        onClick = onOpenProcessDialog,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("ceo_process_refund_${order.id}")
                    ) {
                        Text("Process Refund", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CeoProcessRefundDialog(
    order: Order,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        targetStatus: RefundStatus,
        refundAmountInr: Double,
        refundTxnRef: String,
        refundNote: String,
        alsoRestock: Boolean
    ) -> Unit
) {
    val alreadyRestocked = order.trackingNote.contains("restocked", ignoreCase = true)
    val canRestock = OrderStatus.fromRaw(order.status) == OrderStatus.CANCELLED && !alreadyRestocked

    var selectedStatus by remember(order.id) { mutableStateOf(RefundStatus.REFUND_COMPLETED) }
    var amountText by remember(order.id) {
        mutableStateOf(
            ((order.refundAmountInr.takeIf { it > 0.0 } ?: order.totalInr)).toInt().toString()
        )
    }
    var refundTxnRef by remember(order.id) { mutableStateOf(order.refundTxnRef) }
    var refundNote by remember(order.id) { mutableStateOf(order.refundNote) }
    var alsoRestock by remember(order.id) { mutableStateOf(canRestock) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val validAmount = parsedAmount > 0.0 && parsedAmount <= order.totalInr
    val txnValid = selectedStatus != RefundStatus.REFUND_COMPLETED || refundTxnRef.trim().length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Process Refund • #${order.id.takeLast(6).uppercase()}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (order.refundUpiId.isNotBlank()) {
                    Text(
                        text = "Customer Refund UPI: ${order.refundUpiId}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text("Select Refund Outcome:", style = MaterialTheme.typography.labelLarge)
                val outcomes = listOf(
                    RefundStatus.REFUND_PROCESSING to "Processing",
                    RefundStatus.REFUND_COMPLETED to "Completed (Paid)",
                    RefundStatus.REFUND_DECLINED to "Declined"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    outcomes.forEach { (st, label) ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                    label = { Text("Refund Amount (max ₹${order.totalInr.toInt()})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = !validAmount,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_refund_amount_input")
                )

                if (selectedStatus != RefundStatus.REFUND_DECLINED) {
                    OutlinedTextField(
                        value = refundTxnRef,
                        onValueChange = { refundTxnRef = it.take(80) },
                        label = {
                            Text(
                                if (selectedStatus == RefundStatus.REFUND_COMPLETED) {
                                    "Refund UTR / Transaction Ref *"
                                } else {
                                    "Refund UTR (optional)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ceo_refund_utr_input")
                    )
                }

                OutlinedTextField(
                    value = refundNote,
                    onValueChange = { refundNote = it.take(200) },
                    label = { Text("Customer Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_refund_note_input")
                )

                if (canRestock) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRestock, onCheckedChange = { alsoRestock = it })
                        Text(
                            text = "Also restock cancelled items to inventory",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedStatus,
                        parsedAmount,
                        refundTxnRef.trim(),
                        refundNote.trim(),
                        canRestock && alsoRestock
                    )
                },
                enabled = !isBusy && validAmount && txnValid,
                modifier = Modifier.testTag("ceo_refund_confirm_button")
            ) {
                Text(
                    when (selectedStatus) {
                        RefundStatus.REFUND_COMPLETED -> "Complete Refund"
                        RefundStatus.REFUND_DECLINED -> "Decline Refund"
                        else -> "Mark Processing"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatSalaryTimestamp(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}
