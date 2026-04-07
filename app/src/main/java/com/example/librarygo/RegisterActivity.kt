package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etName: EditText
    private lateinit var etStudentId: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmPassword: EditText
    private lateinit var btnRegister: Button
    private lateinit var tvLogin: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        db   = FirebaseFirestore.getInstance()

        etName            = findViewById(R.id.etName)
        etStudentId       = findViewById(R.id.etStudentId)
        etEmail           = findViewById(R.id.etEmail)
        etPassword        = findViewById(R.id.etPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        btnRegister       = findViewById(R.id.btnRegister)
        tvLogin           = findViewById(R.id.tvLogin)
        progressBar       = findViewById(R.id.progressBar)

        btnRegister.setOnClickListener { registerUser() }

        tvLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun registerUser() {
        val name            = etName.text.toString().trim()
        val studentId       = etStudentId.text.toString().trim()
        val email           = etEmail.text.toString().trim()
        val password        = etPassword.text.toString().trim()
        val confirmPassword = etConfirmPassword.text.toString().trim()

        if (name.isEmpty())              { etName.error = "Full name is required"; return }
        if (email.isEmpty())             { etEmail.error = "Email is required"; return }
        if (password.isEmpty())          { etPassword.error = "Password is required"; return }
        if (password.length < 6)         { etPassword.error = "Minimum 6 characters"; return }
        if (password != confirmPassword) { etConfirmPassword.error = "Passwords do not match"; return }

        // Determine role: if admin@gmail.com, they are an admin.
        // Also make Student ID optional for the admin.
        val role = if (email == "admin@gmail.com") "admin" else "user"
        
        if (role == "user" && studentId.isEmpty()) {
            etStudentId.error = "Student ID is required"; return
        }

        progressBar.visibility = View.VISIBLE
        btnRegister.isEnabled  = false

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    val userMap = hashMapOf(
                        "uid"       to uid,
                        "name"      to name,
                        "studentId" to if (role == "admin") "ADMIN" else studentId,
                        "email"     to email,
                        "role"      to role,
                        "createdAt" to System.currentTimeMillis()
                    )
                    
                    db.collection("users").document(uid)
                        .set(userMap)
                        .addOnSuccessListener {
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "Success! Please login as $role", Toast.LENGTH_LONG).show()
                            
                            // If it's admin, go straight to Admin Login screen
                            if (role == "admin") {
                                startActivity(Intent(this, AdminLoginActivity::class.java))
                            } else {
                                startActivity(Intent(this, LoginActivity::class.java))
                            }
                            finish()
                        }
                        .addOnFailureListener { e ->
                            progressBar.visibility = View.GONE
                            btnRegister.isEnabled  = true
                            Toast.makeText(this, "Save error: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    progressBar.visibility = View.GONE
                    btnRegister.isEnabled  = true
                    Toast.makeText(this, "Auth error: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }
}