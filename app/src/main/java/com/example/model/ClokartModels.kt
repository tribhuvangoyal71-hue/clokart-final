package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatBedroom
import com.example.ui.theme.CatClothes
import com.example.ui.theme.CatElectric
import com.example.ui.theme.CatFormal
import com.example.ui.theme.CatGoggles
import com.example.ui.theme.CatHousing
import com.example.ui.theme.CatKitchenBath
import com.example.ui.theme.CatPicnic
import com.example.ui.theme.CatStationary
import com.example.ui.theme.CatWatches
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val FOUNDER_NAME = "Tribhuvan Goyal"
const val FOUNDER_EMAIL = "tribhuvangoyal71@gmail.com"
const val CLOKART_APP_LINK = "https://github.com/tribhuvangoyal71-hue/clokart-final/releases/latest/download/Trivokart.apk"

enum class OrderStatus(val label: String, val stepIndex: Int) {
    PLACED("Order Placed", 0),
    PACKING("Packing", 1),
    SHIPPED("Shipped", 2),
    DELIVERED("Delivered", 3),
    RETURN_REQUESTED("Return Requested", 4),
    REPLACEMENT_REQUESTED("Replacement Requested", 4),
    RETURN_APPROVED("Pickup Approved", 5),
    RETURN_COMPLETED("Returned & Settled", 6),
    RETURN_REJECTED("Request Declined", 3),
    CANCELLED("Cancelled", -1);

    fun isReturnLifecycle(): Boolean = this in setOf(
        RETURN_REQUESTED,
        REPLACEMENT_REQUESTED,
        RETURN_APPROVED,
        RETURN_COMPLETED,
        RETURN_REJECTED
    )

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PLACED
    }
}

enum class OrderReturnType(val label: String) {
    RETURN("Return & Refund"),
    REPLACEMENT("Free Replacement");

    companion object {
        fun fromRaw(raw: String): OrderReturnType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class PaymentMethod(val label: String, val subtitle: String) {
    ONLINE("Real UPI Payment", "Pay via Google Pay, PhonePe, Paytm or BHIM"),
    COD("Cash on Delivery", "Pay cash when your order arrives");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: COD
    }
}

enum class RefundStatus(val label: String) {
    NONE("No Refund"),
    NOT_REQUIRED("COD - No Refund Needed"),
    REFUND_REQUESTED("Refund Requested"),
    REFUND_PROCESSING("Refund Processing"),
    REFUND_COMPLETED("Refunded to UPI"),
    REFUND_DECLINED("Refund Declined");

