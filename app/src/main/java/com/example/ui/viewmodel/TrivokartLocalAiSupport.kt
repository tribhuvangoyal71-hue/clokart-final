package com.example.ui.viewmodel

import com.example.model.ClokartCatalog
import com.example.model.ClokartPromotions
import com.example.model.FOUNDER_NAME
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.RefundStatus
import java.util.Locale

enum class AiQuickAction {
    PAYMENT_HISTORY,
    ORDERS,
    APP_GUIDE,
    CATEGORIES
}

data class LocalAiAnswer(
    val text: String,
    val quickActions: List<AiQuickAction> = emptyList(),
    val matchedProductIds: List<String> = emptyList()
)

/**
 * Computed, deduplicated financial summary for the currently signed-in customer only.
 * Shared between the live Gemini prompt and the always-on local support engine so
 * arithmetic (total refunded, total paid, pending verification) is always exact.
 */
data class CustomerFinancialSummary(
    val totalPaidInr: Double,
    val totalPendingVerifyInr: Double,
    val totalCodPendingInr: Double,
    val totalRefundedCompletedInr: Double,
    val totalRefundInProgressInr: Double,
    val cancelledUpiUnclaimedOrders: List<Order>,
    val refundedOrPendingOrders: List<Order>,
    val totalPaymentEntries: Int
)

fun computeCustomerFinancialSummary(ctx: AiSupportContext): CustomerFinancialSummary {
    val ordersById = ctx.customerOrders.associateBy { it.id }

    var paid = 0.0
    var pendingVerify = 0.0
    var codPending = 0.0

    val handledOrderIds = mutableSetOf<String>()
    for (rec in ctx.paymentRecords) {
        handledOrderIds += rec.orderId
        when (rec.paymentStatus.uppercase(Locale.ROOT)) {
            "PAID", "CONFIRMED", "VERIFIED" -> paid += rec.amountInr
            "UPI_VERIFY_PENDING", "PENDING_VERIFICATION" -> pendingVerify += rec.amountInr
            "PENDING_COD" -> {
                if (rec.orderStatus != OrderStatus.CANCELLED.name) {
                    codPending += rec.amountInr
                }
            }
        }
    }
    // Include any order that hasn't emitted a CustomerPaymentRecord yet.
    for (o in ctx.customerOrders) {
        if (o.id in handledOrderIds) continue
        when (o.paymentStatus.uppercase(Locale.ROOT)) {
            "PAID", "CONFIRMED", "VERIFIED" -> paid += o.totalInr
            "UPI_VERIFY_PENDING", "PENDING_VERIFICATION" -> pendingVerify += o.totalInr
            "PENDING_COD" -> {
                if (o.status != OrderStatus.CANCELLED.name) {
                    codPending += o.totalInr
                }
            }
        }
    }

    var refundedCompleted = 0.0
    var refundInProgress = 0.0
    val refundTrackedIds = mutableSetOf<String>()
    val refundOrders = mutableListOf<Order>()
    val unclaimedCancelledUpi = mutableListOf<Order>()

    for (o in ctx.customerOrders) {
        val effectiveRefund = resolveOrderRefundStatus(o, ctx)
        val effectiveAmount = resolveOrderRefundAmount(o, ctx)
        when (effectiveRefund) {
            RefundStatus.REFUND_COMPLETED -> {
                refundedCompleted += effectiveAmount
                refundTrackedIds += o.id
                refundOrders += o
            }
            RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> {
                refundInProgress += effectiveAmount
                refundTrackedIds += o.id
                refundOrders += o
            }
            RefundStatus.NONE -> {
                if (o.status == OrderStatus.CANCELLED.name && o.paymentMethod == PaymentMethod.ONLINE.name) {
                    unclaimedCancelledUpi += o
                }
            }
            RefundStatus.NOT_REQUIRED, RefundStatus.REFUND_DECLINED -> {
                if (effectiveRefund == RefundStatus.REFUND_DECLINED) {
                    refundTrackedIds += o.id
                    refundOrders += o
                }
            }
        }
    }

    // Account for any standalone payment record whose order isn't in customerOrders snapshot yet.
    for (rec in ctx.paymentRecords) {
        if (rec.orderId in refundTrackedIds) continue
        if (rec.orderId in ordersById) continue
        val st = RefundStatus.fromRaw(rec.refundStatus)
        val amt = if (rec.refundAmountInr > 0.0) rec.refundAmountInr else rec.amountInr
        when (st) {
            RefundStatus.REFUND_COMPLETED -> refundedCompleted += amt
            RefundStatus.REFUND_REQUESTED, RefundStatus.REFUND_PROCESSING -> refundInProgress += amt
            else -> Unit
        }
    }

    return CustomerFinancialSummary(
        totalPaidInr = paid,
        totalPendingVerifyInr = pendingVerify,
        totalCodPendingInr = codPending,
        totalRefundedCompletedInr = refundedCompleted,
        totalRefundInProgressInr = refundInProgress,
        cancelledUpiUnclaimedOrders = unclaimedCancelledUpi,
        refundedOrPendingOrders = refundOrders,
        totalPaymentEntries = ctx.paymentRecords.size.coerceAtLeast(ctx.customerOrders.size)
    )
}

