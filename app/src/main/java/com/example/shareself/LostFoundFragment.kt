package com.example.shareself

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.shareself.databinding.FragmentLostFoundBinding
import com.example.shareself.databinding.ItemLostFoundBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

// Data class representing a Lost or Found community notice
data class LostFoundItem(
    val id: String = "",
    val type: String = "LOST", // LOST, FOUND
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val imageBase64: String = "",
    val reporterId: String = "",
    val reporterName: String = "Student",
    val reporterContact: String = "",
    val status: String = "OPEN" // OPEN, RESOLVED
)

// Fragment for displaying and managing Lost and Found campus reports
class LostFoundFragment : Fragment() {

    private var _binding: FragmentLostFoundBinding? = null
    private val binding get() = _binding!!

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private val allItems = mutableListOf<LostFoundItem>()
    private lateinit var adapter: LostFoundAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLostFoundBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup adapter with action to contact poster or mark item as resolved
        adapter = LostFoundAdapter(
            currentUid = auth.currentUser?.uid,
            onContact = { item ->
                ShareShelfUtils.openWhatsAppOrDialer(
                    requireContext(),
                    item.reporterContact,
                    "Hi ${item.reporterName}, regarding your ${item.type} post on ShareShelf: '${item.title}'."
                )
            },
            onMarkResolved = { item ->
                // Update post status to RESOLVED in Firestore
                db.collection("lostFound").document(item.id)
                    .update("status", "RESOLVED")
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Marked as resolved!", Toast.LENGTH_SHORT).show()
                    }
            }
        )
        binding.rvLostFound.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLostFound.adapter = adapter

        // Filter between ALL, LOST, and FOUND
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ -> applyFilters() }
        observePosts()
    }

    // Listens for real-time updates from the lostFound collection
    private fun observePosts() {
        binding.progressBar.visibility = View.VISIBLE
        listener = db.collection("lostFound")
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, error ->
                if (_binding == null) return@addSnapshotListener
                binding.progressBar.visibility = View.GONE
                if (error != null) {
                    Toast.makeText(requireContext(), error.localizedMessage ?: "Failed to load", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                allItems.clear()
                snapshots?.documents?.forEach { doc ->
                    allItems.add(
                        LostFoundItem(
                            id = doc.id,
                            type = doc.getString("type") ?: "LOST",
                            title = doc.getString("title") ?: "",
                            description = doc.getString("description") ?: "",
                            location = doc.getString("location") ?: "",
                            imageBase64 = doc.getString("imageBase64") ?: "",
                            reporterId = doc.getString("reporterId") ?: "",
                            reporterName = doc.getString("reporterName") ?: "Student",
                            reporterContact = doc.getString("reporterContact") ?: "",
                            status = doc.getString("status") ?: "OPEN"
                        )
                    )
                }
                applyFilters()
            }
    }

    // Filters items locally by selected category (LOST or FOUND)
    private fun applyFilters() {
        val typeFilter = when (binding.chipGroupFilter.checkedChipId) {
            R.id.chipLost -> "LOST"
            R.id.chipFound -> "FOUND"
            else -> null
        }
        val filtered = allItems.filter { typeFilter == null || it.type == typeFilter }
        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    // Clean up real-time listener on view destruction
    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        _binding = null
    }

    // RecyclerView adapter for lost & found cards
    private class LostFoundAdapter(
        private val currentUid: String?,
        private val onContact: (LostFoundItem) -> Unit,
        private val onMarkResolved: (LostFoundItem) -> Unit
    ) : RecyclerView.Adapter<LostFoundAdapter.VH>() {

        private val items = mutableListOf<LostFoundItem>()

        // Update list of items and refresh layout
        fun submitList(newItems: List<LostFoundItem>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemLostFoundBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        override fun getItemCount(): Int = items.size

        // ViewHolder for displaying post details and handling contact / resolve buttons
        inner class VH(private val b: ItemLostFoundBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(item: LostFoundItem) {
                b.tvType.text = item.type
                b.tvStatus.text = item.status
                b.tvTitle.text = item.title
                b.tvLocation.text = "Location: ${item.location}"
                b.tvReporter.text = "Reported by ${item.reporterName}"
                b.tvDescription.text = item.description

                // Decode item photo or fall back to standard lost & found icon
                val bmp = ShareShelfUtils.decodeBase64ToBitmap(item.imageBase64)
                if (bmp != null) {
                    b.ivThumb.setImageBitmap(bmp)
                } else {
                    b.ivThumb.setImageResource(R.drawable.ic_lostandfound)
                }

                // Show 'Mark as Resolved' for creator, 'Contact Poster' for others, or hide if resolved
                val isOwner = currentUid != null && currentUid == item.reporterId
                if (item.status == "RESOLVED") {
                    b.btnAction.visibility = View.GONE
                } else if (isOwner) {
                    b.btnAction.visibility = View.VISIBLE
                    b.btnAction.text = "Mark as Resolved"
                    b.btnAction.setOnClickListener { onMarkResolved(item) }
                } else {
                    b.btnAction.visibility = View.VISIBLE
                    b.btnAction.text = "Contact Poster"
                    b.btnAction.setOnClickListener { onContact(item) }
                }
            }
        }
    }
}
