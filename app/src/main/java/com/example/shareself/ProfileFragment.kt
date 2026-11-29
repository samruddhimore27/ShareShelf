package com.example.shareself

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.shareself.databinding.FragmentProfileBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var adapter: ListingAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ListingAdapter { item ->
            val intent = Intent(requireContext(), ListingDetailActivity::class.java)
            intent.putExtra(ListingDetailActivity.EXTRA_LISTING_ID, item.id)
            startActivity(intent)
        }
        binding.rvMyListings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMyListings.adapter = adapter

        binding.btnLogout.setOnClickListener {
            auth.signOut()
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
            GoogleSignIn.getClient(requireContext(), gso).signOut()
            val intent = Intent(requireContext(), MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            activity?.finish()
        }

        loadProfile()
        loadMyListings()
        loadStats()
    }

    override fun onResume() {
        super.onResume()
        loadMyListings()
        loadStats()
    }

    private fun loadProfile() {
        val user = auth.currentUser
        val uid = user?.uid ?: return

        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Student"
        binding.tvName.text = displayName
        binding.tvEmail.text = user.email ?: ""
        binding.tvAvatar.text = displayName.first().uppercase()

        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            if (_binding == null) return@addOnSuccessListener
            val name = doc.getString("name")?.takeIf { it.isNotBlank() }
            if (name != null) {
                binding.tvName.text = name
                binding.tvAvatar.text = name.first().uppercase()
            }
            val contact = doc.getString("contactNo")
            if (!contact.isNullOrBlank()) {
                binding.tvContact.text = "Contact: $contact"
                binding.tvContact.visibility = View.VISIBLE
            }
        }
    }

    private fun loadMyListings() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("listings")
            .whereEqualTo("ownerId", uid)
            .get()
            .addOnSuccessListener { snapshots ->
                if (_binding == null) return@addOnSuccessListener
                val myItems = snapshots.documents.map { doc ->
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
                        status = doc.getString("status") ?: "AVAILABLE"
                    )
                }.sortedByDescending { it.createdAtMillis }

                adapter.submitList(myItems)
                binding.tvNoListings.visibility = if (myItems.isEmpty()) View.VISIBLE else View.GONE
            }
    }

    private fun loadStats() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("listings").whereEqualTo("ownerId", uid).get()
            .addOnSuccessListener { snap ->
                if (_binding == null) return@addOnSuccessListener
                binding.tvListingsCount.text = snap.size().toString()
            }
        db.collection("urgentRequests").whereEqualTo("requesterId", uid).get()
            .addOnSuccessListener { snap ->
                if (_binding == null) return@addOnSuccessListener
                binding.tvUrgentCount.text = snap.size().toString()
            }
        db.collection("lostFound").whereEqualTo("reporterId", uid).get()
            .addOnSuccessListener { snap ->
                if (_binding == null) return@addOnSuccessListener
                binding.tvLostFoundCount.text = snap.size().toString()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