private fun resolveOrderRefundStatus(o: Order, ctx: AiSupportContext): RefundStatus {
    val fromOrder = RefundStatus.fromRaw(o.refundStatus)
    if (fromOrder != RefundStatus.NONE) return fromOrder
    val fromPay = ctx.paymentRecords.firstOrNull { it.orderId == o.id }?.refundStatus.orEmpty()
    return RefundStatus.fromRaw(fromPay)
}

private fun resolveOrderRefundAmount(o: Order, ctx: AiSupportContext): Double {
    if (o.refundAmountInr > 0.0) return o.refundAmountInr
    val fromPay = ctx.paymentRecords.firstOrNull { it.orderId == o.id }?.refundAmountInr ?: 0.0
    if (fromPay > 0.0) return fromPay
    return o.totalInr
}

object TrivokartLocalAiSupport {

    private val budgetRegex = Regex(
        "(?:under|below|less\\s+than|ke\\s+andar|se\\s+kam|max|budget|upto|up\\s+to)\\s*[₹rs.]*\\s*(\\d{2,6})|[₹rs.]+\\s*(\\d{2,6})\\s*(?:ke\\s+andar|under|below|se\\s+kam|tak)",
        RegexOption.IGNORE_CASE
    )
    private val plainPriceRegex = Regex("(\\d{3,6})\\s*(?:rs|inr|rupee|rupaye|₹)", RegexOption.IGNORE_CASE)

    private val restrictedTerms = listOf(
        "ceo vault", "vault", "password", "passcode", "2fa", "totp", "pin code of ceo",
        "admin password", "security code", "employee salary", "salary", "payroll",
        "staff list", "employees list", "office employee", "supplier", "vendor bill",
        "company profit", "total profit", "ceo revenue", "company revenue", "margin",
        "earnings of company", "turnover", "other customer", "dusre customer",
        "kisi aur ka", "warehouse secret", "private record", "secret key", "api key"
    )

    private val competitorTerms = listOf(
        "amazon", "flipkart", "meesho", "myntra", "ajio", "snapdeal", "nykaa"
    )

    private val stopWords = setOf(
        "show", "me", "find", "give", "want", "need", "best", "good", "please", "dikhao",
        "batao", "hai", "hain", "kya", "mujhe", "chahiye", "under", "below", "ke", "andar",
        "ka", "ki", "ko", "se", "par", "pe", "in", "for", "with", "the", "a", "an", "and",
        "or", "any", "some", "list", "all", "products", "product", "item", "items", "buy",
        "price", "rate", "rupees", "rs", "inr", "cheap", "sasta", "affordable", "wala", "wali"
    )

    fun answer(
        query: String,
        liveProducts: List<Product>,
        ctx: AiSupportContext
    ): LocalAiAnswer {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val summary = computeCustomerFinancialSummary(ctx)

        // 1. Strict Privacy Shield — NEVER leak CEO Vault, passwords, salaries, suppliers, or other users.
        if (restrictedTerms.any { normalized.contains(it) }) {
            return LocalAiAnswer(
                text = buildString {
                    append("Maaf kijiye — suraksha (security) ke liye Trivokart AI ko CEO Vault, passwords, 2FA, company profit/revenue, employee salaries, supplier bills ya kisi aur customer ka data dekhne ka access nahi hai.\n\n")
                    append("Main sirf aapke apne account (naam, orders, payment history, refund status, delivery OTP), Trivokart products, coupons aur app guide me madad kar sakta hoon.")
                },
                quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS, AiQuickAction.APP_GUIDE)
            )
        }

        // 2. Loyalty rule for competitor apps.
        if (competitorTerms.any { normalized.contains(it) }) {
            return LocalAiAnswer(
                text = "Main 100% Trivokart (founded by $FOUNDER_NAME) ke saath hoon — isliye dusre shopping apps recommend nahi karta. Aap batayein aapko kaunsa product ya kis budget me chahiye, main aapko Trivokart ke best live items aur coupons turant dikha dunga!",
                quickActions = listOf(AiQuickAction.CATEGORIES)
            )
        }

