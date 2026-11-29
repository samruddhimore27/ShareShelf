package com.example.shareself

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.shareself.databinding.ActivityMainBinding
import com.google.firebase.auth.FirebaseAuth

// Entry landing screen of ShareShelf offering options to Get Started or Login
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    // Auto-redirect already verified college users directly to HomeActivity
    // Auto-redirect verified college users to HomeActivity
    override fun onStart() {
        super.onStart()
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            if (currentUser.isEmailVerified && ShareShelfUtils.isCollegeEmail(currentUser.email)) {
                startActivity(Intent(this, HomeActivity::class.java))
                finish()
            } else if (!ShareShelfUtils.isCollegeEmail(currentUser.email)) {
                FirebaseAuth.getInstance().signOut()
            }
        }
    }

    // Entry landing screen of ShareShelf offering options to Get Started or Login
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Handle edge-to-edge system window bars (status and navigation bars)
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Navigate new users to the account creation screen
        binding.btnGetStarted.setOnClickListener {
            val intent = Intent(this, SignupActivity::class.java)
            startActivity(intent)
        }

        // Navigate existing members to the login screen
        binding.tvLogin.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
        }
    }
}