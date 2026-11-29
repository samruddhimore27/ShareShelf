package com.example.shareself

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.shareself.databinding.ActivityCreatePostBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Activity allowing users to create listings, urgent requests, and lost & found posts
class CreatePostActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreatePostBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var encodedImage: String = ""
    private var ownerName: String = "Student"

    // Launcher to select an image from device gallery and convert it to Base64
    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val base64 = ShareShelfUtils.encodeUriToBase64(this, uri)
                if (base64 != null) {
                    encodedImage = base64
                    binding.ivPreview.setImageBitmap(ShareShelfUtils.decodeBase64ToBitmap(base64))
                    binding.ivPreview.visibility = View.VISIBLE
                } else {
                    Toast.makeText(this, "Could not load selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityCreatePostBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Handle system bar insets for edge-to-edge layout
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Prefill poster's name and contact number from Firestore user profile
        val uid = auth.currentUser?.uid
        ownerName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Student"
        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                val savedName = doc.getString("name")
                if (!savedName.isNullOrBlank()) ownerName = savedName
                val savedContact = doc.getString("contactNo")
                if (!savedContact.isNullOrBlank() && binding.etContact.text.isNullOrBlank()) {
                    binding.etContact.setText(savedContact)
                }
            }
        }

        // Dynamically toggle form fields when user switches post types
        binding.chipGroupType.setOnCheckedStateChangeListener { _, _ ->
            updateDynamicFields()
        }
        updateDynamicFields()

        // Button to open gallery image picker
        binding.btnPickImage.setOnClickListener {
            imagePicker.launch("image/*")
        }

        // Button to validate and publish post to Firestore
        binding.btnPublish.setOnClickListener {
            publishPost()
        }
    }

    // Resolves checked chip to post type string
    private fun selectedType(): String = when (binding.chipGroupType.checkedChipId) {
        R.id.chipRent -> "RENT"
        R.id.chipGiveaway -> "GIVEAWAY"
        R.id.chipLend -> "LEND"
        R.id.chipUrgent -> "URGENT"
        R.id.chipLost -> "LOST"
        R.id.chipFound -> "FOUND"
        else -> "SELL"
    }

    // Resolves checked chip to category string
    private fun selectedCategory(): String = when (binding.chipGroupCategory.checkedChipId) {
        R.id.chipCatElectronics -> "ELECTRONICS"
        R.id.chipCatStationery -> "STATIONERY"
        R.id.chipCatFurniture -> "FURNITURE"
        R.id.chipCatOther -> "OTHER"
        else -> "BOOKS"
    }

    // Shows/hides Price, Location, Category, and Image fields depending on selected post type
    private fun updateDynamicFields() {
        val type = selectedType()
        val needsPrice = type == "SELL" || type == "RENT"
        val isLostFound = type == "LOST" || type == "FOUND"
        val showCategory = !isLostFound

        binding.tilPrice.visibility = if (needsPrice) View.VISIBLE else View.GONE
        binding.tilLocation.visibility = if (isLostFound) View.VISIBLE else View.GONE
        binding.tvCategoryLabel.visibility = if (showCategory) View.VISIBLE else View.GONE
        binding.hsvCategory.visibility = if (showCategory) View.VISIBLE else View.GONE
        binding.btnPickImage.visibility = if (type == "URGENT") View.GONE else View.VISIBLE
        if (type == "URGENT") binding.ivPreview.visibility = View.GONE
    }

    // Validates form input fields and saves post to the appropriate Firestore collection
    private fun publishPost() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            return
        }

        val type = selectedType()
        val title = binding.etTitle.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val contact = binding.etContact.text.toString().trim()
        val priceText = binding.etPrice.text.toString().trim()
        val location = binding.etLocation.text.toString().trim()

        binding.tilTitle.error = null
        binding.tilDescription.error = null
        binding.tilPrice.error = null
        binding.tilLocation.error = null
        binding.tilContact.error = null

        if (title.isEmpty()) {
            binding.tilTitle.error = "Title is required"
            return
        }
        if (description.isEmpty()) {
            binding.tilDescription.error = "Description is required"
            return
        }
        if (!contact.matches(Regex("^[0-9]{10}$"))) {
            binding.tilContact.error = "Enter a valid 10-digit contact number"
            return
        }

        val price = if (type == "SELL" || type == "RENT") {
            val parsed = priceText.toDoubleOrNull()
            if (parsed == null || parsed < 0) {
                binding.tilPrice.error = "Enter a valid price"
                return
            }
            parsed
        } else 0.0

        if ((type == "LOST" || type == "FOUND") && location.isEmpty()) {
            binding.tilLocation.error = "Enter where it was lost/found"
            return
        }

        binding.btnPublish.isEnabled = false
        val now = System.currentTimeMillis()

        val (collection, data) = when (type) {
            "URGENT" -> "urgentRequests" to hashMapOf(
                "title" to title,
                "description" to description,
                "category" to selectedCategory(),
                "requesterId" to uid,
                "requesterName" to ownerName,
                "requesterContact" to contact,
                "status" to "OPEN",
                "createdAtMillis" to now
            )
            "LOST", "FOUND" -> "lostFound" to hashMapOf(
                "type" to type,
                "title" to title,
                "description" to description,
                "location" to location,
                "imageBase64" to encodedImage,
                "reporterId" to uid,
                "reporterName" to ownerName,
                "reporterContact" to contact,
                "status" to "OPEN",
                "createdAtMillis" to now
            )
            else -> "listings" to hashMapOf(
                "title" to title,
                "description" to description,
                "listingType" to type,
                "category" to selectedCategory(),
                "price" to price,
                "imageBase64" to encodedImage,
                "ownerId" to uid,
                "ownerName" to ownerName,
                "ownerContact" to contact,
                "status" to "AVAILABLE",
                "borrowerId" to "",
                "borrowerName" to "",
                "dueDateMillis" to 0L,
                "createdAtMillis" to now
            )
        }

        db.collection(collection).add(data)
            .addOnSuccessListener {
                Toast.makeText(this, "Published successfully!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                binding.btnPublish.isEnabled = true
                Toast.makeText(this, e.localizedMessage ?: "Failed to publish", Toast.LENGTH_LONG).show()
            }
    }
}
