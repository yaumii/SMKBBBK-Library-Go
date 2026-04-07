package com.example.librarygo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val timestamp: Long = 0,
    val read: Boolean = false,
    val type: String = "",
    val reservationId: String = "",
    val studentUid: String = "",
    val bookTitle: String = "",
    val studentName: String = ""
)

class NotificationsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var rvNotifications: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView

    private val notifications = mutableListOf<NotificationItem>()
    private lateinit var adapter: NotificationsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        db   = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        rvNotifications = findViewById(R.id.rvNotifications)
        progressBar     = findViewById(R.id.progressBar)
        tvEmpty         = findViewById(R.id.tvEmpty)
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        adapter = NotificationsAdapter(notifications, db)
        rvNotifications.layoutManager = LinearLayoutManager(this)
        rvNotifications.adapter = adapter

        checkUserRoleAndLoad()
    }

    private fun checkUserRoleAndLoad() {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE
        
        // Check if user is admin or student to load correct notifications
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val role = doc.getString("role") ?: "user"
            if (role == "admin") {
                loadNotifications("admin")
            } else {
                loadNotifications(uid)
            }
        }.addOnFailureListener {
            loadNotifications(uid) // Fallback to current UID
        }
    }

    private fun loadNotifications(targetUid: String) {
        db.collection("notifications")
            .whereEqualTo("uid", targetUid)
            .addSnapshotListener { docs, _ ->
                progressBar.visibility = View.GONE
                notifications.clear()
                docs?.let {
                    for (doc in it) {
                        notifications.add(NotificationItem(
                            id            = doc.id,
                            title         = doc.getString("title") ?: "",
                            message       = doc.getString("message") ?: "",
                            timestamp     = doc.getLong("timestamp") ?: 0,
                            read          = doc.getBoolean("read") ?: false,
                            type          = doc.getString("type") ?: "",
                            reservationId = doc.getString("reservationId") ?: "",
                            studentUid    = doc.getString("studentUid") ?: "",
                            bookTitle     = doc.getString("bookTitle") ?: "",
                            studentName   = doc.getString("studentName") ?: ""
                        ))
                    }
                }
                notifications.sortByDescending { it.timestamp }
                tvEmpty.visibility = if (notifications.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            }
    }
}

class NotificationsAdapter(
    private val list: List<NotificationItem>,
    private val db: FirebaseFirestore
) : RecyclerView.Adapter<NotificationsAdapter.ViewHolder>() {

    private val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvNotifTitle)
        val tvMsg:   TextView = view.findViewById(R.id.tvNotifMsg)
        val tvTime:  TextView = view.findViewById(R.id.tvNotifTime)
        val btnApprove: Button = view.findViewById(R.id.btnApproveNotif)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]
        holder.tvTitle.text = item.title
        
        val cleanMessage = item.message.replace(". Please come to the library to borrow it.", ".")
                                       .replace(" Please come to the library to borrow it.", "")
        
        holder.tvMsg.text   = cleanMessage
        holder.tvTime.text  = sdf.format(Date(item.timestamp))

        // Show Approve button only for admin reservation notifications
        if (item.type == "reservation" && item.reservationId.isNotEmpty()) {
            holder.btnApprove.visibility = View.VISIBLE
            holder.btnApprove.setOnClickListener {
                approveFromNotification(holder.itemView.context, item)
            }
        } else {
            holder.btnApprove.visibility = View.GONE
        }
    }

    private fun approveFromNotification(context: android.content.Context, item: NotificationItem) {
        AlertDialog.Builder(context)
            .setTitle("Approve Reservation")
            .setMessage("Approve \"${item.bookTitle}\" for ${item.studentName}?")
            .setPositiveButton("Approve") { _, _ ->
                // 1. Update Reservation status
                db.collection("reservations").document(item.reservationId).update("status", "approved")
                    .addOnSuccessListener {
                        // 2. Notify Student
                        val studentNotif = hashMapOf(
                            "uid"       to item.studentUid,
                            "title"     to "Book Available! 📚",
                            "message"   to "Good news! The book \"${item.bookTitle}\" you reserved is now available.",
                            "timestamp" to System.currentTimeMillis(),
                            "read"      to false
                        )
                        db.collection("notifications").add(studentNotif)

                        // 3. Mark this admin notification as "processed" by changing type or deleting
                        db.collection("notifications").document(item.id).update("type", "processed_reservation")
                        
                        Toast.makeText(context, "Reservation Approved!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to approve. Reservation might be deleted.", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun getItemCount() = list.size
}
