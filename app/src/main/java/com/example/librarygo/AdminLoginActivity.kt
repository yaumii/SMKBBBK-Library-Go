package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore

class AdminLoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnAdminLogin: Button
    private lateinit var tvBackToUser: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_login)

        auth = FirebaseAuth.getInstance()
        db   = FirebaseFirestore.getInstance()

        etEmail       = findViewById(R.id.etEmail)
        etPassword    = findViewById(R.id.etPassword)
        btnAdminLogin = findViewById(R.id.btnAdminLogin)
        tvBackToUser  = findViewById(R.id.tvBackToUser)
        progressBar   = findViewById(R.id.progressBar)

        btnAdminLogin.setOnClickListener { loginAdmin() }

        tvBackToUser.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun loginAdmin() {
        val email    = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        if (email.isEmpty()) {
            etEmail.error = "Enter admin email"
            return
        }

        // Restriction: Only allow admin@gmail.com
        if (email != "admin@gmail.com") {
            showError("Access Denied: Only authorized admin can login.")
            return
        }

        if (password.isEmpty()) {
            etPassword.error = "Enter admin password"
            return
        }

        // Restriction: Only allow admin123
        if (password != "admin123") {
            showError("Incorrect Password. Please try again.")
            return
        }

        setLoading(true)

        // 1. Try to sign in
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    checkAndFixAdminRole(uid, email)
                } else {
                    val exception = task.exception
                    // If user doesn't exist at all in Auth, create them
                    if (exception is FirebaseAuthInvalidUserException) {
                        createAdminAccount(email, password)
                    } else {
                        setLoading(false)
                        showError("Login Error: ${exception?.message}")
                    }
                }
            }
    }

    private fun createAdminAccount(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    checkAndFixAdminRole(uid, email)
                } else {
                    setLoading(false)
                    showError("Auth Error: ${task.exception?.message}")
                }
            }
    }

    private fun checkAndFixAdminRole(uid: String, email: String) {
        // Ensure this specific UID is set as admin in Firestore
        val adminData = hashMapOf(
            "uid" to uid,
            "email" to email,
            "name" to "Admin",
            "role" to "admin"
        )

        db.collection("users").document(uid).set(adminData)
            .addOnSuccessListener {
                setLoading(false)
                Toast.makeText(this, "Admin Login Successful! 🛡️", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, AdminDashboardActivity::class.java))
                finish()
            }
            .addOnFailureListener {
                setLoading(false)
                showError("Database Error: Could not verify role.")
            }
    }

    private fun setLoading(loading: Boolean) {
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        btnAdminLogin.isEnabled = !loading
    }

    private fun showError(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}