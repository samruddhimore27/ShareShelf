package com.example.shareself

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.shareself.databinding.ActivityHomeBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth

// Home activity with bottom navigation and post creation
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        // Protect screen: ensure only authenticated and verified college users enter
        val currentUser = auth.currentUser
        if (currentUser == null || !ShareShelfUtils.isCollegeEmail(currentUser.email)) {
            auth.signOut()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        // Apply system bar padding for immersive edge-to-edge layout
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Toolbar logout: signs out from both Firebase and Google sessions
        binding.toolbar.menu.add("Logout").setOnMenuItemClickListener {
            auth.signOut()
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
            GoogleSignIn.getClient(this, gso).signOut()

            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
            true
        }

        // Load the default Marketplace tab when first opened
        if (savedInstanceState == null) {
            loadFragment(MarketplaceFragment())
        }

        // Handle bottom navigation tab switching
        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_market -> MarketplaceFragment()
                R.id.nav_urgent -> UrgentFragment()
                R.id.nav_lost_found -> LostFoundFragment()
                R.id.nav_borrows -> BorrowsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> MarketplaceFragment()
            }
            loadFragment(fragment)
            true//true because we successfully handled the tab selection.
        }

        // Floating Action Button opens the post creation screen
        binding.fabCreatePost.setOnClickListener {
            startActivity(Intent(this, CreatePostActivity::class.java))
        }
    }

    // Helper function to swap fragments in the container
    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
