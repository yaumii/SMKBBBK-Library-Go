package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore

class AdminDashboardActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var tvTotalBooks: TextView
    private lateinit var tvActiveBorrows: TextView
    private lateinit var tvPendingReturns: TextView
    private lateinit var tvTotalStudents: TextView

    private lateinit var cardManageBooks: CardView
    private lateinit var cardMonitorBorrows: CardView
    private lateinit var cardReservations: CardView
    private lateinit var cardManagePoints: CardView
    private lateinit var cardReports: CardView
    private lateinit var cardTotalStudents: CardView
    private lateinit var cardOverdue: CardView
    private lateinit var cardActiveBorrows: CardView
    private lateinit var btnAdminProfile: CardView
    private lateinit var btnAdminNotifications: CardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        auth = FirebaseAuth.getInstance()
        db   = FirebaseFirestore.getInstance()

        tvTotalBooks     = findViewById(R.id.tvTotalBooks)
        tvActiveBorrows  = findViewById(R.id.tvActiveBorrows)
        tvPendingReturns = findViewById(R.id.tvPendingReturns)
        tvTotalStudents  = findViewById(R.id.tvTotalStudents)

        cardManageBooks    = findViewById(R.id.cardManageBooks)
        cardMonitorBorrows = findViewById(R.id.cardMonitorBorrows)
        cardReservations   = findViewById(R.id.cardReservations)
        cardManagePoints   = findViewById(R.id.cardManagePoints)
        cardReports        = findViewById(R.id.cardReports)
        cardTotalStudents  = findViewById(R.id.cardTotalStudents)
        cardOverdue        = findViewById(R.id.cardOverdue)
        cardActiveBorrows  = findViewById(R.id.cardActiveBorrows)
        btnAdminProfile    = findViewById(R.id.btnAdminProfile)
        btnAdminNotifications = findViewById(R.id.btnAdminNotifications)

        loadStats()
        setupAdminNotificationListener()

        cardManageBooks.setOnClickListener {
            startActivity(Intent(this, ManageBooksActivity::class.java))
        }
        cardMonitorBorrows.setOnClickListener {
            startActivity(Intent(this, MonitorBorrowsActivity::class.java))
        }
        cardReservations.setOnClickListener {
            startActivity(Intent(this, ManageReservationsActivity::class.java))
        }
        
        cardManagePoints.setOnClickListener {
            startActivity(Intent(this, ManagePointsActivity::class.java))
        }
        
        cardReports.setOnClickListener {
            startActivity(Intent(this, ReportsActivity::class.java))
        }
        
        cardTotalStudents.setOnClickListener {
            startActivity(Intent(this, ManageStudentsActivity::class.java))
        }

        cardOverdue.setOnClickListener {
            val intent = Intent(this, MonitorBorrowsActivity::class.java)
            intent.putExtra("FILTER_STATUS", "Overdue")
            startActivity(intent)
        }

        cardActiveBorrows.setOnClickListener {
            val intent = Intent(this, MonitorBorrowsActivity::class.java)
            intent.putExtra("FILTER_STATUS", "Borrowed")
            startActivity(intent)
        }

        btnAdminProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        btnAdminNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }
    }

    private fun setupAdminNotificationListener() {
        // Listen for new student reservations to show admin device pop-up
        db.collection("notifications")
            .whereEqualTo("uid", "admin")
            .whereEqualTo("read", false)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                
                for (dc in snapshots.documentChanges) {
                    if (dc.type == DocumentChange.Type.ADDED) {
                        val title = dc.document.getString("title") ?: "Library Go Admin"
                        val message = dc.document.getString("message") ?: "New notification"
                        
                        // FIX: Trigger device notification pop-up FIRST
                        NotificationHelper.showNotification(this, title, message)
                        
                        // Then mark as read so it doesn't pop up again every second
                        db.collection("notifications").document(dc.document.id).update("read", true)
                    }
                }
            }
    }

    private fun loadStats() {
        db.collection("books").addSnapshotListener { docs, _ ->
            docs?.let { tvTotalBooks.text = "${it.size()} Books" }
        }

        db.collection("borrows").whereEqualTo("status", "borrowed").addSnapshotListener { docs, _ ->
            docs?.let { tvActiveBorrows.text = "${it.size()} Active" }
        }

        db.collection("borrows").whereEqualTo("status", "overdue").addSnapshotListener { docs, _ ->
            docs?.let { tvPendingReturns.text = "${it.size()} Overdue" }
        }

        db.collection("users").whereEqualTo("role", "user").addSnapshotListener { docs, _ ->
            docs?.let { tvTotalStudents.text = "${it.size()} Students" }
        }
    }
}