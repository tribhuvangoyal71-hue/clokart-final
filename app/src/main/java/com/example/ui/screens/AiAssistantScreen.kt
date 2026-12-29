package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.ui.components.ProductVisualArtwork
import com.example.ui.components.formatInr
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.AiQuickAction
import com.example.ui.viewmodel.AiChatBubble
import com.example.ui.viewmodel.AiUiState

private val quickAssistantPrompts = listOf(
    "Abhi tak kitna amount refund hua hai?",
    "Meri payment history aur refund status dikhao",
    "Mera naam aur account details kya hain?",
    "Mere active order aur delivery OTP ka status?",
    "Cancel order ka refund UPI par kaise milega?",
    "₹1000 ke andar best products dikhao",
    "Coupons aur free delivery kaise milegi?",
    "App me kaunsa button kahan hai? Guide karo"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    messages: List<AiChatBubble>,
    uiState: AiUiState,
    liveProducts: List<Product>,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onProductClick: (Product) -> Unit,
    onStatusMessage: (String) -> Unit,
    cloudStatusNotice: String? = null,
    onOpenPaymentHistory: (() -> Unit)? = null,
    onOpenOrders: (() -> Unit)? = null,
    onOpenAppGuide: (() -> Unit)? = null,
    onOpenCategories: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                onSendMessage(spoken)
                inputText = ""
            }
        }
    }

    LaunchedEffect(messages.size, uiState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val isSending = uiState is AiUiState.Loading || uiState is AiUiState.Streaming

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SupportAgent,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Trivokart AI Support", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "24x7 Customer Care • Orders, Refunds & Shopping",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_button")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear AI Chat")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(quickAssistantPrompts) { suggestion ->
                            AssistChip(
                                onClick = {
                                    if (!isSending) {
                                        onSendMessage(suggestion)
                                    }
                                },
                                label = { Text(suggestion, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Poochein — payment, refund, order ya product...") },
                            maxLines = 3,
                            shape = RoundedCornerShape(22.dp),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolkar poochein Trivokart Support se...")
                                        }
                                        try {
                                            voiceLauncher.launch(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            onStatusMessage("Voice input is not supported on this device.")
                                        }
                                    },
                                    modifier = Modifier.testTag("ai_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Speak to AI Support",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("ai_input_field")
                        )

                        FilledIconButton(
                            onClick = {
                                val text = inputText.trim()
                                if (text.isNotBlank() && !isSending) {
                                    inputText = ""
                                    onSendMessage(text)
                                }
                            },
                            enabled = inputText.isNotBlank() && !isSending,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.size(50.dp).testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send to AI Support",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = IndigoPrimary)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(IndigoPrimary, IndigoBright)))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.SupportAgent,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Trivokart Loyal Support AI",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Live help for your UPI payments, cancellation refunds, delivery OTPs, coupons & ${liveProducts.size} items (CEO Vault stays strictly private).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            if (onOpenPaymentHistory != null || onOpenOrders != null || onOpenAppGuide != null) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (onOpenPaymentHistory != null) {
                                        item {
                                            OutlinedButton(
                                                onClick = onOpenPaymentHistory,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("ai_jump_payment_history")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Payments,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Payment History", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    if (onOpenOrders != null) {
                                        item {
                                            OutlinedButton(
                                                onClick = onOpenOrders,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("ai_jump_orders")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocalShipping,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("My Orders", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    if (onOpenAppGuide != null) {
                                        item {
                                            OutlinedButton(
                                                onClick = onOpenAppGuide,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.testTag("ai_jump_app_guide")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.HelpOutline,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("App Guide", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!cloudStatusNotice.isNullOrBlank()) {
                item(key = "ai_cloud_notice") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().testTag("ai_cloud_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = cloudStatusNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { bubble ->
                val matchedProducts = remember(bubble.matchedProductIds, liveProducts) {
                    bubble.matchedProductIds.mapNotNull { id -> liveProducts.firstOrNull { it.id == id } }
                }
                AiBubbleItem(
                    bubble = bubble,
                    matchedProducts = matchedProducts,
                    onProductClick = onProductClick,
                    onQuickAction = { action ->
                        when (action) {
                            AiQuickAction.PAYMENT_HISTORY -> onOpenPaymentHistory?.invoke()
                            AiQuickAction.ORDERS -> onOpenOrders?.invoke()
                            AiQuickAction.APP_GUIDE -> onOpenAppGuide?.invoke()
                            AiQuickAction.CATEGORIES -> onOpenCategories?.invoke()
                        }
                    }
                )
            }

            when (uiState) {
                is AiUiState.Loading -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Trivokart AI Support aapka account & catalog check kar raha hai...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is AiUiState.Streaming -> {
                    item {
                        AiBubbleItem(
                            bubble = AiChatBubble(isUser = false, text = uiState.partialText),
                            matchedProducts = emptyList(),
                            onProductClick = onProductClick
                        )
                    }
                }
                is AiUiState.Error -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = uiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                val lastUserMsg = messages.lastOrNull { it.isUser }?.text
                                if (!lastUserMsg.isNullOrBlank()) {
                                    TextButton(onClick = { onSendMessage(lastUserMsg) }) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }
                AiUiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun AiBubbleItem(
    bubble: AiChatBubble,
    matchedProducts: List<Product>,
    onProductClick: (Product) -> Unit,
    onQuickAction: ((AiQuickAction) -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (bubble.isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (bubble.isUser) 18.dp else 4.dp,
                bottomEnd = if (bubble.isUser) 4.dp else 18.dp
            ),
            color = if (bubble.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            tonalElevation = if (bubble.isUser) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!bubble.isUser && bubble.sourceLabel.isNotBlank()) {
                    Text(
                        text = bubble.sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    text = bubble.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (bubble.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (!bubble.isUser && bubble.quickActions.isNotEmpty() && onQuickAction != null) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(bubble.quickActions, key = { "${bubble.id}_act_${it.name}" }) { action ->
                    val label = when (action) {
                        AiQuickAction.PAYMENT_HISTORY -> "Payment History"
                        AiQuickAction.ORDERS -> "My Orders"
                        AiQuickAction.APP_GUIDE -> "App Guide"
                        AiQuickAction.CATEGORIES -> "Categories"
                    }
                    AssistChip(
                        onClick = { onQuickAction(action) },
                        label = { Text(label, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (action) {
                                    AiQuickAction.PAYMENT_HISTORY -> Icons.Rounded.Payments
                                    AiQuickAction.ORDERS -> Icons.Rounded.LocalShipping
                                    AiQuickAction.APP_GUIDE -> Icons.Rounded.HelpOutline
                                    AiQuickAction.CATEGORIES -> Icons.Rounded.AutoAwesome
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("ai_bubble_action_${action.name.lowercase()}")
                    )
                }
            }
        }

        if (matchedProducts.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(matchedProducts, key = { "ai_prod_${it.id}" }) { product ->
                    Card(
                        onClick = { onProductClick(product) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.width(210.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductVisualArtwork(
                                categoryId = product.categoryId,
                                imageBase64 = product.imageBase64,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                                iconSizeDp = 22
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatInr(product.priceInr),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (product.stockCount > 0) "Tap to View • ${product.stockCount} left" else "Out of Stock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (product.stockCount > 0) MintSuccess else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
