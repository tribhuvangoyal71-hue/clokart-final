package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AdminSecurityConfig
import com.example.model.CeoSecretEntry
import com.example.model.DecryptedCeoSecret
import com.example.model.DeliveryPartner
import com.example.model.FOUNDER_EMAIL
import com.example.model.StaffEmployee
import com.example.model.StaffRole
import com.example.model.StorePaymentSettings
import com.example.model.VaultEntryCategory
import com.example.security.AdminSecurityHelper
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatInr
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CeoMasterAccessVaultSection(
    adminSecurityConfig: AdminSecurityConfig?,
    merchantUpiSettings: StorePaymentSettings?,
    secretVaultState: UiState<List<DecryptedCeoSecret>>,
    staffEmployeesState: UiState<List<StaffEmployee>>,
    ridersState: UiState<List<DeliveryPartner>>,
    activationOtps: Map<String, String>,
    isBusy: Boolean,
    onChangeMasterPassword: (String, String, String) -> Unit,
    onSaveSecretEntry: (String, String, VaultEntryCategory, String, String, String, String) -> Unit,
    onDeleteSecretEntry: (CeoSecretEntry) -> Unit,
    onToggleStaffActive: (StaffEmployee) -> Unit,
    onToggleRiderActive: (DeliveryPartner) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val secrets = (secretVaultState as? UiState.Success)?.data ?: emptyList()
    val employees = (staffEmployeesState as? UiState.Success)?.data ?: emptyList()
    val riders = (ridersState as? UiState.Success)?.data ?: emptyList()

    val masterBackup = secrets.firstOrNull {
        it.entry.systemKey == CeoSecretEntry.SYSTEM_KEY_MASTER_PASSWORD
    }
    val customSecrets = remember(secrets) {
        secrets.filterNot { it.entry.systemKey == CeoSecretEntry.SYSTEM_KEY_MASTER_PASSWORD }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<VaultEntryCategory?>(null) }
    var showMasterPasswordDialog by remember { mutableStateOf(false) }
    var editingSecret by remember { mutableStateOf<DecryptedCeoSecret?>(null) }
    var showAddSecretDialog by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<CeoSecretEntry?>(null) }

    var showMasterPlain by remember { mutableStateOf(false) }
    var showTotpSecretPlain by remember { mutableStateOf(false) }
    var totpRefreshTick by remember { mutableIntStateOf(0) }
    var showTeamAccessList by remember { mutableStateOf(false) }
    var revealedOtpEmails by remember { mutableStateOf<Set<String>>(emptySet()) }
    var revealedSecretIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredCustomSecrets = remember(customSecrets, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        customSecrets.filter { item ->
            val categoryMatch = selectedCategory == null || item.entry.category == selectedCategory!!.name
            val queryMatch = q.isEmpty() ||
                item.entry.title.lowercase().contains(q) ||
                item.entry.usernameOrId.lowercase().contains(q) ||
                item.entry.portalUrl.lowercase().contains(q) ||
                item.entry.notes.lowercase().contains(q)
            categoryMatch && queryMatch
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "CEO Master Access & Password Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "CEO-Only ($FOUNDER_EMAIL) • AES-256 Encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Button(
                    onClick = {
                        editingSecret = null
                        showAddSecretDialog = true
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("ceo_add_vault_secret_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Agar aap kabhi bhi koi company password, 2FA key, bank/courier login, ya team access bhul jaayein, yahan se turant dekh kar copy aur change kar sakte hain. Staff aur Riders ko is vault ka 0% access hai.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // 1. Auto-Synced CEO Vault Master Password Recovery Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MintContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(18.dp))
                            Text(
                                text = "CEO Vault Master Password",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = { showMasterPasswordDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("ceo_quick_change_master_pw_btn")
                        ) {
                            Icon(Icons.Rounded.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Change")
                        }
                    }

                    Text(
                        text = "Email: ${adminSecurityConfig?.ceoEmail ?: FOUNDER_EMAIL}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (masterBackup != null && masterBackup.decryptedOk && masterBackup.plainSecret.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showMasterPlain) masterBackup.plainSecret else "••••••••••••",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f).testTag("ceo_master_pw_display")
                            )
                            IconButton(onClick = { showMasterPlain = !showMasterPlain }) {
                                Icon(
                                    imageVector = if (showMasterPlain) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showMasterPlain) "Hide Master Password" else "Show Master Password"
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyTextToClipboard(context, "CEO Vault Master Password", masterBackup.plainSecret)
                                    onShowStatus("Master Password copied!")
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Master Password")
                            }
                        }
                    } else {
                        Text(
                            text = "Tap 'Change' above to set or sync your encrypted Master Password backup so it stays viewable here anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Live 2FA Authenticator Secret Key & Current 6-Digit Code Recovery Card
            val twoFactorActive = adminSecurityConfig?.twoFactorEnabled == true && adminSecurityConfig.totpSecretBase32.isNotBlank()
            if (twoFactorActive) {
                val totpSecret = adminSecurityConfig?.totpSecretBase32.orEmpty()
                val liveCode = remember(totpSecret, totpRefreshTick) {
                    AdminSecurityHelper.generateTotpCode(totpSecret)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2FA Secret & Live Code",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(color = MintContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "Live 2FA ON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintSuccess,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Backup Key (Base32)", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = if (showTotpSecretPlain) totpSecret else "••••••••••••••••••••••••",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(onClick = { showTotpSecretPlain = !showTotpSecretPlain }) {
                                Icon(
                                    imageVector = if (showTotpSecretPlain) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showTotpSecretPlain) "Hide 2FA Key" else "Show 2FA Key"
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyTextToClipboard(context, "Trivokart 2FA Secret Key", totpSecret)
                                    onShowStatus("2FA Secret Key copied!")
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy 2FA Key")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Current 6-Digit Code", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = liveCode.ifBlank { "------" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { totpRefreshTick++ }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh 6-digit 2FA Code")
                            }
                            IconButton(
                                onClick = {
                                    if (liveCode.isNotBlank()) {
                                        copyTextToClipboard(context, "Trivokart 2FA Code", liveCode)
                                        onShowStatus("Current 2FA code copied!")
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy 2FA Code")
                            }
                        }
                    }
                }
            }

            // 3. Quick Summary of Official UPI + Company Team & Rider Accesses
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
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
                                text = "Company Access Summary",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${employees.count { it.active }} Active Staff • ${riders.count { it.active }} Active Riders • ${activationOtps.size} Pending OTPs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showTeamAccessList = !showTeamAccessList }) {
                            Text(if (showTeamAccessList) "Hide" else "View / Change")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Merchant UPI: ${merchantUpiSettings?.upiId?.ifBlank { "Not configured" } ?: "Not configured"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!merchantUpiSettings?.upiId.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    copyTextToClipboard(context, "Trivokart UPI", merchantUpiSettings?.upiId.orEmpty())
                                    onShowStatus("Merchant UPI ID copied!")
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (showTeamAccessList) {
                        HorizontalDivider()
                        Text("Authorized Employees (${employees.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (employees.isEmpty()) {
                            Text("No staff employees added yet (manage in Orders -> Team).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            employees.forEach { emp ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Column {
                                            Text("${emp.name} (${StaffRole.fromRaw(emp.role).label})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("${emp.email} • ${emp.phone}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    TextButton(onClick = { onToggleStaffActive(emp) }, enabled = !isBusy) {
                                        Text(if (emp.active) "Pause" else "Activate")
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Text("Delivery Riders & Active 6-Digit OTPs (${riders.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        if (activationOtps.isNotEmpty()) {
                            activationOtps.forEach { (emailKey, otpCode) ->
                                val isShown = emailKey in revealedOtpEmails
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AmberContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Pending Rider OTP • $emailKey", style = MaterialTheme.typography.labelSmall, color = AmberOnContainer)
                                            Text(
                                                text = if (isShown) "OTP: $otpCode" else "OTP: ••••••",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = AmberOnContainer
                                            )
                                        }
                                        IconButton(onClick = {
                                            revealedOtpEmails = if (isShown) revealedOtpEmails - emailKey else revealedOtpEmails + emailKey
                                        }) {
                                            Icon(
                                                imageVector = if (isShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle OTP"
                                            )
                                        }
                                        IconButton(onClick = {
                                            copyTextToClipboard(context, "Rider OTP", otpCode)
                                            onShowStatus("Rider 6-digit OTP copied!")
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Rider OTP")
                                        }
                                    }
                                }
                            }
                        }

                        riders.forEach { rider ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.DirectionsBike, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Column {
                                        Text("${rider.name} • Cap ${formatInr(rider.codLimitInr)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${rider.email} • ${rider.phone}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(onClick = { onToggleRiderActive(rider) }, enabled = !isBusy) {
                                    Text(if (rider.active) "Pause" else "Activate")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // 4. Custom Saved Company Passwords & Access Locker
            Text(
                text = "Saved Company Passwords & Portals (${customSecrets.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Bank, Courier, Locker PIN, Admin...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ceo_vault_search_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${customSecrets.size})") }
                )
                VaultEntryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            when (secretVaultState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                is UiState.Error -> Text(
                    text = secretVaultState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                is UiState.Success -> {
                    if (filteredCustomSecrets.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No saved company passwords here yet. Store Bank NetBanking, Delhivery/Shiprocket login, GST Portal, Godown Lock PIN, or Play Console passwords securely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        editingSecret = null
                                        showAddSecretDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save Your First Company Password / PIN")
                                }
                            }
                        }
                    } else {
                        filteredCustomSecrets.forEach { item ->
                            val entry = item.entry
                            val isRevealed = entry.id in revealedSecretIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = VaultEntryCategory.fromRaw(entry.category).label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingSecret = item
                                                    showAddSecretDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Change ${entry.title}")
                                            }
                                            IconButton(onClick = { deleteConfirmTarget = entry }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Delete ${entry.title}",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    if (entry.usernameOrId.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "ID / Login: ${entry.usernameOrId}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    copyTextToClipboard(context, "${entry.title} ID", entry.usernameOrId)
                                                    onShowStatus("Login ID copied!")
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Login ID", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (!item.decryptedOk) {
                                                "Encrypted (Key Sync Pending)"
                                            } else if (isRevealed) {
                                                item.plainSecret
                                            } else {
                                                "••••••••••••"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (item.decryptedOk) {
                                            IconButton(
                                                onClick = {
                                                    revealedSecretIds = if (isRevealed) {
                                                        revealedSecretIds - entry.id
                                                    } else {
                                                        revealedSecretIds + entry.id
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (isRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = if (isRevealed) "Hide Password" else "Show Password"
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    copyTextToClipboard(context, entry.title, item.plainSecret)
                                                    onShowStatus("${entry.title} secret copied!")
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Secret", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    if (entry.portalUrl.isNotBlank()) {
                                        Text(
                                            text = "Portal / App: ${entry.portalUrl}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (entry.notes.isNotBlank()) {
                                        Text(
                                            text = "Note: ${entry.notes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMasterPasswordDialog) {
        QuickChangeMasterPasswordDialog(
            defaultEmail = adminSecurityConfig?.ceoEmail ?: FOUNDER_EMAIL,
            isBusy = isBusy,
            onDismiss = { showMasterPasswordDialog = false },
            onSave = { email, pass, confirm ->
                onChangeMasterPassword(email, pass, confirm)
                showMasterPasswordDialog = false
            }
        )
    }

    if (showAddSecretDialog) {
        CeoSecretEditorDialog(
            initial = editingSecret,
            isBusy = isBusy,
            onDismiss = { showAddSecretDialog = false },
            onSave = { title, cat, userId, secret, portal, notes ->
                onSaveSecretEntry(
                    editingSecret?.entry?.id.orEmpty(),
                    title,
                    cat,
                    userId,
                    secret,
                    portal,
                    notes
                )
                showAddSecretDialog = false
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Saved Access?") },
            text = { Text("Remove '${target.title}' permanently from your CEO Vault?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSecretEntry(target)
                        deleteConfirmTarget = null
                    },
                    enabled = !isBusy
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickChangeMasterPasswordDialog(
    defaultEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var email by remember { mutableStateOf(defaultEmail) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change CEO Master Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "New password will be PBKDF2-protected AND encrypted in your CEO Vault so you can view/copy it anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("CEO Security Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("New Strong Password (8+ chars)") },
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_dialog_new_master_pw")
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm New Password") },
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(email, password, confirm) },
                enabled = !isBusy && password.length >= 8 && password == confirm
            ) {
                Text("Save & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CeoSecretEditorDialog(
    initial: DecryptedCeoSecret?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, VaultEntryCategory, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.entry?.title ?: "") }
    var category by remember {
        mutableStateOf(
            initial?.entry?.category?.let { VaultEntryCategory.fromRaw(it) }
                ?: VaultEntryCategory.COMPANY_SYSTEM
        )
    }
    var usernameOrId by remember { mutableStateOf(initial?.entry?.usernameOrId ?: "") }
    var secretText by remember { mutableStateOf(initial?.plainSecret ?: "") }
    var portalUrl by remember { mutableStateOf(initial?.entry?.portalUrl ?: "") }
    var notes by remember { mutableStateOf(initial?.entry?.notes ?: "") }
    var showSecret by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Save Company Password / Access" else "Update Password / Access")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (initial == null) {
                    Text("Quick Presets:", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Bank NetBanking" to VaultEntryCategory.BANK_PAYMENT,
                            "Courier Login" to VaultEntryCategory.DELIVERY_COURIER,
                            "Godown Lock PIN" to VaultEntryCategory.GODOWN_OFFICE,
                            "GST / Play Console" to VaultEntryCategory.CLOUD_ADMIN
                        ).forEach { (presetTitle, presetCat) ->
                            FilterChip(
                                selected = title == presetTitle,
                                onClick = {
                                    title = presetTitle
                                    category = presetCat
                                },
                                label = { Text(presetTitle) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Delhivery / HDFC / Godown PIN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_secret_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VaultEntryCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = usernameOrId,
                    onValueChange = { usernameOrId = it },
                    label = { Text("Login Email / Customer ID / Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = secretText,
                    onValueChange = { secretText = it },
                    label = { Text("Password / PIN / Secret Key") },
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_secret_value_input")
                )

                OutlinedTextField(
                    value = portalUrl,
                    onValueChange = { portalUrl = it },
                    label = { Text("Portal / App / Location (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Recovery Note (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, usernameOrId, secretText, portalUrl, notes) },
                enabled = !isBusy && title.trim().length >= 2 && secretText.trim().isNotEmpty(),
                modifier = Modifier.testTag("ceo_secret_save_button")
            ) {
                Text("Save Encrypted")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
