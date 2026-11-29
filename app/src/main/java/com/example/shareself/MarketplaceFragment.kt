package com.example.shareself

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shareself.databinding.FragmentMarketplaceBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

// Fragment displaying all browseable marketplace items with real-time search and chip filters
class MarketplaceFragment : Fragment() {

    private var _binding: FragmentMarketplaceBinding? = null
    private val binding get() = _binding!!

    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private val allListings = mutableListOf<ListingItem>()
    private lateinit var adapter: ListingAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMarketplaceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup RecyclerView adapter with click action to open details
        adapter = ListingAdapter { item ->
            val intent = Intent(requireContext(), ListingDetailActivity::class.java)
            intent.putExtra(ListingDetailActivity.EXTRA_LISTING_ID, item.id)
            startActivity(intent)
        }
        binding.rvListings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvListings.adapter = adapter

        // Filter listings whenever chip selection changes
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ -> applyFilters() }

        // Live search filter as the user types
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { applyFilters() }
        })

        // Listen for real-time Firestore updates on listings
        observeListings()
    }

    // Subscribes to real-time changes in Firestore listings collection
    private fun observeListings() {
        binding.progressBar.visibility = View.VISIBLE
        listener = db.collection("listings")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, error ->
                if (_binding == null) return@addSnapshotListener
                binding.progressBar.visibility = View.GONE
                if (error != null) {
                    Toast.makeText(requireContext(), error.localizedMessage ?: "Error loading listings", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                allListings.clear()
                snapshots?.documents?.forEach { doc ->
                    allListings.add(
                        ListingItem(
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
                            dueDateMillis = doc.getLong("dueDateMillis") ?: 0L,
                            createdAtMillis = doc.getLong("createdAtMillis") ?: 0L
                        )
                    )
                }
                applyFilters()
            }
    }

    // Filters cached listings locally by selected listing type and search query
    private fun applyFilters() {
        val query = binding.etSearch.text?.toString()?.trim()?.lowercase() ?: ""
        val selectedType = when (binding.chipGroupFilter.checkedChipId) {
            R.id.chipFilterSell -> "SELL"
            R.id.chipFilterRent -> "RENT"
            R.id.chipFilterGiveaway -> "GIVEAWAY"
            R.id.chipFilterLend -> "LEND"
            else -> null
        }

        val filtered = allListings.filter { item ->
            val matchesType = selectedType == null || item.listingType == selectedType
            val matchesQuery = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.description.lowercase().contains(query) ||
                item.category.lowercase().contains(query)
            matchesType && matchesQuery
        }

        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    // Clean up snapshot listener and view binding to avoid memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        _binding = null
    }
}
