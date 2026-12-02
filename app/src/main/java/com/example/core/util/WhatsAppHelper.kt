package com.example.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.core.i18n.AppLanguage
import com.example.data.model.Order
import com.example.data.model.Product
import java.net.URLEncoder

object WhatsAppHelper {
    const val STORE_WHATSAPP_NUMBER = "8801312348880"
    const val STORE_CALL_NUMBER = "+8801312348880"

    fun openProductInquiry(
        context: Context,
        product: Product,
        quantity: Int,
        language: AppLanguage
    ) {
        val title = product.localizedTitle(language)
        val unitPrice = product.discountedPriceBdt
        val total = unitPrice * quantity
        val message = if (language == AppLanguage.BN) {
            "আসসালামু আলাইকুম! টপআপ অ্যাপ থেকে অর্ডার/তথ্য জানতে চাচ্ছি:\n" +
                "পণ্য: $title (ID: ${product.id})\n" +
                "পরিমাণ: $quantity টি\n" +
                "একক মূল্য: ৳$unitPrice\n" +
                "মোট মূল্য: ৳$total\n" +
                "দয়া করে বিস্তারিত জানান।"
        } else {
            "Hello TopUp! I'd like to inquire/order from the app:\n" +
                "Product: $title (ID: ${product.id})\n" +
                "Quantity: $quantity\n" +
                "Unit Price: ৳$unitPrice\n" +
                "Total: ৳$total\n" +
                "Please assist me."
        }
        launchWhatsApp(context, message)
    }

    fun openOrderSupport(
        context: Context,
        order: Order,
        language: AppLanguage
    ) {
        val message = if (language == AppLanguage.BN) {
            "আসসালামু আলাইকুম! আমার অর্ডার ${order.serialNumber} সম্পর্কে জানতে চাই।\n" +
                "নাম: ${order.customerName}\n" +
                "মোট বিল: ৳${order.totalBdt} (${order.paymentMethod})"
        } else {
            "Hello TopUp! Regarding my order ${order.serialNumber}:\n" +
                "Name: ${order.customerName}\n" +
                "Total: ৳${order.totalBdt} (${order.paymentMethod})"
        }
        launchWhatsApp(context, message)
    }

    fun openGeneralSupport(context: Context, language: AppLanguage) {
        val message = if (language == AppLanguage.BN) {
            "আসসালামু আলাইকুম! টপআপ শপ থেকে সহায়তা চাই।"
        } else {
            "Hello TopUp! I need assistance with an order/product."
        }
        launchWhatsApp(context, message)
    }

    fun dialStore(context: Context) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$STORE_CALL_NUMBER")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun launchWhatsApp(context: Context, message: String) {
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$STORE_WHATSAPP_NUMBER?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
