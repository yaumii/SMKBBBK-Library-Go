package com.example.librarygo

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore

class StudentDashboardActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var tvWelcome: TextView
    private lateinit var tvPoints: TextView
    private lateinit var tvBorrowedCount: TextView
    private lateinit var tvDueSoon: TextView

    private lateinit var cardSearch: CardView
    private lateinit var cardBorrow: CardView
    private lateinit var cardHistory: CardView
    private lateinit var cardRewards: CardView
    private lateinit var cardBorrowedStats: CardView
    private lateinit var btnProfile: CardView
    private lateinit var btnNotifications: CardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        auth = FirebaseAuth.getInstance()
        db   = FirebaseFirestore.getInstance()

        tvWelcome         = findViewById(R.id.tvWelcome)
        tvPoints          = findViewById(R.id.tvPoints)
        tvBorrowedCount   = findViewById(R.id.tvBorrowedCount)
        tvDueSoon         = findViewById(R.id.tvDueSoon)
        cardSearch        = findViewById(R.id.cardSearch)
        cardBorrow        = findViewById(R.id.cardBorrow)
        cardHistory       = findViewById(R.id.cardHistory)
        cardRewards       = findViewById(R.id.cardRewards)
        cardBorrowedStats = findViewById(R.id.cardBorrowedStats)
        btnProfile        = findViewById(R.id.btnProfile)
        btnNotifications  = findViewById(R.id.btnNotifications)

        loadStudentData()
        setupNotificationListener()

        // Notifications
        btnNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        // Search Books
        cardSearch.setOnClickListener {
            startActivity(Intent(this, SearchBooksActivity::class.java))
        }

        // Borrow Book
        cardBorrow.setOnClickListener {
            startActivity(Intent(this, BorrowBookActivity::class.java))
        }

        // Click on the Borrowed Stats card to go to Return screen (History)
        cardBorrowedStats.setOnClickListener {
            startActivity(Intent(this, BorrowHistoryActivity::class.java))
        }

        // Borrow History
        cardHistory.setOnClickListener {
            startActivity(Intent(this, BorrowHistoryActivity::class.java))
        }

        // Rewards
        cardRewards.setOnClickListener {
            startActivity(Intent(this, RewardsActivity::class.java))
        }

        // Profile
        btnProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

    private fun setupNotificationListener() {
        val uid = auth.currentUser?.uid ?: return
        
        // Listen for new approved reservations to show device pop-up
        db.collection("notifications")
            .whereEqualTo("uid", uid)
            .whereEqualTo("read", false)
            .addSnapshotListener { snapshots, e ->
                if (e != null || snapshots == null) return@addSnapshotListener
                
                for (dc in snapshots.documentChanges) {
                    if (dc.type == DocumentChange.Type.ADDED) {
                        val title = dc.document.getString("title") ?: "Library Go"
                        val message = dc.document.getString("message") ?: "New alert!"
                        
                        // Trigger device notification pop-up
                        NotificationHelper.showNotification(this, title, message)
                        
                        // FIX: Mark as read ONLY after the user sees it, or keep track locally.
                        // For now, we update it to 'read: true' so it doesn't pop up multiple times,
                        // but it should still be visible in the Notifications list.
                        db.collection("notifications").document(dc.document.id).update("read", true)
                    }
                }
            }
    }

    private fun loadStudentData() {
        val uid = auth.currentUser?.uid ?: return

        // Use real-time listener for points and name
        db.collection("users").document(uid).addSnapshotListener { document, _ ->
            if (document != null && document.exists()) {
                val name   = document.getString("name") ?: "Student"
                val points = document.getLong("points") ?: 0
                val firstName = name.split(" ")[0]
                tvWelcome.text = "Hello, $firstName! 👋"
                tvPoints.text  = "$points pts"
            }
        }

        // Use real-time listener for borrowed count
        db.collection("borrows")
            .whereEqualTo("uid", uid)
            .whereEqualTo("status", "borrowed")
            .addSnapshotListener { docs, _ ->
                if (docs != null) {
                    tvBorrowedCount.text = "${docs.size()} Book(s)"

                    // Check for books due within 3 days
                    val now = System.currentTimeMillis()
                    val threeDays = 3L * 24 * 60 * 60 * 1000
                    val dueSoon = docs.count { doc ->
                        val dueDate = doc.getLong("dueDate") ?: 0
                        dueDate in (now + 1)..(now + threeDays)
                    }
                    tvDueSoon.text = if (dueSoon > 0) "$dueSoon Due Soon ⚠️" else "All Good ✅"
                }
            }
    }
}