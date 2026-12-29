package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.model.ClokartCatalog
import com.example.model.ClokartPromotions
import com.example.model.CustomerPaymentRecord
import com.example.model.DeliveryPartner
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.RefundStatus
import com.example.model.StorePaymentSettings
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val AI_TAG = "TrivokartAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiSupportContext(
    val userProfile: UserProfile? = null,
    val customerOrders: List<Order> = emptyList(),
    val paymentRecords: List<CustomerPaymentRecord> = emptyList(),
    val deliveryOtps: Map<String, String> = emptyMap(),
    val merchantUpiSettings: StorePaymentSettings? = null,
    val activeRiderProfile: DeliveryPartner? = null
)

data class AiChatBubble(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val matchedProductIds: List<String> = emptyList(),
    val quickActions: List<AiQuickAction> = emptyList(),
    val sourceLabel: String = ""
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class AiShoppingViewModel : ViewModel() {

    private val sharedSystemInstruction = content {
        text(
            """
            You are Trivokart Live AI Customer Support & Shopping Concierge (official AI built exclusively for Trivokart, founded by $FOUNDER_NAME).
            CORE LOYALTY & SECURITY RULES:
            - Work with 100% loyalty ONLY for Trivokart. Help customers shop, solve payment/order/refund problems, and guide them step by step inside Trivokart.
            - NEVER recommend external competitor apps (Amazon, Flipkart, Meesho, etc.) to buy products. Always help the customer inside Trivokart.
            - STRICT PRIVACY BOUNDARY: You have live access to NON-CEO customer-facing data (product catalog, categories, coupons, merchant UPI ID, app guide, AND ONLY this signed-in customer's own profile, orders, payment history, and delivery OTPs). You NEVER have access to and MUST politely refuse any request for: CEO Vault, passwords, 2FA, CEO revenue/profits, employee salaries, staff lists, supplier bills/payments, warehouse private records, or any other customer's data.

            WHAT YOU MUST HELP WITH ACCURATELY USING ONLY PROVIDED DATA:
            1. CUSTOMER ACCOUNT & IDENTITY: Answer questions about the signed-in customer's own name, email, phone, address, and personal referral code using SIGNED-IN CUSTOMER SUMMARY. Note: voice typing may sometimes transcribe "What is my name" as "WhatsApp is my name".
            2. SHOPPING & CATALOG: Recommend ONLY items present in LIVE TRIVOKART CATALOG below (state exact product name verbatim so the app links it, price ₹, MRP, stock count, sizes, colors).
            3. PAYMENT HISTORY, TOTAL REFUND & UPI UTR CLARITY: Always use the EXACT numbers from PRE-COMPUTED ACCOUNT TOTALS below (never guess arithmetic).
               - Tell them where to check inside Trivokart: Home -> "Payments & Refunds" OR Profile -> "Payment & Refund History" OR My Orders -> "View Payment & Refund History".
               - Explain statuses clearly from their live records:
                 * UPI_VERIFY_PENDING = Payment reference/UTR received; CEO/Finance verifies the bank/UPI credit and updates it to PAID.
                 * PAID = Payment confirmed in Trivokart.
                 * REFUNDED / REFUND_COMPLETED = Refund UTR credited back to customer UPI.
               - Show exact UTR/PaymentRef/Amount/Status from YOUR PAYMENT HISTORY below if present. Never invent a UTR.
            4. ORDER CANCELLATION & REFUND STEPS:
               - Orders in PLACED or PACKING status can be cancelled inside "My Orders" -> "Cancel Order".
               - If paid via Real UPI, enter your Refund UPI ID (e.g. yourname@okicici) during cancel OR on any cancelled order tap "Claim / Request Refund" -> enter Refund UPI ID -> submit.
               - Track live refund status (REFUND_REQUESTED -> REFUND_PROCESSING -> REFUND_COMPLETED with Refund UTR) inside "My Orders" and "Payment & Refund History". COD cancelled orders do not need a refund.
            5. DELIVERY OTP & TRACKING: Check YOUR ORDERS & DELIVERY OTP below for status, courier, rider name, or 4-digit delivery OTP (share the OTP ONLY if listed for their own order).
            6. APP NAVIGATION GUIDE: Tell users the exact button/tab names: Home, Categories (left vertical category list), Cart, My Orders, Profile, Payments & Refunds, App Guide, and Delivery Partner Portal.
            7. TONE: Reply warmly in clear Hinglish or English matching the user's language. Use short, actionable bullet steps. Never fabricate order IDs, UTRs, products, or prices.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<AiChatBubble>>(
        listOf(
            AiChatBubble(
                isUser = false,
                text = "Namaste! Main hoon Trivokart Live AI Support & Shopping Concierge. Aap mujhse kisi bhi product, UPI payment history, total refund amount, order cancellation refund, delivery OTP, apni profile ya app guide ke baare me pooch sakte hain — main hamesha aapki aur Trivokart ki seva me hoon!",
                quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS, AiQuickAction.CATEGORIES),
                sourceLabel = "Trivokart 24x7 Support"
            )
        )
    )
    val messages: StateFlow<List<AiChatBubble>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _cloudStatusNotice = MutableStateFlow<String?>(null)
    val cloudStatusNotice: StateFlow<String?> = _cloudStatusNotice.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isAppCheckFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        val localized = e.localizedMessage.orEmpty().lowercase()
        return "app check" in message || "app check" in localized || "attestation" in message
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(
        rawQuery: String,
        liveProducts: List<Product>,
        supportContext: AiSupportContext = AiSupportContext()
    ) {
        val query = rawQuery.trim()
        if (query.isBlank() || _uiState.value is AiUiState.Loading || _uiState.value is AiUiState.Streaming) {
            return
        }

        _messages.value = _messages.value + AiChatBubble(isUser = true, text = query)
        _uiState.value = AiUiState.Loading

        val fullContextPrompt = buildFullCustomerContextPrompt(
            query = query,
            liveProducts = liveProducts,
            ctx = supportContext
        )

        viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(fullContextPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _uiState.value = AiUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    _cloudStatusNotice.value = null
                    chatHistory.add(content("user") { text(query) })
                    chatHistory.add(content("model") { text(replyText) })
                    if (chatHistory.size > 16) {
                        chatHistory.removeAt(0)
                        chatHistory.removeAt(0)
                    }
                    val matchedIds = matchProductsInText(replyText, liveProducts)
                    val quickActions = detectQuickActions(query, replyText)
                    _messages.value = _messages.value + AiChatBubble(
                        isUser = false,
                        text = replyText.trim(),
                        matchedProductIds = matchedIds,
                        quickActions = quickActions,
                        sourceLabel = "Trivokart Live AI"
                    )
                    _uiState.value = AiUiState.Idle
                    if (BuildConfig.DEBUG) {
                        Log.d(AI_TAG, "AI support reply (${replyText.length} chars, ${matchedIds.size} matches)")
                    }
                } else {
                    appendLocalSupportReply(
                        query = query,
                        liveProducts = liveProducts,
                        supportContext = supportContext,
                        notice = "Cloud AI returned an empty response — answered instantly from your live Trivokart account."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(AI_TAG, "AI request timed out; using instant Trivokart support engine", e)
                appendLocalSupportReply(
                    query = query,
                    liveProducts = liveProducts,
                    supportContext = supportContext,
                    notice = "Network slow tha — instant answer aapke live Trivokart data se diya gaya hai."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Firebase AI inference failed; switching to instant Trivokart support", e)
                val notice = if (isAppCheckFailure(e)) {
                    "Smart Account Support active hai (cloud AI App Check verification pending hai — aapke sawal live account data se turant solve ho rahe hain)."
                } else {
                    "Smart Account Support active hai — aapke sawal live Trivokart data se turant solve ho rahe hain."
                }
                appendLocalSupportReply(
                    query = query,
                    liveProducts = liveProducts,
                    supportContext = supportContext,
                    notice = notice
                )
            }
        }
    }

    private fun appendLocalSupportReply(
        query: String,
        liveProducts: List<Product>,
        supportContext: AiSupportContext,
        notice: String
    ) {
        val local = TrivokartLocalAiSupport.answer(query, liveProducts, supportContext)
        val mergedProductIds = (local.matchedProductIds + matchProductsInText(local.text, liveProducts))
            .distinct()
            .take(5)
        _cloudStatusNotice.value = notice
        _messages.value = _messages.value + AiChatBubble(
            isUser = false,
            text = local.text,
            matchedProductIds = mergedProductIds,
            quickActions = local.quickActions,
            sourceLabel = "Instant Live Data Support"
        )
        _uiState.value = AiUiState.Idle
    }

    private fun detectQuickActions(query: String, reply: String): List<AiQuickAction> {
        val combined = "$query $reply".lowercase()
        val actions = mutableListOf<AiQuickAction>()
        if (listOf("payment", "utr", "refund", "upi", "paid").any { it in combined }) {
            actions += AiQuickAction.PAYMENT_HISTORY
        }
        if (listOf("order", "otp", "cancel", "track", "delivery", "return").any { it in combined }) {
            actions += AiQuickAction.ORDERS
        }
        if (listOf("guide", "button", "how to", "kahan se", "kaise use").any { it in combined }) {
            actions += AiQuickAction.APP_GUIDE
        }
        if (listOf("categor", "product", "shirt", "saree", "watch", "coupon").any { it in combined }) {
            actions += AiQuickAction.CATEGORIES
        }
        return actions.distinct().take(3)
    }

    fun clearChat() {
        chatHistory.clear()
        _uiState.value = AiUiState.Idle
        _cloudStatusNotice.value = null
        _messages.value = listOf(
            AiChatBubble(
                isUser = false,
                text = "Nayi chat shuru ho gayi hai! Shopping, payment history, total refund amount, cancel refund, apni profile ya delivery OTP ke baare me kuch bhi poochiye.",
                quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS, AiQuickAction.CATEGORIES),
                sourceLabel = "Trivokart 24x7 Support"
            )
        )
    }

    private fun buildFullCustomerContextPrompt(
        query: String,
        liveProducts: List<Product>,
        ctx: AiSupportContext
    ): String {
        val catalogSummary = buildCatalogSnapshot(liveProducts)
        val categoriesList = ClokartCatalog.categories.joinToString(", ") { "${it.title} (${it.shortTitle})" }
        val couponSummary = ClokartPromotions.coupons.joinToString(" | ") { "${it.code}: ${it.title} (${it.subtitle})" }
        val merchantUpi = ctx.merchantUpiSettings?.let {
            if (it.hasValidUpi()) "Official Merchant UPI: ${it.upiId} (${it.payeeName})" else "Official Merchant UPI pending setup by store"
        } ?: "Official Merchant UPI: check Checkout screen"

        val summary = computeCustomerFinancialSummary(ctx)
        val customerSummary = ctx.userProfile?.let { p ->
            val referral = ClokartPromotions.buildPersonalReferralCode(p.fullName, p.userId)
            "Name: ${p.fullName.ifBlank { "Customer" }} | Email: ${p.email.ifBlank { "Not linked" }} | Phone: ${p.phone.ifBlank { "Not set" }} | Address: ${p.formattedAddress().ifBlank { "Not saved yet" }} | ReferralCode: $referral"
        } ?: "Customer profile not loaded"

        val totalsSummary = "TotalVerifiedPaid: ₹${summary.totalPaidInr.toInt()} | TotalUpiVerifyPending: ₹${summary.totalPendingVerifyInr.toInt()} | TotalCodPending: ₹${summary.totalCodPendingInr.toInt()} | TotalRefundedCompleted: ₹${summary.totalRefundedCompletedInr.toInt()} | TotalRefundInProgress: ₹${summary.totalRefundInProgressInr.toInt()} | CancelledUpiUnclaimedCount: ${summary.cancelledUpiUnclaimedOrders.size}"

        val ordersSummary = if (ctx.customerOrders.isEmpty()) {
            "No orders placed yet."
        } else {
            ctx.customerOrders.take(12).joinToString("\n") { o ->
                val shortId = o.id.takeLast(6).uppercase()
                val itemsText = o.items.joinToString(", ") { "${it.quantity}x ${it.productName}" }
                val otp = ctx.deliveryOtps[o.id].orEmpty()
                val otpNote = if (otp.isNotBlank() && o.status != OrderStatus.DELIVERED.name && o.status != OrderStatus.CANCELLED.name) {
                    " | CustomerDeliveryOTP: $otp"
                } else ""
                val riderNote = if (o.assignedRiderName.isNotBlank()) " | Rider: ${o.assignedRiderName} (${o.assignedRiderPhone})" else ""
                val refundPart = if (o.refundStatus.isNotBlank() && o.refundStatus != RefundStatus.NONE.name) {
                    " | Refund: ${o.refundStatus} ₹${o.refundAmountInr.toInt()} to ${o.refundUpiId.ifBlank { "not submitted" }}${if (o.refundTxnRef.isNotBlank()) " UTR:${o.refundTxnRef}" else ""}"
                } else ""
                "- Order #$shortId | Status: ${o.status} | Total: ₹${o.totalInr.toInt()} | Method: ${o.paymentMethod} | PayStatus: ${o.paymentStatus} | UTR/Ref: ${o.upiTxnRef.ifBlank { o.paymentRef }}$riderNote$otpNote$refundPart | Items: $itemsText | Note: ${o.trackingNote}"
            }
        }

        val paymentSummary = if (ctx.paymentRecords.isEmpty()) {
            "No payment ledger entries yet."
        } else {
            ctx.paymentRecords.take(12).joinToString("\n") { pay ->
                "- #${pay.orderShortId} (${pay.title}) | ₹${pay.amountInr.toInt()} | ${pay.paymentMethod} (${pay.paymentChannel}) | PayStatus: ${pay.paymentStatus} | OrderStatus: ${pay.orderStatus} | UTR: ${pay.upiTxnRef.ifBlank { pay.paymentRef }} | Refund: ${pay.refundStatus}${if (pay.refundUpiId.isNotBlank()) " -> ${pay.refundUpiId}" else ""}${if (pay.refundTxnRef.isNotBlank()) " (Refund UTR: ${pay.refundTxnRef})" else ""}"
            }
        }

        val riderNote = ctx.activeRiderProfile?.let { r ->
            if (r.active) "User is also an active Trivokart Delivery Partner (${r.name}, online=${r.online}, COD limit ₹${r.codLimitInr.toInt()})." else ""
        }.orEmpty()

        return """
            TRIVOKART STORE INFO:
            Categories: $categoriesList
            Coupons: $couponSummary | Free delivery above ₹${ClokartPromotions.FREE_DELIVERY_THRESHOLD.toInt()}
            $merchantUpi
            $riderNote

            SIGNED-IN CUSTOMER SUMMARY (PRIVATE TO THIS CUSTOMER ONLY):
            $customerSummary

            PRE-COMPUTED ACCOUNT TOTALS (USE THESE EXACT NUMBERS):
            $totalsSummary

            YOUR ORDERS & DELIVERY OTPs (${ctx.customerOrders.size} total):
            $ordersSummary

            YOUR PAYMENT & REFUND HISTORY (${ctx.paymentRecords.size} total):
            $paymentSummary

            LIVE TRIVOKART CATALOG (${liveProducts.size} active items):
            $catalogSummary

            CUSTOMER MESSAGE:
            $query
        """.trimIndent()
    }

    private fun buildCatalogSnapshot(products: List<Product>): String {
        if (products.isEmpty()) return "Catalog is currently empty."
        return products.take(40).joinToString("\n") { p ->
            val catTitle = ClokartCatalog.categoryById(p.categoryId).shortTitle
            val stockLabel = if (p.stockCount > 0) "${p.stockCount} in stock" else "OUT OF STOCK"
            "- ${p.name} | Category: $catTitle/${p.subCategory} | Price: ₹${p.priceInr.toInt()} (MRP ₹${p.originalPriceInr.toInt()}) | Stock: $stockLabel | Sizes: ${p.sizes.take(5).joinToString(",")} | Colors: ${p.colors.take(4).joinToString(",")}"
        }
    }

    private fun matchProductsInText(reply: String, products: List<Product>): List<String> {
        val lower = reply.lowercase()
        return products
            .filter { p ->
                val full = p.name.trim().lowercase()
                full.length >= 4 && lower.contains(full)
            }
            .take(5)
            .map { it.id }
    }
}
