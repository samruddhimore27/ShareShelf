package com.example.shareself

import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.Toast
import android.content.Intent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.shareself.databinding.ActivityLoginBinding
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

// Handles user sign in via college email/password or Google authentication
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        auth = FirebaseAuth.getInstance()

        // Apply system window insets for edge-to-edge layout
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        var loginWithMobile = false

        // Toggle input fields between College Email and Mobile Number mode
        binding.tvSwitchLoginMethod.setOnClickListener {
            loginWithMobile = !loginWithMobile

            if (loginWithMobile) {
                binding.tvLoginEmail.text = "Contact Number"
                binding.tilLoginEmail.hint = "Enter your contact number"
                binding.etLoginEmail.inputType = InputType.TYPE_CLASS_PHONE
                binding.tvSwitchLoginMethod.text = "Login with College Email"
            } else {
                binding.tvLoginEmail.text = "College Email Address"
                binding.tilLoginEmail.hint = "Enter your college email"
                binding.etLoginEmail.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                binding.tvSwitchLoginMethod.text = "Login with Contact Number"
            }

            binding.etLoginEmail.text?.clear()
            binding.tilLoginEmail.error = null
        }

        // Configure Google Sign-In with web client ID and email request
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val googleSignInClient = GoogleSignIn.getClient(this, gso)

        // Activity result launcher to handle Google sign-in response
        val googleSignInLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    val idToken = account?.idToken
                    val email = account?.email

                    if (idToken.isNullOrEmpty()) {
                        binding.btnGoogleLogin.isEnabled = true
                        Toast.makeText(this, "Google Sign-In failed: missing ID token.", Toast.LENGTH_LONG).show()
                        return@registerForActivityResult
                    }

                    // Enforce approved college email domain before contacting Firebase
                    if (!ShareShelfUtils.isCollegeEmail(email)) {
                        binding.btnGoogleLogin.isEnabled = true
                        googleSignInClient.signOut()
                        Toast.makeText(this, ShareShelfUtils.COLLEGE_EMAIL_ERROR, Toast.LENGTH_LONG).show()
                        return@registerForActivityResult
                    }

                    val credential = GoogleAuthProvider.getCredential(idToken, null)
                    auth.signInWithCredential(credential)
                        .addOnCompleteListener(this) { authTask ->
                            binding.btnGoogleLogin.isEnabled = true
                            if (authTask.isSuccessful) {
                                val user = auth.currentUser
                                // Safety check: purge session if an unauthorized user was created in Firebase
                                if (user == null || !ShareShelfUtils.isCollegeEmail(user.email)) {
                                    user?.delete()
                                    auth.signOut()
                                    googleSignInClient.signOut()
                                    Toast.makeText(this, ShareShelfUtils.COLLEGE_EMAIL_ERROR, Toast.LENGTH_LONG).show()
                                    return@addOnCompleteListener
                                }

                                // Sync Google user profile to Firestore
                                val userMap = hashMapOf<String, Any>(
                                    "uid" to user.uid,
                                    "name" to (user.displayName ?: "Student"),
                                    "email" to (user.email ?: ""),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                                FirebaseFirestore.getInstance()
                                    .collection("users")
                                    .document(user.uid)
                                    .set(userMap, SetOptions.merge())

                                Toast.makeText(this, "Google login successful!", Toast.LENGTH_SHORT).show()
                                val intent = Intent(this, HomeActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                }
                                startActivity(intent)
                                finish()
                            } else {
                                Toast.makeText(
                                    this,
                                    authTask.exception?.localizedMessage ?: "Firebase authentication failed.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } catch (e: ApiException) {
                    binding.btnGoogleLogin.isEnabled = true
                    Toast.makeText(this, e.localizedMessage ?: "Google Sign-In cancelled or failed.", Toast.LENGTH_LONG).show()
                }
            }

        // Clear existing Google session first so the account chooser dialog is always shown
        binding.btnGoogleLogin.setOnClickListener {
            binding.btnGoogleLogin.isEnabled = false
            googleSignInClient.signOut().addOnCompleteListener(this) {
                googleSignInLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        // Open signup screen
        binding.tvGoToSignup.setOnClickListener {
            val intent = Intent(this, SignupActivity::class.java)
            startActivity(intent)
        }

        // Email and password login handler
        binding.btnLogin.setOnClickListener {
            val userInput = binding.etLoginEmail.text.toString().trim()
            val password = binding.etLoginPassword.text.toString().trim()

            if (userInput.isEmpty()) {
                binding.tilLoginEmail.error = "This field cannot be empty"
                return@setOnClickListener
            }

            binding.tilLoginEmail.error = null

            if (loginWithMobile) {
                if (!userInput.matches(Regex("^[0-9]{10}$"))) {
                    binding.tilLoginEmail.error = "Enter a valid 10-digit mobile number"
                    return@setOnClickListener
                }
            } else {
                if (!Patterns.EMAIL_ADDRESS.matcher(userInput).matches()) {
                    binding.tilLoginEmail.error = "Enter a valid email address"
                    return@setOnClickListener
                }
                if (!ShareShelfUtils.isCollegeEmail(userInput)) {
                    binding.tilLoginEmail.error = ShareShelfUtils.COLLEGE_EMAIL_ERROR
                    return@setOnClickListener
                }
            }

            if (password.isEmpty()) {
                binding.tilLoginPassword.error = "Please enter your password"
                return@setOnClickListener
            }

            binding.tilLoginPassword.error = null

            if (loginWithMobile) {
                Toast.makeText(
                    this,
                    "Mobile login requires OTP verification. Please log in with your college email.",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }

            // Authenticate with Firebase Email/Password
            binding.btnLogin.isEnabled = false
            auth.signInWithEmailAndPassword(userInput, password)
                .addOnCompleteListener(this) { task ->
                    binding.btnLogin.isEnabled = true
                    if (task.isSuccessful) {
                        val user = auth.currentUser
                        // Block unverified email accounts from logging in
                        if (user != null && !user.isEmailVerified) {
                            AlertDialog.Builder(this)
                                .setTitle("Email Not Verified")
                                .setMessage("Please verify your email ($userInput) before logging in. Check your inbox or spam folder.")
                                .setCancelable(false)
                                .setPositiveButton("OK") { _, _ -> auth.signOut() }
                                .setNeutralButton("Resend Email") { _, _ ->
                                    user.sendEmailVerification()
                                        .addOnCompleteListener { resendTask ->
                                            auth.signOut()
                                            if (resendTask.isSuccessful) {
                                                Toast.makeText(this, "Verification email sent!", Toast.LENGTH_LONG).show()
                                            } else {
                                                Toast.makeText(
                                                    this,
                                                    resendTask.exception?.localizedMessage ?: "Failed to resend email.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                }
                                .show()
                            return@addOnCompleteListener
                        }
                        Toast.makeText(this, "Login successful!", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this, HomeActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    } else {
                        Toast.makeText(
                            this,
                            task.exception?.localizedMessage ?: "Login failed",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
        }
    }
}
