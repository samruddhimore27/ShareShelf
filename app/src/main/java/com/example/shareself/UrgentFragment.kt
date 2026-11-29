package com.example.shareself

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.shareself.databinding.FragmentUrgentBinding
import com.example.shareself.databinding.ItemUrgentBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

data class UrgentRequestItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "OTHER",
    val requesterId: String = "",
    val requesterName: String = "Student",
    val requesterContact: String = "",
    val status: String = "OPEN"
)

class UrgentFragment : Fragment() {

    private var _binding: FragmentUrgentBinding? = null
    private val binding get() = _binding!!

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private val allItems = mutableListOf<UrgentRequestItem>()
    private lateinit var adapter: UrgentAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentUrgentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = UrgentAdapter(
            currentUid = auth.currentUser?.uid,
            onHelp = { item ->
                ShareShelfUtils.openWhatsAppOrDialer(
                    requireContext(),
                    item.requesterContact,
                    "Hi ${item.requesterName}, I saw your urgent request on ShareShelf: '${item.title}'. I can help!"
                )
            },
            onMarkFulfilled = { item ->
                db.collection("urgentRequests").document(item.id)
                    .update("status", "FULFILLED")
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Marked as fulfilled!", Toast.LENGTH_SHORT).show()
                    }
            }
        )
        binding.rvUrgent.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUrgent.adapter = adapter

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ -> applyFilters() }
        observeRequests()
    }

    private fun observeRequests() {
        binding.progressBar.visibility = View.VISIBLE
        listener = db.collection("urgentRequests")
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
                        UrgentRequestItem(
                            id = doc.id,
                            title = doc.getString("title") ?: "",
                            description = doc.getString("description") ?: "",
                            category = doc.getString("category") ?: "OTHER",
                            requesterId = doc.getString("requesterId") ?: "",
                            requesterName = doc.getString("requesterName") ?: "Student",
                            requesterContact = doc.getString("requesterContact") ?: "",
                            status = doc.getString("status") ?: "OPEN"
                        )
                    )
                }
                applyFilters()
            }
    }

    private fun applyFilters() {
        val statusFilter = when (binding.chipGroupFilter.checkedChipId) {
            R.id.chipOpen -> "OPEN"
            R.id.chipFulfilled -> "FULFILLED"
            else -> null
        }
        val filtered = allItems.filter { statusFilter == null || it.status == statusFilter }
        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        _binding = null
    }

    private class UrgentAdapter(
        private val currentUid: String?,
        private val onHelp: (UrgentRequestItem) -> Unit,
        private val onMarkFulfilled: (UrgentRequestItem) -> Unit
    ) : RecyclerView.Adapter<UrgentAdapter.VH>() {

        private val items = mutableListOf<UrgentRequestItem>()

        fun submitList(newItems: List<UrgentRequestItem>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemUrgentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        override fun getItemCount(): Int = items.size

        inner class VH(private val b: ItemUrgentBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(item: UrgentRequestItem) {
                b.tvCategory.text = "URGENT • ${item.category}"
                b.tvStatus.text = item.status
                b.tvTitle.text = item.title
                b.tvDescription.text = item.description
                b.tvRequester.text = "Requested by ${item.requesterName}"

                val isOwner = currentUid != null && currentUid == item.requesterId
                if (item.status == "FULFILLED") {
                    b.btnAction.visibility = View.GONE
                } else if (isOwner) {
                    b.btnAction.visibility = View.VISIBLE
                    b.btnAction.text = "Mark as Fulfilled"
                    b.btnAction.setOnClickListener { onMarkFulfilled(item) }
                } else {
                    b.btnAction.visibility = View.VISIBLE
                    b.btnAction.text = "I Can Help (Contact)"
                    b.btnAction.setOnClickListener { onHelp(item) }
                }
            }
        }
    }
}
