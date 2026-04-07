package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val loadingSection = findViewById<LinearLayout>(R.id.loadingSection)
        val buttonSection = findViewById<LinearLayout>(R.id.buttonSection)
        val btnStudentLogin = findViewById<Button>(R.id.btnStudentLogin)
        val btnAdminLogin = findViewById<Button>(R.id.btnAdminLogin)

        // Show loading for 3 seconds then show buttons
        Handler(Looper.getMainLooper()).postDelayed({
            loadingSection.visibility = View.GONE
            buttonSection.visibility = View.VISIBLE
        }, 3000)

        btnStudentLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }

        btnAdminLogin.setOnClickListener {
            startActivity(Intent(this, AdminLoginActivity::class.java))
        }
    }
}