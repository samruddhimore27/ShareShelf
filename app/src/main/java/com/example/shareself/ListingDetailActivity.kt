package com.example.shareself

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.shareself.databinding.ActivityListingDetailBinding
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Displays full item details, contact options, borrow request, and owner deletion
class ListingDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListingDetailBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var currentItem: ListingItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityListingDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Retrieve the listing ID passed via Intent extra
        val listingId = intent.getStringExtra(EXTRA_LISTING_ID)
        if (listingId.isNullOrBlank()) {
            finish()
            return
        }

        loadListing(listingId)

        // Contact button triggers WhatsApp or phone dialer
        binding.btnContact.setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            ShareShelfUtils.openWhatsAppOrDialer(
                this,
                item.ownerContact,
                "Hi ${item.ownerName}, I saw your ShareShelf listing '${item.title}'."
            )
        }

        // Borrow button opens date picker to request item with return date
        binding.btnBorrow.setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            pickDueDateAndBorrow(item)
        }

        // Owner-only button to delete listing from Firestore
        binding.btnDelete.setOnClickListener {
            db.collection("listings").document(listingId).delete()
                .addOnSuccessListener {
                    Toast.makeText(this, "Listing deleted", Toast.LENGTH_SHORT).show()
                    finish()
                }
        }
    }

    // Fetches listing data from Firestore and binds it to the UI
    private fun loadListing(listingId: String) {
        db.collection("listings").document(listingId).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Listing not found", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }
                val item = ListingItem(
                    id = doc.id,
                    title = doc.getString("title") ?: "",
                    description = doc.getString("description") ?: "",
                    listingType = doc.getString("listingType") ?: "SELL",
                    category = doc.getString("category") ?: "OTHER",
                    price = doc.getDouble("price") ?: 0.0,
                    imageBase64 = doc.getString("imageBase64") ?: "",
                    ownerId = doc.getString("ownerId") ?: "",
                    ownerName = doc.getString("ownerName") ?: "Student",
                    ownerContact = doc.getString("ownerContact") ?: "",
                    status = doc.getString("status") ?: "AVAILABLE",
                    borrowerId = doc.getString("borrowerId") ?: "",
                    borrowerName = doc.getString("borrowerName") ?: "",
                    dueDateMillis = doc.getLong("dueDateMillis") ?: 0L
                )
                currentItem = item
                bindItem(item)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, e.localizedMessage ?: "Failed to load", Toast.LENGTH_SHORT).show()
            }
    }

    private fun bindItem(item: ListingItem) {
        binding.tvTypeBadge.text = item.listingType
        binding.tvStatusBadge.text = item.status
        binding.tvTitle.text = item.title
        binding.tvDescription.text = item.description
        binding.tvMeta.text = "Posted by ${item.ownerName} • ${item.category}"
        binding.tvPrice.text = when (item.listingType) {
            "GIVEAWAY" -> "Free"
            "LEND" -> "Borrow / Lend"
            "RENT" -> "₹${item.price.toInt()} (Rent)"
            else -> "₹${item.price.toInt()}"
        }

        val bmp = ShareShelfUtils.decodeBase64ToBitmap(item.imageBase64)
        if (bmp != null) {
            binding.ivPhoto.setImageBitmap(bmp)
            binding.ivPhoto.scaleType = ImageView.ScaleType.CENTER_CROP
            binding.ivPhoto.setPadding(0, 0, 0, 0)
        } else {
            binding.ivPhoto.setImageResource(R.drawable.ic_image)
            binding.ivPhoto.scaleType = ImageView.ScaleType.CENTER_INSIDE
            val p = (20 * resources.displayMetrics.density).toInt()
            binding.ivPhoto.setPadding(p, p, p, p)
        }

        if (item.status == "BORROWED" && item.dueDateMillis > 0L) {
            val formatted = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                .format(Date(item.dueDateMillis))
            binding.tvBorrowInfo.text = "Borrowed by ${item.borrowerName} • Return by $formatted"
            binding.tvBorrowInfo.visibility = View.VISIBLE
        } else {
            binding.tvBorrowInfo.visibility = View.GONE
        }

        val myUid = auth.currentUser?.uid
        val isOwner = myUid != null && myUid == item.ownerId
        binding.btnDelete.visibility = if (isOwner) View.VISIBLE else View.GONE
        binding.btnBorrow.visibility =
            if (!isOwner && item.listingType == "LEND" && item.status == "AVAILABLE") View.VISIBLE else View.GONE
    }

    private fun pickDueDateAndBorrow(item: ListingItem) {
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.now())
            .build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Return Due Date")
            .setCalendarConstraints(constraints)
            .build()

        picker.addOnPositiveButtonClickListener { dueMillis ->
            val myUid = auth.currentUser?.uid ?: return@addOnPositiveButtonClickListener
            val myName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Student"

            db.collection("listings").document(item.id)
                .update(
                    mapOf(
                        "status" to "BORROWED",
                        "borrowerId" to myUid,
                        "borrowerName" to myName,
                        "dueDateMillis" to dueMillis
                    )
                )
                .addOnSuccessListener {
                    Toast.makeText(this, "Marked as borrowed! Track it in Borrows tab.", Toast.LENGTH_LONG).show()
                    loadListing(item.id)
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, e.localizedMessage ?: "Failed to update", Toast.LENGTH_SHORT).show()
                }
        }
        picker.show(supportFragmentManager, "due_date_picker")
    }

    companion object {
        const val EXTRA_LISTING_ID = "listing_id"
    }
}
