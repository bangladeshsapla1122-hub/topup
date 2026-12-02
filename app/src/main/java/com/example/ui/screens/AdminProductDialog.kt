package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.data.model.Product

@Composable
fun AdminProductDialog(
    initialProduct: Product?,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val strings = LocalStrings.current
    var titleEn by remember { mutableStateOf(initialProduct?.titleEn ?: "") }
    var titleBn by remember { mutableStateOf(initialProduct?.titleBn ?: "") }
    var descEn by remember { mutableStateOf(initialProduct?.descriptionEn ?: "") }
    var descBn by remember { mutableStateOf(initialProduct?.descriptionBn ?: "") }
    var category by remember { mutableStateOf(initialProduct?.category ?: "Electronics") }
    var priceText by remember { mutableStateOf(initialProduct?.priceBdt?.toString() ?: "1500") }
    var discountText by remember { mutableStateOf(initialProduct?.discountPercent?.toString() ?: "0") }
    var stockText by remember { mutableStateOf(initialProduct?.stockCount?.toString() ?: "20") }
    var framesText by remember {
        mutableStateOf(
            initialProduct?.imageFrames?.joinToString(", ") ?: "res://img_product_electronics, res://img_hero_banner"
        )
    }
    var prosEnText by remember { mutableStateOf(initialProduct?.prosEn?.joinToString("\n") ?: "") }
    var prosBnText by remember { mutableStateOf(initialProduct?.prosBn?.joinToString("\n") ?: "") }
    var consEnText by remember { mutableStateOf(initialProduct?.consEn?.joinToString("\n") ?: "") }
    var consBnText by remember { mutableStateOf(initialProduct?.consBn?.joinToString("\n") ?: "") }
    var featured by remember { mutableStateOf(initialProduct?.featured ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialProduct == null) strings.addProduct else strings.editProduct)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = { Text("Title (English)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleBn,
                    onValueChange = { titleBn = it },
                    label = { Text("Title (বাংলা)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter(Char::isDigit) },
                        label = { Text("Price ৳") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter(Char::isDigit) },
                        label = { Text("Off %") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter(Char::isDigit) },
                        label = { Text("Stock") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = descEn,
                    onValueChange = { descEn = it },
                    label = { Text("Description (EN)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descBn,
                    onValueChange = { descBn = it },
                    label = { Text("Description (বাংলা)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = framesText,
                    onValueChange = { framesText = it },
                    label = { Text("Image Frames (comma URLs or res://...)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prosEnText,
                    onValueChange = { prosEnText = it },
                    label = { Text("Pros EN (one per line)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prosBnText,
                    onValueChange = { prosBnText = it },
                    label = { Text("ভালো দিক (প্রতি লাইনে একটি)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = consEnText,
                    onValueChange = { consEnText = it },
                    label = { Text("Cons EN (one per line)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = consBnText,
                    onValueChange = { consBnText = it },
                    label = { Text("মন্দ দিক (প্রতি লাইনে একটি)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = featured, onCheckedChange = { featured = it })
                    Text("Featured product")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val splitLines: (String) -> List<String> = { raw ->
                        raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    }
                    val frames = framesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    val result = Product(
                        id = initialProduct?.id ?: "",
                        titleEn = titleEn.trim().ifBlank { "New Product" },
                        titleBn = titleBn.trim().ifBlank { titleEn.trim().ifBlank { "নতুন পণ্য" } },
                        descriptionEn = descEn.trim().ifBlank { "Quality product from TopUp." },
                        descriptionBn = descBn.trim().ifBlank { descEn.trim().ifBlank { "টপআপ থেকে সেরা মানের পণ্য।" } },
                        category = category.trim().ifBlank { "Electronics" },
                        priceBdt = priceText.toLongOrNull()?.coerceAtLeast(1L) ?: 100L,
                        discountPercent = discountText.toLongOrNull()?.coerceIn(0L, 95L) ?: 0L,
                        stockCount = stockText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                        imageFrames = frames.ifEmpty { listOf("res://img_hero_banner") },
                        prosEn = splitLines(prosEnText),
                        prosBn = splitLines(prosBnText),
                        consEn = splitLines(consEnText),
                        consBn = splitLines(consBnText),
                        averageRating = initialProduct?.averageRating ?: 5.0,
                        reviewCount = initialProduct?.reviewCount ?: 0L,
                        soldCount = initialProduct?.soldCount ?: 0L,
                        featured = featured,
                        active = true
                    )
                    onSave(result)
                },
                enabled = titleEn.isNotBlank() || titleBn.isNotBlank()
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
