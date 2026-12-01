package com.example.shareself

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.shareself.databinding.ActivitySignupBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import android.widget.Toast
import android.content.Intent
import androidx.appcompat.app.AlertDialog

// Handles new user registration via verified college email or Google Sign-In
class SignupActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySignupBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        auth = FirebaseAuth.getInstance()

        // Apply system window insets for edge-to-edge layout
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Validate user inputs and register account with email & password
        binding.btnCreateAccount.setOnClickListener {
            val name = binding.etFullName.text.toString().trim()
            val email = binding.etCollegeEmail.text.toString().trim()
            val contactNo = binding.etContactNo.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val confirmPassword = binding.etConfirmPassword.text.toString()

            binding.tilFullName.error = null
            binding.tilCollegeEmail.error = null
            binding.tilcontactNo.error = null
            binding.tilPassword.error = null
            binding.tilConfirmPassword.error = null

            if (name.isEmpty() || email.isEmpty() || contactNo.isEmpty() ||
                password.isEmpty() || confirmPassword.isEmpty()) {

                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()

            } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() ||
                !ShareShelfUtils.isCollegeEmail(email)) {

                binding.tilCollegeEmail.error = ShareShelfUtils.COLLEGE_EMAIL_ERROR

            } else if (!contactNo.matches(Regex("^[0-9]{10}$"))) {

                binding.tilcontactNo.error = "Enter a valid 10-digit contact number"

            } else if (password.length < 6) {

                binding.tilPassword.error = "Password must be at least 6 characters"

            } else if (password != confirmPassword) {

                binding.tilConfirmPassword.error = "Passwords do not match"

            } else {

                // Create Firebase user and trigger email verification
                binding.btnCreateAccount.isEnabled = false
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this) { task ->
                        if (task.isSuccessful) {
                            val profileUpdates = UserProfileChangeRequest.Builder()
                                .setDisplayName(name)
                                .build()
                            auth.currentUser?.updateProfile(profileUpdates)
                                ?.addOnCompleteListener {
                                    saveUserAndVerifyEmail(name, email, contactNo)
                                } ?: saveUserAndVerifyEmail(name, email, contactNo)
                        } else {
                            binding.btnCreateAccount.isEnabled = true
                            Toast.makeText(
                                this,
                                task.exception?.localizedMessage ?: "Signup failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            }
        }

        // Configure Google Sign-In options
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val googleSignInClient = GoogleSignIn.getClient(this, gso)

        // Activity result launcher for Google account authentication
        val googleSignInLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    val idToken = account?.idToken
                    val email = account?.email

                    if (idToken.isNullOrEmpty()) {
                        binding.btnGoogleSignup.isEnabled = true
                        Toast.makeText(this, "Google Sign-In failed: missing ID token.", Toast.LENGTH_LONG).show()
                        return@registerForActivityResult
                    }

                    // Validate college email domain before creating or authenticating user in Firebase
                    if (!ShareShelfUtils.isCollegeEmail(email)) {
                        binding.btnGoogleSignup.isEnabled = true
                        googleSignInClient.signOut()
                        Toast.makeText(this, ShareShelfUtils.COLLEGE_EMAIL_ERROR, Toast.LENGTH_LONG).show()
                        return@registerForActivityResult
                    }

                    val credential = GoogleAuthProvider.getCredential(idToken, null)
                    auth.signInWithCredential(credential)
                        .addOnCompleteListener(this) { authTask ->
                            binding.btnGoogleSignup.isEnabled = true
                            if (authTask.isSuccessful) {
                                val user = auth.currentUser
                                // Safety check: cleanup session if unauthorized user was created in Firebase
                                if (user == null || !ShareShelfUtils.isCollegeEmail(user.email)) {
                                    user?.delete()
                                    auth.signOut()
                                    googleSignInClient.signOut()
                                    Toast.makeText(this, ShareShelfUtils.COLLEGE_EMAIL_ERROR, Toast.LENGTH_LONG).show()
                                    return@addOnCompleteListener
                                }

                                saveUserAndNavigate(
                                    name = user.displayName ?: "Student",
                                    email = user.email ?: "",
                                    contactNo = null
                                )
                            } else {
                                Toast.makeText(
                                    this,
                                    authTask.exception?.localizedMessage ?: "Firebase authentication failed.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } catch (e: ApiException) {
                    binding.btnGoogleSignup.isEnabled = true
                    Toast.makeText(this, e.localizedMessage ?: "Google Sign-In cancelled or failed.", Toast.LENGTH_LONG).show()
                }
            }

        // Clear existing Google session and open Google sign-in dialog
        binding.btnGoogleSignup.setOnClickListener {
            binding.btnGoogleSignup.isEnabled = false
            googleSignInClient.signOut().addOnCompleteListener(this) {
                googleSignInLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        // Navigate to Login screen
        binding.tvGoToLogin.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
        }
    }

    // Saves user details to Firestore "users" collection
    private fun saveUserToFirestore(name: String, email: String, contactNo: String?) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            val userMap = hashMapOf<String, Any>(
                "uid" to uid,
                "name" to name,
                "email" to email,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!contactNo.isNullOrBlank()) {
                userMap["contactNo"] = contactNo
            }
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .set(userMap, SetOptions.merge())
        }
    }

    // Sends Firebase email verification and alerts the user before signing out
    private fun saveUserAndVerifyEmail(name: String, email: String, contactNo: String?) {
        val user = auth.currentUser
        saveUserToFirestore(name, email, contactNo)
        if (user == null) {
            binding.btnCreateAccount.isEnabled = true
            return
        }
        user.sendEmailVerification()
            .addOnCompleteListener { verifyTask ->
                auth.signOut()
                binding.btnCreateAccount.isEnabled = true
                if (verifyTask.isSuccessful) {
                    AlertDialog.Builder(this)
                        .setTitle("Verify Your Email")
                        .setMessage("We sent a verification link to $email. Please verify your email address before logging in.")
                        .setCancelable(false)
                        .setPositiveButton("Go to Login") { _, _ ->
                            val intent = Intent(this, LoginActivity::class.java)
                            startActivity(intent)
                            finish()
                        }
                        .show()
                } else {
                    Toast.makeText(
                        this,
                        verifyTask.exception?.localizedMessage ?: "Failed to send verification email.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    // Saves profile and navigates directly for pre-verified Google accounts
    private fun saveUserAndNavigate(name: String, email: String, contactNo: String?) {
        saveUserToFirestore(name, email, contactNo)
        navigateAfterSignup()
    }

    // Transition to HomeActivity upon successful signup
    private fun navigateAfterSignup() {
        Toast.makeText(this, "Account created successfully!", Toast.LENGTH_SHORT).show()
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }


}