        // 3. Profile / Name / Identity (also catches common voice-typing typo "whatsapp is my name").
        if (matchesProfileQuery(normalized)) {
            return buildProfileAnswer(ctx)
        }

        // 4. Refund total & refund status (checked BEFORE general payment query so refund questions get exact refund math).
        if (matchesRefundQuery(normalized)) {
            return buildRefundAnswer(ctx, summary)
        }

        // 5. Payment history, UPI, UTR, bank deduction clarity.
        if (matchesPaymentQuery(normalized)) {
            return buildPaymentAnswer(ctx, summary)
        }

        // 6. Delivery OTP, order status, tracking, cancel/return help.
        if (matchesOrderOrOtpQuery(normalized)) {
            return buildOrdersAnswer(ctx, normalized)
        }

        // 7. Rider portal help (only detailed if user is an active delivery partner or asking about rider login).
        if (matchesRiderQuery(normalized)) {
            return buildRiderAnswer(ctx)
        }

        // 8. Coupons, offers, free delivery & referral code.
        if (matchesPromoOrReferralQuery(normalized)) {
            return buildPromoAnswer(ctx)
        }

        // 9. App navigation guide ("kahan se kya dabaye").
        if (matchesGuideQuery(normalized)) {
            return buildGuideAnswer(normalized)
        }

        // 10. Catalog, product search, category browsing, budget shopping.
        val productReply = buildCatalogAnswer(normalized, liveProducts)
        if (productReply != null) {
            return productReply
        }

