package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthPortalMode
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.ClokartRepository
import com.example.ui.screens.DeliveryPartnerScreen
import com.example.ui.theme.ClokartTheme
import com.example.ui.viewmodel.ClokartViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class DeliveryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            ClokartTheme {
                DeliveryAppRoot(
                    onSwitchToStore = {
                        startActivity(
                            Intent(this, MainActivity::class.java).addFlags(
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DeliveryAppRoot(onSwitchToStore: () -> Unit) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            portalMode = AuthPortalMode.DELIVERY,
            onSwitchPortal = onSwitchToStore,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key("delivery_${user.uid}") {
            DeliveryAuthenticatedShell(
                user = user,
                onSwitchToStore = onSwitchToStore
            )
        }
    }
}

@Composable
private fun DeliveryAuthenticatedShell(
    user: FirebaseUser,
    onSwitchToStore: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ClokartViewModel = viewModel(
        key = "delivery_vm_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClokartViewModel(
                    repository = ClokartRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email ?: "",
                    currentUserName = user.displayName ?: "",
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val myRiderProfile by viewModel.myRiderProfile.collectAsStateWithLifecycle()
    val myDeliveryRequest by viewModel.myDeliveryRequest.collectAsStateWithLifecycle()
    val riderAssignedOrdersState by viewModel.riderAssignedOrdersState.collectAsStateWithLifecycle()
    val riderCodSettlements by viewModel.riderCodSettlementsState.collectAsStateWithLifecycle()
    val merchantUpiSettings by viewModel.merchantUpiSettings.collectAsStateWithLifecycle()
    val warehousesState by viewModel.warehousesState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val activeWarehouses = (warehousesState as? UiState.Success)?.data ?: emptyList()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            DeliveryPartnerScreen(
                currentUserEmail = viewModel.currentUserEmail,
                currentUserName = viewModel.currentUserName,
                isFounder = viewModel.isFounderAccount,
                riderProfile = myRiderProfile,
                myDeliveryRequest = myDeliveryRequest,
                assignedOrdersState = riderAssignedOrdersState,
                codSettlements = riderCodSettlements,
                merchantUpiSettings = merchantUpiSettings,
                warehouses = activeWarehouses,
                isBusy = isBusy,
                isStandaloneApp = true,
                onBackToStore = onSwitchToStore,
                onSignOut = { signOut(credentialManager, scope) },
                onStartDelivery = viewModel::riderStartDelivery,
                onGenerateAndSendDeliveryOtp = viewModel::riderGenerateAndSendDeliveryOtp,
                onCompleteDeliveryWithOtp = viewModel::riderCompleteDelivery,
                onSubmitOnboardingRequest = viewModel::submitRiderOnboardingRequest,
                onVerifyOnboardingOtp = { otp, face, phone, emerg, id4 ->
                    viewModel.verifyAndActivateRiderOtp(otp, face, phone, emerg, id4)
                },
                onSubmitCodSettlement = viewModel::riderSubmitCodSettlement,
                onToggleOnline = viewModel::riderToggleOnlineStatus,
                onShowStatus = viewModel::showStatusMessage
            )
        }
    }
}
