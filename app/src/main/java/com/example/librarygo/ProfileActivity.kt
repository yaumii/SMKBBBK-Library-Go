package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ProfileActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var tvName: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvStudentId: TextView
    private lateinit var tvPoints: TextView
    private lateinit var layoutStudentId: View
    private lateinit var layoutPoints: View
    private lateinit var btnLogout: Button
    private lateinit var btnBack: ImageView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        db   = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        tvName          = findViewById(R.id.tvName)
        tvEmail         = findViewById(R.id.tvEmail)
        tvStudentId     = findViewById(R.id.tvStudentId)
        tvPoints        = findViewById(R.id.tvPoints)
        layoutStudentId = findViewById(R.id.layoutStudentId)
        layoutPoints    = findViewById(R.id.layoutPoints)
        btnLogout       = findViewById(R.id.btnLogout)
        btnBack         = findViewById(R.id.btnBack)
        progressBar     = findViewById(R.id.progressBar)

        btnBack.setOnClickListener { finish() }

        btnLogout.setOnClickListener {
            auth.signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finishAffinity()
        }

        loadProfile()
    }

    private fun loadProfile() {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                progressBar.visibility = View.GONE
                val name = doc.getString("name") ?: "-"
                val role = doc.getString("role") ?: "user"
                
                tvName.text  = name
                tvEmail.text = doc.getString("email") ?: "-"
                
                if (role == "admin") {
                    // Hide student specific fields for admin
                    layoutStudentId.visibility = View.GONE
                    layoutPoints.visibility    = View.GONE
                } else {
                    // Show for regular students
                    layoutStudentId.visibility = View.VISIBLE
                    layoutPoints.visibility    = View.VISIBLE
                    tvStudentId.text = doc.getString("studentId") ?: "-"
                    tvPoints.text    = "${doc.getLong("points") ?: 0} pts"
                }
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show()
            }
    }
}