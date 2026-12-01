package com.example.shareself

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.net.URLEncoder

// Data model representing a marketplace item listing
data class ListingItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val listingType: String = "SELL", // SELL, RENT, GIVEAWAY, LEND
    val category: String = "OTHER",
    val price: Double = 0.0,
    val imageBase64: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerContact: String = "",
    val status: String = "AVAILABLE", // AVAILABLE, BORROWED, COMPLETED
    val borrowerId: String = "",
    val borrowerName: String = "",
    val dueDateMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)

// Shared utility functions for validation, image encoding, and contact routing
object ShareShelfUtils {

    const val COLLEGE_EMAIL_DOMAIN = "@iiitl.ac.in"
    const val COLLEGE_EMAIL_ERROR = "Only IIIT Lucknow college email (@iiitl.ac.in) is allowed."

    // Verifies whether an email belongs to the approved college domain
    fun isCollegeEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        val trimmed = email.trim()
        return trimmed.endsWith(COLLEGE_EMAIL_DOMAIN, ignoreCase = true) &&
                trimmed.length > COLLEGE_EMAIL_DOMAIN.length &&
                !trimmed.startsWith("@")
    }

    // Compresses and encodes an image Uri into a Base64 string for Firestore storage
    fun encodeUriToBase64(context: Context, uri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (original == null) return null

            val maxDim = 480
            val scale = minOf(
                maxDim.toFloat() / original.width,
                maxDim.toFloat() / original.height,
                1f
            )
            val width = (original.width * scale).toInt().coerceAtLeast(1)
            val height = (original.height * scale).toInt().coerceAtLeast(1)
            val resized = Bitmap.createScaledBitmap(original, width, height, true)

            val outputStream = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    // Decodes a stored Base64 string back into an Android Bitmap
    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    // Opens WhatsApp with a prefilled message or falls back to the phone dialer
    fun openWhatsAppOrDialer(context: Context, contactNo: String, message: String) {
        val digits = contactNo.filter { it.isDigit() }
        if (digits.isEmpty()) {
            Toast.makeText(context, "No contact number provided by poster.", Toast.LENGTH_SHORT).show()
            return
        }
        val phoneWithCode = if (digits.length == 10) "91$digits" else digits
        try {
            val encodedMsg = URLEncoder.encode(message, "UTF-8")
            val waIntent = Intent(
                Intent.ACTION_VIEW,//: Requests Android to open a particular link.
                Uri.parse("https://wa.me/$phoneWithCode?text=$encodedMsg")
            )
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
            context.startActivity(dialIntent)
            //ACTION_DIAL asks Android to open the phone dialer.
        }
    }
}
