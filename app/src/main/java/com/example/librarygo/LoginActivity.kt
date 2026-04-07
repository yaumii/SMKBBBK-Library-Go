package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvRegister: TextView
    private lateinit var tvAdminLogin: TextView
    private lateinit var tvForgotPassword: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        db   = FirebaseFirestore.getInstance()

        etEmail          = findViewById(R.id.etEmail)
        etPassword       = findViewById(R.id.etPassword)
        btnLogin         = findViewById(R.id.btnLogin)
        tvRegister       = findViewById(R.id.tvRegister)
        tvAdminLogin     = findViewById(R.id.tvAdminLogin)
        tvForgotPassword = findViewById(R.id.tvForgotPassword)
        progressBar      = findViewById(R.id.progressBar)

        btnLogin.setOnClickListener { loginUser() }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        tvAdminLogin.setOnClickListener {
            startActivity(Intent(this, AdminLoginActivity::class.java))
        }

        tvForgotPassword.setOnClickListener { handleForgotPassword() }

        // Clear errors when user starts typing
        etEmail.setOnFocusChangeListener    { _, _ -> etEmail.error    = null }
        etPassword.setOnFocusChangeListener { _, _ -> etPassword.error = null }
    }

    private fun loginUser() {
        val email    = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        // ── Validation ────────────────────────────────────────────────
        if (email.isEmpty()) {
            etEmail.error = "Please enter your email"
            etEmail.requestFocus()
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "Please enter a valid email address"
            etEmail.requestFocus()
            return
        }
        if (password.isEmpty()) {
            etPassword.error = "Please enter your password"
            etPassword.requestFocus()
            return
        }
        if (password.length < 6) {
            etPassword.error = "Password must be at least 6 characters"
            etPassword.requestFocus()
            return
        }

        // ── Login ─────────────────────────────────────────────────────
        setLoading(true)

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    db.collection("users").document(uid).get()
                        .addOnSuccessListener { document ->
                            setLoading(false)
                            when {
                                !document.exists() -> {
                                    auth.signOut()
                                    showError("Account not found. Please register first.")
                                }
                                document.getString("role") != "user" -> {
                                    auth.signOut()
                                    showError("This is an admin account. Please use Admin Login.")
                                }
                                else -> {
                                    Toast.makeText(this, "Welcome back! 👋", Toast.LENGTH_SHORT).show()
                                    startActivity(Intent(this, StudentDashboardActivity::class.java))
                                    finish()
                                }
                            }
                        }
                        .addOnFailureListener {
                            setLoading(false)
                            showError("Connection error. Please check your internet and try again.")
                        }
                } else {
                    setLoading(false)
                    handleFirebaseError(task.exception)
                }
            }
    }

    private fun handleFirebaseError(exception: Exception?) {
        val message = when (exception) {
            is FirebaseAuthInvalidUserException -> {
                when (exception.errorCode) {
                    "ERROR_USER_NOT_FOUND"  -> "No account found with this email. Please register first."
                    "ERROR_USER_DISABLED"   -> "This account has been disabled. Please contact the library."
                    else                    -> "Account not found. Please check your email."
                }
            }
            is FirebaseAuthInvalidCredentialsException -> {
                when (exception.errorCode) {
                    "ERROR_WRONG_PASSWORD"  -> "Incorrect password. Please try again."
                    "ERROR_INVALID_EMAIL"   -> "Invalid email format. Please check your email."
                    "ERROR_INVALID_CREDENTIAL" -> "Incorrect email or password. Please try again."
                    else                    -> "Incorrect email or password. Please try again."
                }
            }
            is FirebaseNetworkException ->
                "No internet connection. Please check your Wi-Fi or mobile data."
            else ->
                "Login failed. Please try again."
        }
        showError(message)
    }

    private fun handleForgotPassword() {
        val email = etEmail.text.toString().trim()

        if (email.isEmpty()) {
            etEmail.error = "Enter your email address first"
            etEmail.requestFocus()
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "Enter a valid email address"
            etEmail.requestFocus()
            return
        }

        setLoading(true)
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    Toast.makeText(
                        this,
                        "✅ Password reset email sent to $email. Check your inbox!",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    when (task.exception) {
                        is FirebaseAuthInvalidUserException ->
                            showError("No account found with this email address.")
                        is FirebaseNetworkException ->
                            showError("No internet connection. Please try again.")
                        else ->
                            showError("Failed to send reset email. Please try again.")
                    }
                }
            }
    }

    private fun setLoading(loading: Boolean) {
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        btnLogin.isEnabled     = !loading
        btnLogin.text          = if (loading) "Logging in..." else "LOGIN"
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}