    companion object {
        fun fromRaw(raw: String): RefundStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SalaryPaymentMode(val label: String) {
    UPI_TRANSFER("UPI Transfer"),
    BANK_TRANSFER("Bank Transfer / IMPS"),
    CASH_IN_HAND("Cash at Office");

    companion object {
        fun fromRaw(raw: String): SalaryPaymentMode =
            entries.firstOrNull { it.name == raw } ?: UPI_TRANSFER
    }
}

@Keep
@IgnoreExtraProperties
data class StorePaymentSettings(
    @DocumentId val id: String = "",
    val upiId: String = "",
    val payeeName: String = "Tribhuvan Goyal - Trivokart",
    val merchantNote: String = "Pay safely to Trivokart official UPI",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasValidUpi(): Boolean = upiIdRegex.matches(upiId.trim())

    companion object {
        val upiIdRegex = Regex("^[a-zA-Z0-9.\\-_]+@[a-zA-Z0-9]+$")
    }
}

data class CategoryInfo(
    val id: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val accentColor: Color,
    val icon: ImageVector,
    val subCategories: List<String>,
    val defaultSizes: List<String>,
    val defaultColors: List<String>,
    val defaultDesigns: List<String>
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val subCategory: String = "",
    val priceInr: Double = 0.0,
    val originalPriceInr: Double = 0.0,
    val sizes: List<String> = emptyList(),
    val colors: List<String> = emptyList(),
    val designs: List<String> = emptyList(),
    val stockCount: Long = 0L,
    val active: Boolean = true,
    val featured: Boolean = false,
    val imageKey: String = "",
    val imageBase64: String = "",
    val galleryImages: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun allImages(): List<String> =
        (listOf(imageBase64) + galleryImages)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val addressLine: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedAddress(): String {
        val parts = listOf(addressLine, city, state).filter { it.isNotBlank() }
        val base = parts.joinToString(", ")
        return if (pincode.isNotBlank()) "$base - $pincode" else base
    }

    fun hasVerifiedPhone(): Boolean {
        val cleanPhone = phone.trim()
        val digitCount = cleanPhone.count { it.isDigit() }
        return cleanPhone.length >= 8 && digitCount >= 10
    }

    fun hasCompleteAddress(): Boolean =
        fullName.isNotBlank() &&
            hasVerifiedPhone() &&
            addressLine.isNotBlank() &&
            city.isNotBlank() &&
            pincode.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val categoryId: String = "",
    val priceInr: Double = 0.0,
    val quantity: Long = 1L,
    val selectedSize: String = "",
    val selectedColor: String = "",
    val selectedDesign: String = "",
    val imageKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val productId: String = "",
    val productName: String = "",
    val priceInr: Double = 0.0,
    val quantity: Long = 1L,
    val selectedSize: String = "",
    val selectedColor: String = "",
    val selectedDesign: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "priceInr" to priceInr,
        "quantity" to quantity,
        "selectedSize" to selectedSize,
        "selectedColor" to selectedColor,
        "selectedDesign" to selectedDesign
    )
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val shippingAddress: String = "",
    val paymentMethod: String = PaymentMethod.COD.name,
    val paymentStatus: String = "PENDING_COD",
    val paymentRef: String = "",
    val upiTxnRef: String = "",
    val merchantUpiId: String = "",
    val paymentChannel: String = "",
    val subtotalInr: Double = 0.0,
    val deliveryFeeInr: Double = 0.0,
    val discountInr: Double = 0.0,
    val couponCode: String = "",
    val totalInr: Double = 0.0,
    val status: String = OrderStatus.PLACED.name,
    val returnType: String = "",
    val returnReason: String = "",
    val cancelReason: String = "",
    val refundStatus: String = "",
    val refundAmountInr: Double = 0.0,
    val refundUpiId: String = "",
    val refundTxnRef: String = "",
    val refundNote: String = "",
    val refundRequestedAt: Timestamp? = null,
    val refundCompletedAt: Timestamp? = null,
    val trackingNote: String = "",
    val courierPartner: String = "",
    val awbNumber: String = "",
    val trackingUrl: String = "",
    val estimatedDelivery: String = "",
    val assignedRiderEmail: String = "",
    val assignedRiderName: String = "",
    val assignedRiderPhone: String = "",
    val assignedRiderFaceBase64: String = "",
    val deliveryOtpHash: String = "",
    val deliveryOtpEnteredHash: String = "",
    val pickupLocation: String = "",
    val otpSentByRider: Boolean = false,
    val codSettledToCompany: Boolean = false,
    val codSettledAt: Timestamp? = null,
    val codSettlementRef: String = "",
    val codVerifiedBy: String = "",
    val items: List<OrderLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerPaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val orderShortId: String = "",
    val title: String = "",
    val paymentMethod: String = PaymentMethod.COD.name,
    val paymentStatus: String = "PENDING_COD",
    val paymentChannel: String = "",
    val merchantUpiId: String = "",
    val upiTxnRef: String = "",
    val paymentRef: String = "",
    val amountInr: Double = 0.0,
    val orderStatus: String = OrderStatus.PLACED.name,
    val cancelReason: String = "",
    val refundStatus: String = RefundStatus.NONE.name,
    val refundAmountInr: Double = 0.0,
    val refundUpiId: String = "",
    val refundTxnRef: String = "",
    val refundNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RiderOtpDispatchInfo(
    val riderName: String,
    val riderEmail: String,
    val riderPhone: String,
    val otp6: String
)

enum class StaffRole(val label: String) {
    DISPATCH_MANAGER("Dispatch & OTP Manager"),
    OPERATIONS_EXECUTIVE("Operations Executive"),
    FINANCE_CLERK("COD & Finance Desk");

    companion object {
        fun fromRaw(raw: String): StaffRole =
            entries.firstOrNull { it.name == raw } ?: DISPATCH_MANAGER
    }
}

@Keep
@IgnoreExtraProperties
data class StaffEmployee(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val upiId: String = "",
    val photoBase64: String = "",
    val monthlySalaryInr: Double = 0.0,
    val departmentNote: String = "",
    val role: String = StaffRole.DISPATCH_MANAGER.name,
    val active: Boolean = true,
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SalaryEntryType(val label: String) {
    SALARY("Monthly Salary"),
    BONUS("Performance Bonus"),
    ADVANCE("Salary Advance"),
    EXPENSE_RECEIPT("Expense / Receipt Reimb."),
    DEDUCTION("Adjustment / Deduction");

    companion object {
        fun fromRaw(raw: String): SalaryEntryType =
            entries.firstOrNull { it.name == raw } ?: SALARY
    }
}

@Keep
@IgnoreExtraProperties
data class SalaryPayout(
    @DocumentId val id: String = "",
    val employeeEmail: String = "",
    val employeeName: String = "",
    val employeeRole: String = StaffRole.DISPATCH_MANAGER.name,
    val employeeUpiId: String = "",
    val entryType: String = SalaryEntryType.SALARY.name,
    val salaryMonth: String = "",
    val baseSalaryInr: Double = 0.0,
    val bonusInr: Double = 0.0,
    val deductionInr: Double = 0.0,
    val netPaidInr: Double = 0.0,
    val paymentMode: String = SalaryPaymentMode.UPI_TRANSFER.name,
    val transactionRef: String = "",
    val status: String = "PAID", // PAID, CONFIRMED_BY_EMPLOYEE
    val notes: String = "",
    val paidByUid: String = "",
    val employeeConfirmedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategorySetting(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val imageBase64: String = "",
    val bannerNote: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WarehouseHub(
    @DocumentId val id: String = "",
    val name: String = "",
    val managerName: String = "",
    val phone: String = "",
    val addressLine: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = "",
    val mapQuery: String = "",
    val openingHours: String = "9 AM - 9 PM",
    val primary: Boolean = false,
    val active: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedAddress(): String {
        val parts = listOf(addressLine, city, state).filter { it.isNotBlank() }
        val base = parts.joinToString(", ")
        return if (pincode.isNotBlank()) "$base - $pincode" else base
    }

    fun resolvedMapQuery(): String =
        mapQuery.trim().ifBlank { "${name.trim()}, ${formattedAddress()}".trim(' ', ',') }
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val name: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val upiId: String = "",
    val gstNumber: String = "",
    val address: String = "",
    val categoryNote: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SupplierTransactionType(val label: String) {
    PURCHASE_BILL("Purchase Bill / Stock In"),
    PAYMENT_SENT("Payment Sent to Supplier"),
    RECEIPT_RECEIVED("Receipt / Credit Received");

    companion object {
        fun fromRaw(raw: String): SupplierTransactionType =
            entries.firstOrNull { it.name == raw } ?: PAYMENT_SENT
    }
}

enum class SupplierPaymentMode(val label: String) {
    UPI_TRANSFER("UPI Transfer"),
    BANK_TRANSFER("Bank / NEFT / IMPS"),
    CASH_IN_HAND("Cash Handover"),
    CREDIT_BILL("Credit Invoice");

    companion object {
        fun fromRaw(raw: String): SupplierPaymentMode =
            entries.firstOrNull { it.name == raw } ?: UPI_TRANSFER
    }
}

@Keep
@IgnoreExtraProperties
data class SupplierTransaction(
    @DocumentId val id: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val txnType: String = SupplierTransactionType.PAYMENT_SENT.name,
    val amountInr: Double = 0.0,
    val paymentMode: String = SupplierPaymentMode.UPI_TRANSFER.name,
    val referenceNo: String = "",
    val notes: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryPartner(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val vehicle: String = "",
    val facePhotoBase64: String = "",
    val emergencyPhone: String = "",
    val idProofLast4: String = "",
    val codLimitInr: Double = DEFAULT_RIDER_COD_LIMIT_INR,
    val active: Boolean = true,
    val online: Boolean = true,
    val activationOtpHash: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_RIDER_COD_LIMIT_INR = 3000.0
    }
}

@Keep
@IgnoreExtraProperties
data class DeliveryPartnerRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val vehicle: String = "",
    val city: String = "",
    val facePhotoBase64: String = "",
    val emergencyPhone: String = "",
    val idProofLast4: String = "",
    val status: String = "PENDING", // PENDING, APPROVED_OTP_SENT, ACTIVATED, REJECTED
    val otpHash: String = "",
    val approvedBy: String = "",
    val rejectedReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryActivationOtp(
    @DocumentId val id: String = "",
    val email: String = "",
    val riderName: String = "",
    val otp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderDeliveryOtp(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val otp: String = "",
    val riderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class CodPaymentMode(val label: String) {
    COMPANY_UPI("Company UPI Transfer"),
    CASH_AT_OFFICE("Cash Handover at Office");

    companion object {
        fun fromRaw(raw: String): CodPaymentMode =
            entries.firstOrNull { it.name == raw } ?: COMPANY_UPI
    }
}

@Keep
@IgnoreExtraProperties
data class CodSettlement(
    @DocumentId val id: String = "",
    val riderEmail: String = "",
    val riderName: String = "",
    val amountInr: Double = 0.0,
    val paymentMode: String = CodPaymentMode.COMPANY_UPI.name,
    val referenceCode: String = "",
    val orderIds: List<String> = emptyList(),
    val status: String = "PENDING_VERIFY", // PENDING_VERIFY, VERIFIED, REJECTED
    val verifiedBy: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CourierPartnerOption(
    val name: String,
    val portalUrl: String,
    val trackingPrefix: String,
    val appendsAwbToUrl: Boolean = true
)

object ClokartCourierCatalog {
    val partners: List<CourierPartnerOption> = listOf(
        CourierPartnerOption(
            name = "Shiprocket",
            portalUrl = "https://app.shiprocket.in",
            trackingPrefix = "https://shiprocket.co/tracking/"
        ),
        CourierPartnerOption(
            name = "Delhivery",
            portalUrl = "https://one.delhivery.com",
            trackingPrefix = "https://www.delhivery.com/track/package/"
        ),
        CourierPartnerOption(
            name = "BlueDart",
            portalUrl = "https://www.bluedart.com/tracking",
            trackingPrefix = "https://www.bluedart.com/tracking?trackFor=0&trackNo="
        ),
        CourierPartnerOption(
            name = "India Post",
            portalUrl = "https://www.indiapost.gov.in",
            trackingPrefix = "https://www.indiapost.gov.in/_layouts/15/dop.portal.tracking/trackconsignment.aspx",
            appendsAwbToUrl = false
        ),
        CourierPartnerOption(
            name = "DTDC",
            portalUrl = "https://www.dtdc.in/tracking.asp",
            trackingPrefix = "https://www.dtdc.in/tracking.asp",
            appendsAwbToUrl = false
        ),
        CourierPartnerOption(
            name = "Trivokart Local",
            portalUrl = "",
            trackingPrefix = "",
            appendsAwbToUrl = false
        )
    )

    val etaPresets: List<String> = listOf(
        "Tomorrow",
        "2-3 Days",
        "3-5 Days",
        "5-7 Days"
    )

    private val awbRegex = Regex("^[a-zA-Z0-9\\-_]{3,60}$")

    fun sanitizeAwb(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9\\-_]"), "").take(60)

    fun isValidAwbOrBlank(awb: String): Boolean {
        val clean = awb.trim()
        return clean.isEmpty() || awbRegex.matches(clean)
    }

    fun buildDefaultTrackingUrl(partnerName: String, rawAwb: String): String {
        val cleanAwb = sanitizeAwb(rawAwb)
        val partner = partners.firstOrNull { it.name.equals(partnerName.trim(), ignoreCase = true) }
            ?: return ""
        if (partner.trackingPrefix.isBlank()) return ""
        return if (partner.appendsAwbToUrl) {
            if (cleanAwb.length >= 3) "${partner.trackingPrefix}$cleanAwb" else ""
        } else {
            partner.trackingPrefix
        }
    }

    fun isValidHttpsUrlOrBlank(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() || (trimmed.startsWith("https://") && trimmed.length in 12..280 && !trimmed.contains(" "))
    }

    fun formatShippingLabel(order: Order): String {
        val shortId = order.id.takeLast(6).uppercase()
        val itemsSummary = order.items.joinToString("\n") {
            "• ${it.quantity}x ${it.productName} (${it.selectedSize}, ${it.selectedColor})"
        }
        val paySummary = if (order.paymentMethod == PaymentMethod.COD.name) {
            "COD Collect: ₹${order.totalInr.toInt()}"
        } else {
            "Prepaid (${order.paymentStatus}): ₹${order.totalInr.toInt()}"
        }
        return buildString {
            appendLine("TRIVOKART SHIPPING LABEL — #$shortId")
            appendLine("Customer: ${order.customerName}")
            appendLine("Phone: ${order.customerPhone}")
            appendLine("Address: ${order.shippingAddress}")
            appendLine("Payment: $paySummary")
            appendLine("Items:")
            append(itemsSummary)
        }.trim()
    }
}

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PromoCoupon(
    val code: String,
    val title: String,
    val subtitle: String,
    val minOrderInr: Double
)

data class PricingBreakdown(
    val subtotalInr: Double,
    val deliveryFeeInr: Double,
    val discountInr: Double,
    val totalInr: Double,
    val appliedCouponCode: String,
    val couponMessage: String
)

object ClokartPromotions {
    const val FREE_DELIVERY_THRESHOLD = 999.0
    const val STANDARD_DELIVERY_FEE = 49.0

    val coupons: List<PromoCoupon> = listOf(
        PromoCoupon(
            code = "TRIVO10",
            title = "10% OFF",
            subtitle = "Up to ₹300 off on ₹499+",
            minOrderInr = 499.0
        ),
        PromoCoupon(
            code = "WELCOME100",
            title = "Flat ₹100 OFF",
            subtitle = "On orders ₹799 & above",
            minOrderInr = 799.0
        ),
        PromoCoupon(
            code = "FREESHIP",
            title = "Free Delivery",
            subtitle = "Save ₹49 on ₹299+",
            minOrderInr = 299.0
        )
    )

    private val referralCodeRegex = Regex("^(TRV|CLK)[A-Z0-9]{5,20}$")

    fun buildPersonalReferralCode(displayName: String, userId: String): String {
        val nameTag = displayName.uppercase()
            .filter { it in 'A'..'Z' }
            .take(3)
            .ifBlank { "VIP" }
        val uidTag = userId.uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .takeLast(5)
            .ifBlank { "10001" }
        return "TRV$nameTag$uidTag"
    }

    fun calculatePricing(subtotalInr: Double, rawCouponCode: String): PricingBreakdown {
        val code = rawCouponCode.trim().uppercase()
        var deliveryFee = if (subtotalInr >= FREE_DELIVERY_THRESHOLD || subtotalInr <= 0.0) 0.0 else STANDARD_DELIVERY_FEE
        var discount = 0.0
        var applied = ""
        var message = ""

        when {
            code == "TRIVO10" || code == "CLOKART10" -> {
                if (subtotalInr >= 499.0) {
                    discount = (subtotalInr * 0.10).coerceAtMost(300.0).coerceAtMost(subtotalInr * 0.5)
                    discount = kotlin.math.round(discount)
                    applied = code
                    message = "$code applied! You save ₹${discount.toInt()}"
                } else {
                    message = "Add ₹${(499.0 - subtotalInr).toInt()} more to use $code"
                }
            }
            code == "WELCOME100" -> {
                if (subtotalInr >= 799.0) {
                    discount = 100.0.coerceAtMost(subtotalInr * 0.5)
                    applied = code
                    message = "WELCOME100 applied! Flat ₹${discount.toInt()} OFF"
                } else {
                    message = "Add ₹${(799.0 - subtotalInr).toInt()} more to use WELCOME100"
                }
            }
            code == "FREESHIP" -> {
                if (subtotalInr >= 299.0) {
                    deliveryFee = 0.0
                    applied = code
                    message = "FREESHIP applied! Free delivery unlocked"
                } else {
                    message = "Add ₹${(299.0 - subtotalInr).toInt()} more to use FREESHIP"
                }
            }
            code.matches(referralCodeRegex) -> {
                if (subtotalInr >= 499.0) {
                    discount = 100.0.coerceAtMost(subtotalInr * 0.5)
                    applied = code
                    message = "Referral $code applied! Flat ₹${discount.toInt()} OFF"
                } else {
                    message = "Add ₹${(499.0 - subtotalInr).toInt()} more to use referral $code"
                }
            }
            code.isEmpty() -> {
                applied = ""
            }
            else -> {
                message = "Invalid code. Try TRIVO10, WELCOME100, FREESHIP, or a TRV referral code"
            }
        }

        val total = (subtotalInr + deliveryFee - discount).coerceAtLeast(if (subtotalInr > 0.0) 1.0 else 0.0)
        return PricingBreakdown(
            subtotalInr = subtotalInr,
            deliveryFeeInr = deliveryFee,
            discountInr = discount,
            totalInr = total,
            appliedCouponCode = applied,
            couponMessage = message
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AdminSecurityConfig(
    @DocumentId val id: String = "",
    val ceoEmail: String = FOUNDER_EMAIL,
    val saltHex: String = "",
    val passwordHashHex: String = "",
    val hashAlgorithm: String = "PBKDF2_SHA256",
    val twoFactorEnabled: Boolean = false,
    val totpSecretBase32: String = "",
    val biometricQuickEnabled: Boolean = true,
    val lockerKeyHex: String = "",
    val failedAttempts: Long = 0L,
    val lockedUntilEpochMs: Long = 0L,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class VaultEntryCategory(val label: String) {
    COMPANY_SYSTEM("System & Vault"),
    BANK_PAYMENT("Bank & UPI"),
    DELIVERY_COURIER("Courier & Fleet"),
    CLOUD_ADMIN("Web, App & Admin"),
    GODOWN_OFFICE("Office & Locks");

    companion object {
        fun fromRaw(raw: String): VaultEntryCategory =
            entries.firstOrNull { it.name == raw } ?: COMPANY_SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class CeoSecretEntry(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = VaultEntryCategory.COMPANY_SYSTEM.name,
    val usernameOrId: String = "",
    val cipherSecret: String = "",
    val ivHex: String = "",
    val portalUrl: String = "",
    val notes: String = "",
    val systemKey: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DOC_CEO_MASTER_PASSWORD = "system_ceo_master_password"
        const val SYSTEM_KEY_MASTER_PASSWORD = "CEO_MASTER_PASSWORD"
    }
}

data class DecryptedCeoSecret(
    val entry: CeoSecretEntry,
    val plainSecret: String,
    val decryptedOk: Boolean
)

@Keep
@IgnoreExtraProperties
data class AdminActivityLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actionType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object ClokartCatalog {
    val categories: List<CategoryInfo> = listOf(
        CategoryInfo(
            id = "clothes",
            title = "Clothes & Innerwear",
            shortTitle = "Clothes",
            description = "Shirts, T-Shirts, Pants, Tops, Sarees, Blouses, Petticoats, Bras, Panties & Men's/Women's Underwear",
            accentColor = CatClothes,
            icon = Icons.Rounded.Checkroom,
            subCategories = listOf(
                "Shirts", "T-Shirts", "Pants", "Tops", "Saree (Sadi)",
                "Blouse", "Petticoat", "Bras & Panties", "Men's Underwear", "Women's Underwear"
            ),
            defaultSizes = listOf("XS", "S", "M", "L", "XL", "XXL", "Free Size"),
            defaultColors = listOf("Royal Blue", "Crimson", "Black", "Ivory", "Emerald", "Rose Pink"),
            defaultDesigns = listOf("Classic Fit", "Printed", "Embroidered", "Everyday Comfort")
        ),
        CategoryInfo(
            id = "watches",
            title = "Watches",
            shortTitle = "Watches",
            description = "Men's & Women's watches in analog, chronograph, digital & smart designs",
            accentColor = CatWatches,
            icon = Icons.Rounded.Watch,
            subCategories = listOf("Men's Watches", "Women's Watches", "Chronograph", "Smart Watches"),
            defaultSizes = listOf("38mm", "40mm", "42mm", "44mm"),
            defaultColors = listOf("Silver", "Gold", "Rose Gold", "Matte Black", "Midnight Blue"),
            defaultDesigns = listOf("Minimal Dial", "Chronograph Steel", "Leather Strap", "Digital Sport")
        ),
        CategoryInfo(
            id = "formal",
            title = "Formal Wear & Shoes",
            shortTitle = "Formal",
            description = "Formal shirts, trousers, blazers & formal leather shoes in all sizes",
            accentColor = CatFormal,
            icon = Icons.Rounded.Work,
            subCategories = listOf("Formal Shirts", "Formal Pants", "Blazers", "Formal Shoes"),
            defaultSizes = listOf("S", "M", "L", "XL", "XXL", "UK 7", "UK 8", "UK 9", "UK 10"),
            defaultColors = listOf("Charcoal", "Navy", "Crisp White", "Espresso Brown", "Jet Black"),
            defaultDesigns = listOf("Tailored Slim", "Executive Regular", "Oxford Lace", "Classic Loafer")
        ),
        CategoryInfo(
            id = "goggles",
            title = "Goggles & Eyewear",
            shortTitle = "Goggles",
            description = "Polarized sunglasses, aviators, wayfarers & protective goggles",
            accentColor = CatGoggles,
            icon = Icons.Rounded.Visibility,
            subCategories = listOf("Aviator", "Wayfarer", "Round Retro", "Sport Goggles", "Blue-Cut"),
            defaultSizes = listOf("Small", "Medium", "Large"),
            defaultColors = listOf("Black", "Tortoise", "Gold Frame", "Gunmetal", "Ocean Tint"),
            defaultDesigns = listOf("UV400 Polarized", "Gradient Lens", "Mirrored", "Classic Matte")
        ),
        CategoryInfo(
            id = "electric",
            title = "Electric & Appliances",
            shortTitle = "Electric",
            description = "Switch boards, washing machines, fridges, induction, wires, cooler fans, TV, AC, phone-controlled fans, digital lights, bulbs & chargers",
            accentColor = CatElectric,
            icon = Icons.Rounded.ElectricalServices,
            subCategories = listOf(
                "Switch Boards", "Washing Machine", "Fridge", "Induction", "Wires",
                "Cooler Fan", "TV", "AC", "Phone-Controlled Fans", "Digital Lights & Bulbs",
                "Laptop & Phone Chargers"
            ),
            defaultSizes = listOf("Standard", "Compact", "Heavy Duty", "1.5 Ton", "65W", "43 Inch"),
            defaultColors = listOf("White", "Silver", "Graphite", "Matte Black", "Warm White"),
            defaultDesigns = listOf("Smart Wi-Fi", "Inverter Eco", "Modular Pro", "Fast Charge")
        ),
        CategoryInfo(
            id = "housing",
            title = "Housing & Household",
            shortTitle = "Housing",
            description = "Bartan, crockery, spoons, buckets, tiffins, water bottles, knives, brooms & dustbins",
            accentColor = CatHousing,
            icon = Icons.Rounded.HomeWork,
            subCategories = listOf(
                "Bartan (Utensils)", "Crockery", "Spoons & Cutlery", "Buckets",
                "Tiffin Boxes", "Water Bottles", "Knives", "Brooms", "Dustbins"
            ),
            defaultSizes = listOf("Small", "Medium", "Large", "1L", "20L", "Family Set"),
            defaultColors = listOf("Stainless Steel", "Teal", "Ivory", "Coral", "Charcoal"),
            defaultDesigns = listOf("Mirror Finish", "Ceramic Glaze", "Insulated", "Heavy Gauge")
        ),
        CategoryInfo(
            id = "picnic",
            title = "Picnic & Outdoor",
            shortTitle = "Picnic",
            description = "Picnic mats, insulated coolers, folding chairs, flasks & outdoor hampers",
            accentColor = CatPicnic,
            icon = Icons.Rounded.Park,
            subCategories = listOf("Picnic Mats", "Cooler Boxes", "Folding Chairs", "Picnic Baskets", "Travel Flasks"),
            defaultSizes = listOf("2-Person", "4-Person", "6-Person", "15L", "Compact"),
            defaultColors = listOf("Forest Green", "Sky Blue", "Sunset Orange", "Khaki"),
            defaultDesigns = listOf("Waterproof Fold", "Woven Hamper", "Thermal Lock", "Ultralight")
        ),
        CategoryInfo(
            id = "bedroom",
            title = "Bedroom & Voice Lights",
            shortTitle = "Bedroom",
            description = "Furniture, mirrors, sofa sets, digital lights & voice-controlled smart lights",
            accentColor = CatBedroom,
            icon = Icons.Rounded.Bed,
            subCategories = listOf("Beds & Furniture", "Mirrors", "Sofa Sets", "Digital Lights", "Voice-Controlled Lights"),
            defaultSizes = listOf("Single", "Queen", "King", "3-Seater", "Full Length"),
            defaultColors = listOf("Walnut", "Teak", "Warm Ivory", "RGB Multicolor", "Velvet Navy"),
            defaultDesigns = listOf("Voice Alexa/Google", "Modern Minimal", "LED Backlit", "Tufted Luxe")
        ),
        CategoryInfo(
            id = "kitchen_bath",
            title = "Kitchen & Bathroom",
            shortTitle = "Kitchen/Bath",
            description = "Mixer grinders, kitchen racks, shower heads, dispensers, mats & bath fittings",
            accentColor = CatKitchenBath,
            icon = Icons.Rounded.Kitchen,
            subCategories = listOf("Kitchen Organizers", "Mixer & Prep", "Bathroom Fittings", "Shower & Dispensers", "Bath Mats"),
            defaultSizes = listOf("Standard", "Compact", "2-Tier", "3-Tier"),
            defaultColors = listOf("Chrome", "Matte Black", "Mint", "Pure White"),
            defaultDesigns = listOf("Rustproof Steel", "Wall Mount", "Rain Mist", "Quick-Dry")
        ),
        CategoryInfo(
            id = "stationary",
            title = "Stationary",
            shortTitle = "Stationary",
            description = "Notebooks, gel & fountain pens, geometry sets, desk organizers & markers",
            accentColor = CatStationary,
            icon = Icons.Rounded.Create,
            subCategories = listOf("Notebooks", "Pens & Pencils", "Geometry & Art", "Desk Organizers", "Markers & Sticky Notes"),
            defaultSizes = listOf("A4", "A5", "Pocket", "Pack of 5", "12-Piece Set"),
            defaultColors = listOf("Assorted", "Blue", "Black", "Pastel", "Kraft Brown"),
            defaultDesigns = listOf("Ruled Spiral", "Hardcover", "Fine Tip 0.5mm", "Mesh Organizer")
        )
    )

    fun categoryById(id: String): CategoryInfo =
        categories.firstOrNull { it.id == id } ?: categories.first()

    fun defaultStarterProducts(createdByUid: String): List<Product> = listOf(
        // 1. Clothes & Innerwear
        Product(
            name = "Trivokart Classic Oxford Cotton Shirt",
            description = "Breathable 100% combed cotton casual & smart shirt with crisp collar.",
            categoryId = "clothes",
            subCategory = "Shirts",
            priceInr = 999.0,
            originalPriceInr = 1599.0,
            sizes = listOf("S", "M", "L", "XL", "XXL"),
            colors = listOf("Royal Blue", "White", "Olive", "Black"),
            designs = listOf("Regular Fit", "Slim Fit"),
            stockCount = 45,
            active = true,
            featured = true,
            imageKey = "clothes",
            createdBy = createdByUid
        ),
        Product(
            name = "Banarasi Silk Saree with Blouse Piece & Petticoat Set",
            description = "Rich woven silk saree paired with matching unstitched blouse and cotton petticoat.",
            categoryId = "clothes",
            subCategory = "Saree (Sadi)",
            priceInr = 2499.0,
            originalPriceInr = 3999.0,
            sizes = listOf("Free Size", "S", "M", "L", "XL"),
            colors = listOf("Magenta Gold", "Crimson", "Emerald", "Royal Purple"),
            designs = listOf("Zari Border", "Floral Weave"),
            stockCount = 24,
            active = true,
            featured = true,
            imageKey = "clothes",
            createdBy = createdByUid
        ),
        Product(
            name = "Women's Everyday Comfort Bra & Panty Pack",
            description = "Ultra-soft breathable cotton-stretch lingerie set designed for all-day comfort.",
            categoryId = "clothes",
            subCategory = "Bras & Panties",
            priceInr = 699.0,
            originalPriceInr = 1199.0,
            sizes = listOf("32B", "34B", "34C", "36B", "36C", "38D"),
            colors = listOf("Nude", "Black", "Rose Pink", "Ivory"),
            designs = listOf("Wirefree Seamless", "Lace Trim"),
            stockCount = 60,
            active = true,
            featured = false,
            imageKey = "clothes",
            createdBy = createdByUid
        ),
        Product(
            name = "Men's Combed Cotton Briefs & Trunks (Pack of 3)",
            description = "Soft waistband moisture-wicking cotton innerwear for men.",
            categoryId = "clothes",
            subCategory = "Men's Underwear",
            priceInr = 549.0,
            originalPriceInr = 899.0,
            sizes = listOf("S", "M", "L", "XL", "XXL"),
            colors = listOf("Navy/Grey/Black", "Charcoal Pack"),
            designs = listOf("Modern Trunk", "Classic Brief"),
            stockCount = 80,
            active = true,
            featured = false,
            imageKey = "clothes",
            createdBy = createdByUid
        ),
        // 2. Watches
        Product(
            name = "Chronos Sovereign Men's & Women's Watch",
            description = "Precision quartz timepiece with sapphire-coated glass and water resistance.",
            categoryId = "watches",
            subCategory = "Men's Watches",
            priceInr = 2199.0,
            originalPriceInr = 3499.0,
            sizes = listOf("38mm", "40mm", "42mm", "44mm"),
            colors = listOf("Silver Blue", "Rose Gold", "Matte Black", "Champagne Gold"),
            designs = listOf("Chronograph Steel", "Minimalist Leather"),
            stockCount = 30,
            active = true,
            featured = true,
            imageKey = "watches",
            createdBy = createdByUid
        ),
        // 3. Formal Wear & Shoes
        Product(
            name = "Executive Tailored Blazer & Formal Trouser Combo",
            description = "Wrinkle-resistant Italian blend formal blazer with matching sharp-pleat trousers.",
            categoryId = "formal",
            subCategory = "Blazers",
            priceInr = 4499.0,
            originalPriceInr = 6999.0,
            sizes = listOf("S", "M", "L", "XL", "XXL"),
            colors = listOf("Midnight Navy", "Charcoal", "Jet Black"),
            designs = listOf("Two-Button Slim", "Classic Single Breasted"),
            stockCount = 20,
            active = true,
            featured = true,
            imageKey = "formal",
            createdBy = createdByUid
        ),
        Product(
            name = "Trivokart Heritage Handcrafted Leather Formal Shoes",
            description = "Cushioned memory-foam insole genuine leather Oxford & Derby shoes.",
            categoryId = "formal",
            subCategory = "Formal Shoes",
            priceInr = 1899.0,
            originalPriceInr = 2999.0,
            sizes = listOf("UK 6", "UK 7", "UK 8", "UK 9", "UK 10", "UK 11"),
            colors = listOf("Espresso Brown", "Jet Black", "Tan"),
            designs = listOf("Oxford Lace", "Slip-On Loafer"),
            stockCount = 35,
            active = true,
            featured = false,
            imageKey = "formal",
            createdBy = createdByUid
        ),
        // 4. Goggles
        Product(
            name = "AeroShade UV400 Polarized Goggles",
            description = "Anti-glare polarized eyewear with ultra-light alloy frame for driving and outdoors.",
            categoryId = "goggles",
            subCategory = "Aviator",
            priceInr = 849.0,
            originalPriceInr = 1499.0,
            sizes = listOf("Small", "Medium", "Large"),
            colors = listOf("Black Gold", "Gunmetal", "Ocean Blue", "Tortoise"),
            designs = listOf("Classic Aviator", "Wayfarer", "Sport Wrap"),
            stockCount = 50,
            active = true,
            featured = true,
            imageKey = "goggles",
            createdBy = createdByUid
        ),
        // 5. Electric & Electronics
        Product(
            name = "Trivokart Smart Wi-Fi App-Controlled Ceiling Fan",
            description = "BLDC energy-saving fan controlled right from your phone with timer & breeze modes.",
            categoryId = "electric",
            subCategory = "Phone-Controlled Fans",
            priceInr = 3599.0,
            originalPriceInr = 4999.0,
            sizes = listOf("1200mm Standard", "900mm Compact"),
            colors = listOf("Pearl White", "Espresso", "Matte Black"),
            designs = listOf("Phone App + Remote", "Sleek Aerodynamic"),
            stockCount = 18,
            active = true,
            featured = true,
            imageKey = "electric",
            createdBy = createdByUid
        ),
        Product(
            name = "TurboHeat 2000W Touch Induction Cooktop & 65W GaN Charger Bundle",
            description = "Crystal-glass touch induction cooktop; modular switch boards, wires, bulbs & laptop chargers also available.",
            categoryId = "electric",
            subCategory = "Induction",
            priceInr = 2799.0,
            originalPriceInr = 3999.0,
            sizes = listOf("Standard 2000W", "Compact 1600W"),
            colors = listOf("Jet Black", "Silver Trim"),
            designs = listOf("Digital LED Touch", "Pro Glass"),
            stockCount = 22,
            active = true,
            featured = false,
            imageKey = "electric",
            createdBy = createdByUid
        ),
        // 6. Housing & Household
        Product(
            name = "24-Piece Heavy Gauge Stainless Steel Bartan & Crockery Set",
            description = "Mirror-finish steel plates, bowls, spoons, insulated tiffin & water bottle combo.",
            categoryId = "housing",
            subCategory = "Bartan (Utensils)",
            priceInr = 1999.0,
            originalPriceInr = 2999.0,
            sizes = listOf("Family 24-Pc", "Compact 12-Pc"),
            colors = listOf("Stainless Steel", "Copper Base"),
            designs = listOf("Mirror Finish", "Laser Etched"),
            stockCount = 32,
            active = true,
            featured = false,
            imageKey = "housing",
            createdBy = createdByUid
        ),
        // 7. Picnic
        Product(
            name = "TrailBlaze 4-Person Waterproof Picnic Mat & 15L Cooler Kit",
            description = "Foldable sand-proof picnic blanket paired with an insulated drinks & snacks cooler.",
            categoryId = "picnic",
            subCategory = "Picnic Mats",
            priceInr = 1499.0,
            originalPriceInr = 2299.0,
            sizes = listOf("4-Person", "6-Person"),
            colors = listOf("Forest Green", "Sunset Coral", "Ocean Blue"),
            designs = listOf("Roll-Up Tote", "Checkered Classic"),
            stockCount = 26,
            active = true,
            featured = false,
            imageKey = "picnic",
            createdBy = createdByUid
        ),
        // 8. Bedroom & Voice-Controlled Lights
        Product(
            name = "LumaVoice Smart RGB Voice-Controlled Bedroom Lamp & Mirror",
            description = "Hands-free voice-controlled smart LED ambient light with dimmable warm & RGB modes.",
            categoryId = "bedroom",
            subCategory = "Voice-Controlled Lights",
            priceInr = 1699.0,
            originalPriceInr = 2599.0,
            sizes = listOf("Tabletop", "Floor Strip 5m", "Vanity Mirror Light"),
            colors = listOf("RGB + Warm White", "Ivory", "Matte Black"),
            designs = listOf("Voice & App Control", "Touch Ring"),
            stockCount = 40,
            active = true,
            featured = true,
            imageKey = "bedroom",
            createdBy = createdByUid
        ),
        // 9. Kitchen & Bathroom
        Product(
            name = "AeroMist Rain Shower & Rustproof Kitchen/Bath Organizer Rack",
            description = "High-pressure chrome shower head and modular wall-mounted stainless organizer.",
            categoryId = "kitchen_bath",
            subCategory = "Bathroom Fittings",
            priceInr = 1199.0,
            originalPriceInr = 1899.0,
            sizes = listOf("2-Tier", "3-Tier"),
            colors = listOf("Chrome Silver", "Matte Black"),
            designs = listOf("No-Drill Adhesive", "Wall Mount"),
            stockCount = 35,
            active = true,
            featured = false,
            imageKey = "kitchen_bath",
            createdBy = createdByUid
        ),
        // 10. Stationary
        Product(
            name = "ScholarPro Hardcover Notebooks & Smooth Gel Pen Studio Box",
            description = "Set of 4 thick 100GSM ruled notebooks, 10 precision gel pens & steel geometry kit.",
            categoryId = "stationary",
            subCategory = "Notebooks",
            priceInr = 499.0,
            originalPriceInr = 799.0,
            sizes = listOf("A4 Pack", "A5 Pack"),
            colors = listOf("Pastel Mix", "Classic Indigo", "Kraft"),
            designs = listOf("Ruled Spiral", "Hardbound"),
            stockCount = 75,
            active = true,
            featured = false,
            imageKey = "stationary",
            createdBy = createdByUid
        )
    )
}
