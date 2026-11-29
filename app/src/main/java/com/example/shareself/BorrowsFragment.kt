package com.example.shareself

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.shareself.databinding.FragmentBorrowsBinding
import com.example.shareself.databinding.ItemBorrowBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// Fragment for tracking active borrowed and lent items with due dates
class BorrowsFragment : Fragment() {

    private var _binding: FragmentBorrowsBinding? = null
    private val binding get() = _binding!!

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listener: ListenerRegistration? = null
    private val activeBorrows = mutableListOf<ListingItem>()
    private lateinit var adapter: BorrowAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBorrowsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup adapter with contact owner action and mark returned action
        adapter = BorrowAdapter(
            onContact = { item ->
                ShareShelfUtils.openWhatsAppOrDialer(
                    requireContext(),
                    item.ownerContact,
                    "Hi, regarding the borrowed ShareShelf item '${item.title}'."
                )
            },
            onMarkReturned = { item ->
                // Reset listing back to AVAILABLE in Firestore when item is returned
                db.collection("listings").document(item.id)
                    .update(
                        mapOf(
                            "status" to "AVAILABLE",
                            "borrowerId" to "",
                            "borrowerName" to "",
                            "dueDateMillis" to 0L
                        )
                    )
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Marked as returned!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(requireContext(), e.localizedMessage ?: "Update failed", Toast.LENGTH_SHORT).show()
                    }
            }
        )

        binding.rvBorrows.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBorrows.adapter = adapter
        // Switch between 'Borrowed by Me' and 'Lent by Me'
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ -> applyFilters() }

        // Start listening for borrowed items
        observeBorrows()
    }

    // Listens for all listings currently marked as BORROWED
    private fun observeBorrows() {
        binding.progressBar.visibility = View.VISIBLE
        listener = db.collection("listings")
            .whereEqualTo("status", "BORROWED")
            .addSnapshotListener { snapshots, error ->
                if (_binding == null) return@addSnapshotListener
                binding.progressBar.visibility = View.GONE
                if (error != null) {
                    Toast.makeText(requireContext(), error.localizedMessage ?: "Failed to load", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                activeBorrows.clear()
                snapshots?.documents?.forEach { doc ->
                    activeBorrows.add(
                        ListingItem(
                            id = doc.id,
                            title = doc.getString("title") ?: "",
                            ownerId = doc.getString("ownerId") ?: "",
                            ownerName = doc.getString("ownerName") ?: "Student",
                            ownerContact = doc.getString("ownerContact") ?: "",
                            status = doc.getString("status") ?: "BORROWED",
                            borrowerId = doc.getString("borrowerId") ?: "",
                            borrowerName = doc.getString("borrowerName") ?: "Student",
                            dueDateMillis = doc.getLong("dueDateMillis") ?: 0L
                        )
                    )
                }
                applyFilters()
            }
    }

    // Filters items by whether current user is borrower or lender and sorts by due date
    private fun applyFilters() {
        val myUid = auth.currentUser?.uid ?: ""
        val showLent = binding.chipGroupFilter.checkedChipId == R.id.chipLentByMe
        val filtered = activeBorrows
            .filter { if (showLent) it.ownerId == myUid else it.borrowerId == myUid }
            .sortedBy { it.dueDateMillis }

        adapter.submitList(filtered, isLentView = showLent)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    // Clean up real-time listener on destroy
    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        _binding = null
    }

    // Adapter for presenting active borrow records and their countdown status
    private class BorrowAdapter(
        private val onContact: (ListingItem) -> Unit,
        private val onMarkReturned: (ListingItem) -> Unit
    ) : RecyclerView.Adapter<BorrowAdapter.VH>() {

        private val items = mutableListOf<ListingItem>()
        private var isLentView = false

        // Update dataset and view mode (Borrowed vs Lent)
        fun submitList(newItems: List<ListingItem>, isLentView: Boolean) {
            this.isLentView = isLentView
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemBorrowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        override fun getItemCount(): Int = items.size

        // ViewHolder binding individual borrow/lent item cards
        inner class VH(private val b: ItemBorrowBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(item: ListingItem) {
                val ctx = b.root.context
                b.tvRoleBadge.text = if (isLentView) "LENT" else "BORROWED"
                b.tvTitle.text = item.title
                b.tvPerson.text = if (isLentView) {
                    "Borrower: ${item.borrowerName}"
                } else {
                    "Owner: ${item.ownerName}"
                }

                // Calculate remaining days or overdue status based on due date
                val now = System.currentTimeMillis()
                val dateStr = if (item.dueDateMillis > 0L) {
                    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.dueDateMillis))
                } else {
                    "Not set"
                }
                val daysDiff = TimeUnit.MILLISECONDS.toDays(item.dueDateMillis - now)
                val isOverdue = item.dueDateMillis > 0L && item.dueDateMillis < now

                val green = ContextCompat.getColor(ctx, R.color.heading_green)
                val red = Color.parseColor("#B00020")

                // Highlight overdue items in red, normal items in green
                if (isOverdue) {
                    b.tvDueStatus.text = "OVERDUE"
                    b.tvDueStatus.setTextColor(red)
                    b.tvDueDate.text = "Due on $dateStr (Overdue)"
                    b.tvDueDate.setTextColor(red)
                } else {
                    b.tvDueStatus.text = if (daysDiff == 0L) "DUE TODAY" else "$daysDiff DAYS LEFT"
                    b.tvDueStatus.setTextColor(green)
                    b.tvDueDate.text = "Return by $dateStr"
                    b.tvDueDate.setTextColor(green)
                }

                // Show contact button for borrower, or mark returned button for lender
                b.btnContact.visibility = if (isLentView) View.GONE else View.VISIBLE
                b.btnContact.setOnClickListener { onContact(item) }

                b.btnMarkReturned.visibility = if (isLentView) View.VISIBLE else View.GONE
                b.btnMarkReturned.setOnClickListener { onMarkReturned(item) }
            }
        }
    }
}