        // 11. Greetings / Thanks / Identity / Capabilities.
        if (matchesGreeting(normalized)) {
            val firstName = ctx.userProfile?.fullName?.trim()?.substringBefore(" ").orEmpty()
            val greetName = if (firstName.isNotBlank()) " $firstName ji" else ""
            return LocalAiAnswer(
                text = buildString {
                    append("Namaste$greetName! Main hoon Trivokart Live Support AI.\n\n")
                    append("Aap mujhse ye sab pooch sakte hain:\n")
                    append("• \"Abhi tak kitna amount refund hua hai?\"\n")
                    append("• \"Meri payment history aur UTR status dikhao\"\n")
                    append("• \"Mere order aur delivery OTP ka status?\"\n")
                    append("• \"Mera naam aur account details kya hain?\"\n")
                    append("• \"₹1000 ke andar best products / sarees / watches\"\n")
                    append("• \"Coupons aur app guide batao\"")
                },
                quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS, AiQuickAction.CATEGORIES)
            )
        }

        if (matchesThanks(normalized)) {
            return LocalAiAnswer(
                text = "Aapka swagat hai! Trivokart par shopping aur bharose ke liye dhanyavaad. Kuch aur poochhna ho to kabhi bhi message ya mic se bolkar pooch lein!",
                quickActions = listOf(AiQuickAction.CATEGORIES)
            )
        }

        // 12. General "what can you do" / smart live overview catch-all (zero dead-end errors!).
        return buildSmartOverviewFallback(ctx, summary, liveProducts)
    }

    private fun matchesProfileQuery(n: String): Boolean =
        listOf(
            "my name", "what is my name", "whatsapp is my name", "whats my name",
            "who am i", "mera naam", "mera name", "naam kya", "account detail",
            "my profile", "meri profile", "my email", "mera email", "my phone",
            "mera number", "my address", "mera address", "mera pata", "saved address",
            "logged in as", "kaun sa account"
        ).any { n.contains(it) }

    private fun matchesRefundQuery(n: String): Boolean =
        listOf(
            "refund", "refnd", "wapas", "paise wapas", "paisa wapas", "money back",
            "claim", "kitna amount refund", "kitna refund", "refund status", "refund utr",
            "cancel hua", "cancelled order", "cancellation"
        ).any { n.contains(it) } && !n.contains("how to cancel")

    private fun matchesPaymentQuery(n: String): Boolean =
        listOf(
            "payment", "paymnt", "history", "utr", "upi", "gpay", "phonepe", "paytm",
            "bhim", "deduct", "kat gaye", "kat gaya", "paisa kat", "paise kat",
            "transaction", "receipt", "merchant upi", "paid amount", "kitna pay"
        ).any { n.contains(it) }

    private fun matchesOrderOrOtpQuery(n: String): Boolean =
        listOf(
            "order", "track", "otp", "delivery otp", "delivery status", "rider name",
            "courier", "awb", "shipped", "packing", "delivered", "return", "replace",
            "exchange", "how to cancel", "cancel kaise", "kahan pahucha", "kab aayega"
        ).any { n.contains(it) }

    private fun matchesRiderQuery(n: String): Boolean =
        listOf(
            "delivery partner", "rider login", "rider kaise", "biker", "delivery boy",
            "pickup", "cod limit", "cod settle", "warehouse pickup", "delivery ka kaam"
        ).any { n.contains(it) }

    private fun matchesPromoOrReferralQuery(n: String): Boolean =
        listOf(
            "coupon", "promo", "offer", "code", "freeship", "free delivery",
            "delivery fee", "delivery charge", "referral", "refer", "invite", "share app"
        ).any { n.contains(it) }

    private fun matchesGuideQuery(n: String): Boolean =
        listOf(
            "guide", "how to use", "kaise use", "kahan se", "kaha se", "kya dabaye",
            "kaunsa button", "app guide", "help", "navigate", "category kahan", "tutorial",
            "step by step", "samjhao"
        ).any { n.contains(it) }

    private fun matchesGreeting(n: String): Boolean {
        val cleaned = n.replace(Regex("[^a-z ]"), "").trim()
        return cleaned in setOf(
            "hi", "hii", "hello", "hey", "namaste", "namaskar", "good morning",
            "good afternoon", "good evening", "kaise ho", "how are you", "yo", "hlo"
        ) || cleaned.startsWith("hi ") || cleaned.startsWith("hello ") || cleaned.startsWith("namaste")
    }

    private fun matchesThanks(n: String): Boolean =
        listOf("thank", "thanks", "dhanyavaad", "dhanyawad", "shukriya", "thx", "awesome", "great job")
            .any { n.contains(it) }

    private fun buildProfileAnswer(ctx: AiSupportContext): LocalAiAnswer {
        val p = ctx.userProfile
        if (p == null) {
            return LocalAiAnswer(
                text = "Aapki profile abhi load ho rahi hai. Thodi der baad dobara poochein ya Home -> Profile tab me check karein.",
                quickActions = listOf(AiQuickAction.APP_GUIDE)
            )
        }
        val referral = ClokartPromotions.buildPersonalReferralCode(p.fullName, p.userId)
        val text = buildString {
            append("Aapki Trivokart Account Details:\n")
            append("• Naam: ${p.fullName.ifBlank { "Set nahi hai (Profile me save karein)" }}\n")
            append("• Email: ${p.email.ifBlank { "Linked nahi hai" }}\n")
            append("• Phone: ${p.phone.ifBlank { "Set nahi hai (Profile me add karein)" }}\n")
            append("• Saved Address: ${p.formattedAddress().ifBlank { "Abhi save nahi hai" }}\n")
            append("• Aapka Referral Code: $referral\n\n")
            append("In details ko update karne ke liye Home -> top right Profile icon par tap karein.")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.ORDERS, AiQuickAction.PAYMENT_HISTORY)
        )
    }

    private fun buildRefundAnswer(
        ctx: AiSupportContext,
        summary: CustomerFinancialSummary
    ): LocalAiAnswer {
        val text = buildString {
            append("Aapka Live Refund Summary:\n")
            append("• Abhi tak Refunded (Completed): ₹${summary.totalRefundedCompletedInr.toInt()}\n")
            append("• Refund Requested / Processing: ₹${summary.totalRefundInProgressInr.toInt()}\n")
            if (summary.cancelledUpiUnclaimedOrders.isNotEmpty()) {
                val unclaimedTotal = summary.cancelledUpiUnclaimedOrders.sumOf { it.totalInr }
                append("• Claim karne ke liye Pending Cancelled UPI Orders: ${summary.cancelledUpiUnclaimedOrders.size} (Total ₹${unclaimedTotal.toInt()})\n")
            }

            if (summary.refundedOrPendingOrders.isNotEmpty()) {
                append("\nOrder-wise Refund Details:\n")
                summary.refundedOrPendingOrders.take(8).forEach { o ->
                    val shortId = o.id.takeLast(6).uppercase(Locale.ROOT)
                    val st = resolveOrderRefundStatus(o, ctx)
                    val amt = resolveOrderRefundAmount(o, ctx).toInt()
                    val upi = o.refundUpiId.ifBlank {
                        ctx.paymentRecords.firstOrNull { it.orderId == o.id }?.refundUpiId.orEmpty()
                    }
                    val utr = o.refundTxnRef.ifBlank {
                        ctx.paymentRecords.firstOrNull { it.orderId == o.id }?.refundTxnRef.orEmpty()
                    }
                    append("• Order #$shortId — ₹$amt | ${st.label}")
                    if (upi.isNotBlank()) append(" | UPI: $upi")
                    if (utr.isNotBlank()) append(" | Refund UTR: $utr")
                    append("\n")
                }
            } else if (summary.cancelledUpiUnclaimedOrders.isNotEmpty()) {
                append("\nAapke ye Cancelled UPI orders refund claim ke liye ready hain:\n")
                summary.cancelledUpiUnclaimedOrders.take(5).forEach { o ->
                    append("• Order #${o.id.takeLast(6).uppercase(Locale.ROOT)} — ₹${o.totalInr.toInt()} (Status: Cancelled)\n")
                }
            } else {
                append("\nAbhi aapke account me koi refund completed ya requested nahi hai.\n")
            }

            append("\nRefund kaise claim aur track karein:\n")
            append("1. Bottom bar me \"My Orders\" kholein.\n")
            append("2. Cancelled UPI order par \"Claim / Request Refund\" dabayein aur apna Refund UPI ID (jaise name@okicici) submit karein.\n")
            append("3. Live status (REFUND_REQUESTED → REFUND_PROCESSING → REFUND_COMPLETED with UTR) niche \"Payment History\" button me dekhein.")
            append("\nNote: COD cancelled orders me online refund ki zaroorat nahi hoti.")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS)
        )
    }

    private fun buildPaymentAnswer(
        ctx: AiSupportContext,
        summary: CustomerFinancialSummary
    ): LocalAiAnswer {
        val text = buildString {
            append("Aapka Live Payment & UPI History Summary:\n")
            append("• Total Verified Paid: ₹${summary.totalPaidInr.toInt()}\n")
            append("• UPI Verification Pending: ₹${summary.totalPendingVerifyInr.toInt()}\n")
            append("• Total Refunded: ₹${summary.totalRefundedCompletedInr.toInt()}\n")
            if (summary.totalRefundInProgressInr > 0.0) {
                append("• Refund Processing/Requested: ₹${summary.totalRefundInProgressInr.toInt()}\n")
            }
            if (summary.totalCodPendingInr > 0.0) {
                append("• Active COD Payable: ₹${summary.totalCodPendingInr.toInt()}\n")
            }

            ctx.merchantUpiSettings?.let {
                if (it.hasValidUpi()) {
                    append("• Official Trivokart UPI: ${it.upiId} (${it.payeeName})\n")
                }
            }

            if (ctx.paymentRecords.isNotEmpty()) {
                append("\nRecent Payment Records (${ctx.paymentRecords.size}):\n")
                ctx.paymentRecords.take(8).forEach { pay ->
                    val ref = pay.upiTxnRef.ifBlank { pay.paymentRef }.ifBlank { "Pending" }
                    val channel = pay.paymentChannel.ifBlank { pay.paymentMethod }
                    append("• #${pay.orderShortId} (${pay.title}) — ₹${pay.amountInr.toInt()} | $channel | Pay: ${pay.paymentStatus} | UTR: $ref")
                    if (pay.refundStatus.isNotBlank() && pay.refundStatus != RefundStatus.NONE.name) {
                        append(" | Refund: ${pay.refundStatus}")
                    }
                    append("\n")
                }
            } else if (ctx.customerOrders.isNotEmpty()) {
                append("\nRecent Order Payments (${ctx.customerOrders.size}):\n")
                ctx.customerOrders.take(6).forEach { o ->
                    val ref = o.upiTxnRef.ifBlank { o.paymentRef }.ifBlank { "Pending" }
                    append("• #${o.id.takeLast(6).uppercase(Locale.ROOT)} — ₹${o.totalInr.toInt()} | ${o.paymentMethod} | ${o.paymentStatus} | UTR: $ref\n")
                }
            } else {
                append("\nAbhi tak koi payment record nahi mila hai.\n")
            }

            append("\nStatus ka matlab:\n")
            append("• UPI_VERIFY_PENDING: Aapka UTR receive ho gaya hai; team bank/UPI credit verify karke PAID update karegi.\n")
            append("• PAID: Payment Trivokart me confirm ho chuka hai.\n")
            append("• REFUNDED / REFUND_COMPLETED: Refund aapke UPI par bhej diya gaya hai.\n\n")
            append("Puri history dekhne ke liye niche \"Payment History\" button dabayein (ya Home → Payments & Refunds).")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS)
        )
    }

    private fun buildOrdersAnswer(ctx: AiSupportContext, normalized: String): LocalAiAnswer {
        if (normalized.contains("cancel kaise") || normalized.contains("how to cancel")) {
            return LocalAiAnswer(
                text = "Order Cancel aur Refund Steps:\n" +
                    "1. \"My Orders\" kholein.\n" +
                    "2. Jo order PLACED ya PACKING status me hai us par \"Cancel Order\" dabayein.\n" +
                    "3. Agar Real UPI se pay kiya tha to apna Refund UPI ID daalein.\n" +
                    "4. Cancel ke baad refund status \"Payment History\" me live dikhta rahega.",
                quickActions = listOf(AiQuickAction.ORDERS, AiQuickAction.PAYMENT_HISTORY)
            )
        }

        if (ctx.customerOrders.isEmpty()) {
            return LocalAiAnswer(
                text = "Abhi aapke account me koi order nahi hai. Categories ya Home se apna pasandida product chunein aur Cart se checkout karein!",
                quickActions = listOf(AiQuickAction.CATEGORIES)
            )
        }

        val text = buildString {
            append("Aapke Recent Orders (${ctx.customerOrders.size} total):\n")
            ctx.customerOrders.take(8).forEach { o ->
                val shortId = o.id.takeLast(6).uppercase(Locale.ROOT)
                val statusLabel = OrderStatus.fromRaw(o.status).label
                val itemsText = o.items.take(3).joinToString(", ") { "${it.quantity}x ${it.productName}" }
                append("• Order #$shortId — $statusLabel | ₹${o.totalInr.toInt()} | ${o.paymentMethod}\n")
                if (itemsText.isNotBlank()) append("  Items: $itemsText\n")
                if (o.assignedRiderName.isNotBlank()) {
                    append("  Rider: ${o.assignedRiderName}")
                    if (o.assignedRiderPhone.isNotBlank()) append(" (${o.assignedRiderPhone})")
                    append("\n")
                } else if (o.courierPartner.isNotBlank()) {
                    append("  Courier: ${o.courierPartner}")
                    if (o.awbNumber.isNotBlank()) append(" | AWB: ${o.awbNumber}")
                    append("\n")
                }
                val otp = ctx.deliveryOtps[o.id].orEmpty()
                if (otp.isNotBlank() && o.status != OrderStatus.DELIVERED.name && o.status != OrderStatus.CANCELLED.name) {
                    append("  Delivery OTP: $otp (sirf saman milne par rider ko batayein)\n")
                }
                val rStatus = resolveOrderRefundStatus(o, ctx)
                if (rStatus != RefundStatus.NONE && rStatus != RefundStatus.NOT_REQUIRED) {
                    append("  Refund: ${rStatus.label} (₹${resolveOrderRefundAmount(o, ctx).toInt()})\n")
                }
            }
            append("\nDetails, Cancel Order, Return/Replacement ya Refund Claim ke liye niche \"My Orders\" dabayein.")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.ORDERS, AiQuickAction.PAYMENT_HISTORY)
        )
    }

    private fun buildRiderAnswer(ctx: AiSupportContext): LocalAiAnswer {
        val rider = ctx.activeRiderProfile
        val text = buildString {
            if (rider != null && rider.active) {
                append("Aap Trivokart Delivery Partner ke roop me active hain:\n")
                append("• Naam: ${rider.name}\n")
                append("• Status: ${if (rider.online) "ONLINE (Orders ready)" else "OFFLINE"}\n")
                append("• COD Safety Limit: ₹${rider.codLimitInr.toInt()}\n\n")
            }
            append("Delivery Rider Login & Work Process (CEO Vault ke bahar):\n")
            append("1. Login screen par \"Delivery Partner\" portal chunein.\n")
            append("2. Email, Phone No., apna Face Photo aur company dwara diya gaya 6-digit OTP daalkar account active karein.\n")
            append("3. Rider Portal me Active Warehouse pickup address + Google Maps button milega.\n")
            append("4. Customer ke paas pahuchkar \"Generate OTP\" dabayein, customer se OTP lekar verify karein aur slide karke order deliver karein.\n")
            append("5. COD cash ko turant company ke UPI/desk par jama karein.")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.APP_GUIDE)
        )
    }

    private fun buildPromoAnswer(ctx: AiSupportContext): LocalAiAnswer {
        val referral = ctx.userProfile?.let {
            ClokartPromotions.buildPersonalReferralCode(it.fullName, it.userId)
        }
        val text = buildString {
            append("Trivokart Live Coupons & Offers:\n")
            ClokartPromotions.coupons.forEach { c ->
                append("• ${c.code}: ${c.title} — ${c.subtitle}\n")
            }
            append("\nDelivery Fee Rule:\n")
            append("• ₹${ClokartPromotions.FREE_DELIVERY_THRESHOLD.toInt()} ya usse upar: FREE Delivery!\n")
            append("• Isse kam par standard delivery charge ₹${ClokartPromotions.STANDARD_DELIVERY_FEE.toInt()} (ya FREESHIP coupon lagayein ₹299+ par).\n")
            if (!referral.isNullOrBlank()) {
                append("\nAapka Personal Referral Code: $referral (Profile -> Share with Friends se share karein).")
            }
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.CATEGORIES)
        )
    }

    private fun buildGuideAnswer(normalized: String): LocalAiAnswer {
        val text = buildString {
            append("Trivokart App Step-by-Step Guide:\n")
            append("• Categories: Niche \"Categories\" tab kholein — left side vertical list me saari categories aur photos dikhengi.\n")
            append("• Product Photos: Kisi product par tap karein to multiple angles photos aur neeche scroll karne par aur bhi related products dikhenge.\n")
            append("• Order & Checkout: Cart → Checkout → Address select karein → Real UPI ya COD chunein → Place Order.\n")
            append("• Payment & Refund History: Home → \"Payments & Refunds\" (ya Profile → Payment & Refund History) me sabhi UTR aur refund status milenge.\n")
            append("• Cancel / Refund Claim: My Orders → Cancel Order / Claim Refund → apna UPI ID enter karein.\n")
            append("• Delivery OTP: Saman aane par My Orders me 4-digit OTP dekhkar rider ko batayein.\n")
            if (normalized.contains("rider")) {
                append("• Rider Portal: Profile ya Login screen se alag Delivery Partner Portal kholein.\n")
            }
            append("\nHar page ka complete visual guide dekhne ke liye niche \"App Guide\" button dabayein.")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.APP_GUIDE, AiQuickAction.CATEGORIES, AiQuickAction.PAYMENT_HISTORY)
        )
    }

    private fun buildCatalogAnswer(
        normalized: String,
        liveProducts: List<Product>
    ): LocalAiAnswer? {
        val budget = extractBudget(normalized)
        val isShoppingIntent = budget != null || listOf(
            "product", "item", "shirt", "tshirt", "t-shirt", "pant", "top", "saree", "sadi",
            "blouse", "petticoat", "bra", "panty", "panties", "innerwear", "underwear",
            "clothes", "kapda", "kapde", "watch", "ghadi", "formal", "shoe", "shoes", "blazer",
            "goggle", "sunglass", "eyewear", "electric", "fan", "cooler", "tv", "ac", "fridge",
            "washing", "induction", "wire", "bulb", "light", "charger", "switch", "housing",
            "bartan", "crockery", "spoon", "bucket", "tiffin", "bottle", "kitchen", "bath",
            "bedroom", "bedsheet", "pillow", "picnic", "stationary", "stationery", "pen", "book",
            "bag", "gift", "best", "sasta", "cheap", "deal", "under", "below", "dikhao",
            "suggest", "recommend", "stock", "available", "catalog"
        ).any { normalized.contains(it) }

        if (!isShoppingIntent) return null

        if (liveProducts.isEmpty()) {
            return LocalAiAnswer(
                text = "Abhi catalog me live products load ho rahe hain ya koi naya product add hona baaki hai. Thodi der baad Categories tab check karein!",
                quickActions = listOf(AiQuickAction.CATEGORIES)
            )
        }

        val tokens = normalized
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it !in stopWords && it.toDoubleOrNull() == null }

        // Match category aliases nicely.
        val expandedTokens = tokens.toMutableSet()
        if ("sadi" in expandedTokens) expandedTokens += "saree"
        if ("ghadi" in expandedTokens) expandedTokens += "watch"
        if ("kapda" in expandedTokens || "kapde" in expandedTokens) expandedTokens += "clothes"
        if ("shoe" in expandedTokens || "juta" in expandedTokens || "joote" in expandedTokens) expandedTokens += "shoes"
        if ("innerwear" in expandedTokens || "underwear" in expandedTokens) {
            expandedTokens += listOf("bra", "panty", "underwear", "clothes")
        }

        var scored = liveProducts.map { p ->
            val catTitle = ClokartCatalog.categoryById(p.categoryId).title.lowercase(Locale.ROOT)
            val haystack = "${p.name} ${p.description} ${p.subCategory} $catTitle ${p.colors.joinToString(" ")}".lowercase(Locale.ROOT)
            var score = 0
            if (p.stockCount > 0) score += 2
            if (p.featured) score += 2
            for (tok in expandedTokens) {
                if (p.name.lowercase(Locale.ROOT).contains(tok)) score += 6
                else if (p.subCategory.lowercase(Locale.ROOT).contains(tok)) score += 4
                else if (catTitle.contains(tok)) score += 3
                else if (haystack.contains(tok)) score += 1
            }
            p to score
        }

        if (budget != null) {
            scored = scored.filter { it.first.priceInr <= budget }
        }

        val filteredPairs: List<Pair<Product, Int>> = when {
            expandedTokens.isNotEmpty() && scored.any { it.second >= 4 } -> scored.filter { it.second >= 4 }
            budget != null -> scored
            else -> scored.sortedByDescending {
                (if (it.first.featured) 10 else 0) + (if (it.first.stockCount > 0) 2 else 0)
            }
        }

        val matched: List<Product> = filteredPairs
            .sortedWith(
                compareByDescending<Pair<Product, Int>> { it.second }
                    .thenBy { if (budget != null) it.first.priceInr else 0.0 }
            )
            .take(5)
            .map { it.first }

        if (matched.isEmpty()) {
            val lowest = liveProducts.minByOrNull { it.priceInr }
            val text = buildString {
                if (budget != null) {
                    append("₹$budget ke andar abhi koi exact matching product nahi mila.\n")
                } else {
                    append("Is keyword se exact product nahi mila.\n")
                }
                if (lowest != null) {
                    append("Sabse kam price wala available item hai: ${lowest.name} (₹${lowest.priceInr.toInt()}).\n")
                }
                append("Aap Categories me saare ${liveProducts.size} live products dekh sakte hain.")
            }
            return LocalAiAnswer(
                text = text,
                quickActions = listOf(AiQuickAction.CATEGORIES),
                matchedProductIds = listOfNotNull(lowest?.id)
            )
        }

        val text = buildString {
            when {
                budget != null -> append("₹$budget ke andar Trivokart ke best live products:\n\n")
                expandedTokens.isNotEmpty() -> append("Aapki pasand ke liye Trivokart ke live matches:\n\n")
                else -> append("Trivokart ke top live products:\n\n")
            }
            matched.forEach { p ->
                val mrpPart = if (p.originalPriceInr > p.priceInr) " (MRP ₹${p.originalPriceInr.toInt()})" else ""
                val stockPart = if (p.stockCount > 0) "${p.stockCount} left" else "Out of stock"
                val sizePart = if (p.sizes.isNotEmpty()) " | Sizes: ${p.sizes.take(4).joinToString(", ")}" else ""
                // Verbatim product name guarantees clickable product card attachment.
                append("• ${p.name} — ₹${p.priceInr.toInt()}$mrpPart | $stockPart$sizePart\n")
            }
            append("\nNeeche diye gaye product cards par tap karke sabhi angles ki photos aur details dekhein!")
        }

        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.CATEGORIES),
            matchedProductIds = matched.map { it.id }
        )
    }

    private fun buildSmartOverviewFallback(
        ctx: AiSupportContext,
        summary: CustomerFinancialSummary,
        liveProducts: List<Product>
    ): LocalAiAnswer {
        val name = ctx.userProfile?.fullName?.ifBlank { "Customer" } ?: "Customer"
        val text = buildString {
            append("Main aapki poori madad ke liye ready hoon, $name!\n\n")
            append("Aapka Live Account Snapshot:\n")
            append("• Total Orders: ${ctx.customerOrders.size}\n")
            append("• Total Paid: ₹${summary.totalPaidInr.toInt()}\n")
            append("• Refund Completed: ₹${summary.totalRefundedCompletedInr.toInt()}\n")
            if (summary.totalRefundInProgressInr > 0.0) {
                append("• Refund Processing: ₹${summary.totalRefundInProgressInr.toInt()}\n")
            }
            append("• Live Products Available: ${liveProducts.size}\n\n")
            append("Kripya apna sawal thoda clear poochein, jaise:\n")
            append("• \"Abhi tak kitna refund hua hai?\"\n")
            append("• \"Meri payment history / UTR dikhao\"\n")
            append("• \"Mera delivery OTP kya hai?\"\n")
            append("• \"₹500 ke andar shirts / sarees / watches dikhao\"\n")
            append("• \"Coupons ya App Guide batao\"")
        }
        return LocalAiAnswer(
            text = text,
            quickActions = listOf(AiQuickAction.PAYMENT_HISTORY, AiQuickAction.ORDERS, AiQuickAction.APP_GUIDE)
        )
    }

    private fun extractBudget(normalized: String): Int? {
        budgetRegex.find(normalized)?.let { match ->
            val raw = match.groupValues[1].ifBlank { match.groupValues[2] }
            raw.toIntOrNull()?.let { return it }
        }
        if (normalized.contains("andar") || normalized.contains("under") || normalized.contains("below") || normalized.contains("tak") || normalized.contains("budget")) {
            plainPriceRegex.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        }
        return null
    }
}
