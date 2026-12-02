package com.example.data.model

import androidx.annotation.Keep
import com.example.core.i18n.AppLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToLong

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val defaultAddress: String = "",
    val preferredLanguage: String = "bn",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val quantity: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val descriptionEn: String = "",
    val descriptionBn: String = "",
    val category: String = "Electronics",
    val priceBdt: Long = 0L,
    val discountPercent: Long = 0L,
    val stockCount: Long = 0L,
    val imageFrames: List<String> = emptyList(),
    val prosEn: List<String> = emptyList(),
    val prosBn: List<String> = emptyList(),
    val consEn: List<String> = emptyList(),
    val consBn: List<String> = emptyList(),
    val averageRating: Double = 0.0,
    val reviewCount: Long = 0L,
    val soldCount: Long = 0L,
    val featured: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val discountedPriceBdt: Long
        get() = if (discountPercent > 0L) {
            (priceBdt * (100.0 - discountPercent) / 100.0).roundToLong().coerceAtLeast(1L)
        } else {
            priceBdt
        }

    fun localizedTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.BN && titleBn.isNotBlank()) titleBn else titleEn

    fun localizedDescription(lang: AppLanguage): String =
        if (lang == AppLanguage.BN && descriptionBn.isNotBlank()) descriptionBn else descriptionEn

    fun localizedPros(lang: AppLanguage): List<String> =
        if (lang == AppLanguage.BN && prosBn.isNotEmpty()) prosBn else prosEn

    fun localizedCons(lang: AppLanguage): List<String> =
        if (lang == AppLanguage.BN && consBn.isNotEmpty()) consBn else consEn
}

@Keep
@IgnoreExtraProperties
data class ProductReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val productId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val verifiedPurchase: Boolean = false,
    val photoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderLineItem(
    val productId: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val unitPriceBdt: Long = 0L,
    val quantity: Long = 1L,
    val lineTotalBdt: Long = 0L,
    val imageFrame: String = ""
) {
    fun localizedTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.BN && titleBn.isNotBlank()) titleBn else titleEn

    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "titleEn" to titleEn,
        "titleBn" to titleBn,
        "unitPriceBdt" to unitPriceBdt,
        "quantity" to quantity,
        "lineTotalBdt" to lineTotalBdt,
        "imageFrame" to imageFrame
    )
}

enum class DeliveryZone(val feeBdt: Long) {
    INSIDE_DHAKA(60L),
    OUTSIDE_DHAKA(120L);

    companion object {
        fun fromRaw(raw: String?): DeliveryZone =
            entries.firstOrNull { it.name == raw } ?: INSIDE_DHAKA
    }
}

enum class PaymentMethod {
    COD, BKASH, NAGAD, ROCKET, UPAY;

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: COD
    }
}

enum class PaymentStatus {
    UNPAID, PENDING_VERIFICATION, PAID;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class OrderStatus {
    PENDING, CONFIRMED, SHIPPED, DELIVERED, CANCELLED;

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val serialIndex: Long = 0L,
    val serialNumber: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryZone: String = DeliveryZone.INSIDE_DHAKA.name,
    val items: List<OrderLineItem> = emptyList(),
    val subtotalBdt: Long = 0L,
    val deliveryChargeBdt: Long = 60L,
    val discountBdt: Long = 0L,
    val promoCode: String? = null,
    val totalBdt: Long = 0L,
    val paymentMethod: String = PaymentMethod.COD.name,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val transactionId: String? = null,
    val status: String = OrderStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val parsedPaymentStatus: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val parsedDeliveryZone: DeliveryZone get() = DeliveryZone.fromRaw(deliveryZone)
}

@Keep
@IgnoreExtraProperties
data class Coupon(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountType: String = "PERCENT", // PERCENT or FIXED
    val discountValue: Long = 0L,
    val minOrderBdt: Long = 0L,
    val active: Boolean = true,
    val descriptionEn: String = "",
    val descriptionBn: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun computeDiscount(subtotalBdt: Long): Long {
        if (!active || subtotalBdt < minOrderBdt) return 0L
        return if (discountType == "PERCENT") {
            ((subtotalBdt * discountValue) / 100.0).roundToLong().coerceAtMost(subtotalBdt)
        } else {
            discountValue.coerceAtMost(subtotalBdt)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val bodyEn: String = "",
    val bodyBn: String = "",
    val type: String = "ORDER_UPDATE",
    val orderSerial: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BroadcastNotification(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleBn: String = "",
    val bodyEn: String = "",
    val bodyBn: String = "",
    val type: String = "FLASH_SALE",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ReportPeriod {
    DAILY, WEEKLY, MONTHLY, YEARLY, LIFETIME
}

enum class ProductSortOption {
    FEATURED, PRICE_LOW_HIGH, PRICE_HIGH_LOW, TOP_RATED
}
