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
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

// ─── Data Class ───────────────────────────────────────────────────────────
data class Reservation(
    val id: String = "",
    val uid: String = "",
    val studentName: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val reserveDate: Long = 0,
    val status: String = "pending"
)

// ─── Manage Reservations ───────────────────────────────────────────────────
class ManageReservationsActivity : AppCompatActivity() {
    private lateinit var db: FirebaseFirestore
    private lateinit var rvReservations: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    
    private val reservations = mutableListOf<Reservation>()
    private lateinit var adapter: ReservationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_reservations)
        
        db = FirebaseFirestore.getInstance()
        rvReservations = findViewById(R.id.rvReservations)
        progressBar    = findViewById(R.id.progressBar)
        tvEmpty        = findViewById(R.id.tvEmpty)
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        adapter = ReservationAdapter(reservations, 
            onApprove = { res -> approveReservation(res) },
            onCancel  = { res -> cancelReservation(res) }
        )
        rvReservations.layoutManager = LinearLayoutManager(this)
        rvReservations.adapter = adapter

        loadReservations()
    }

    private fun loadReservations() {
        progressBar.visibility = View.VISIBLE
        db.collection("reservations")
            .whereEqualTo("status", "pending")
            .addSnapshotListener { docs, _ ->
                progressBar.visibility = View.GONE
                reservations.clear()
                docs?.let {
                    for (doc in it) {
                        reservations.add(Reservation(
                            id          = doc.id,
                            uid         = doc.getString("uid") ?: "",
                            studentName = doc.getString("studentName") ?: "Unknown",
                            bookId      = doc.getString("bookId") ?: "",
                            bookTitle   = doc.getString("bookTitle") ?: "Unknown Book",
                            reserveDate  = doc.getLong("reserveDate") ?: 0,
                            status      = doc.getString("status") ?: "pending"
                        ))
                    }
                }
                tvEmpty.visibility = if (reservations.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            }
    }

    private fun approveReservation(res: Reservation) {
        AlertDialog.Builder(this)
            .setTitle("Approve Reservation")
            .setMessage("The book \"${res.bookTitle}\" is now available. Approve this for ${res.studentName}?")
            .setPositiveButton("Approve & Notify") { _, _ ->
                // Mark reservation as approved
                db.collection("reservations").document(res.id).update("status", "approved")
                    .addOnSuccessListener {
                        // SEND NOTIFICATION TO STUDENT via Firestore "notifications" collection
                        val notification = hashMapOf(
                            "uid"       to res.uid,
                            "title"     to "Book Available! 📚",
                            "message"   to "Good news! The book \"${res.bookTitle}\" you reserved is now available.",
                            "timestamp" to System.currentTimeMillis(),
                            "read"      to false
                        )
                        db.collection("notifications").add(notification)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Reservation approved! Notification sent to ${res.studentName}.", Toast.LENGTH_SHORT).show()
                            }
                    }
            }
            .setNegativeButton("Back", null)
            .show()
    }

    private fun cancelReservation(res: Reservation) {
        AlertDialog.Builder(this)
            .setTitle("Cancel Reservation")
            .setMessage("Are you sure you want to cancel this reservation for \"${res.bookTitle}\"?")
            .setPositiveButton("Yes, Cancel") { _, _ ->
                db.collection("reservations").document(res.id).delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Reservation cancelled.", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("No", null)
            .show()
    }
}

// ─── Adapter for Reservations ─────────────────────────────────────────────
class ReservationAdapter(
    private val list: List<Reservation>,
    private val onApprove: (Reservation) -> Unit,
    private val onCancel: (Reservation) -> Unit
) : RecyclerView.Adapter<ReservationAdapter.ViewHolder>() {

    private val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName   : TextView = view.findViewById(R.id.tvStudentName)
        val tvBook   : TextView = view.findViewById(R.id.tvBookTitle)
        val tvDate   : TextView = view.findViewById(R.id.tvReserveDate)
        val btnCancel: Button   = view.findViewById(R.id.btnCancel)
        val btnApprove: Button  = view.findViewById(R.id.btnApprove)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_reservation, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val res = list[position]
        holder.tvName.text = res.studentName
        holder.tvBook.text = res.bookTitle
        holder.tvDate.text = "Reserved on: ${sdf.format(Date(res.reserveDate))}"
        
        holder.btnApprove.setOnClickListener { onApprove(res) }
        holder.btnCancel.setOnClickListener  { onCancel(res) }
    }

    override fun getItemCount() = list.size
}

// ─── Reports ──────────────────────────────────────────────────────────────
class ReportsActivity : AppCompatActivity() {
    private lateinit var db: FirebaseFirestore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reports)
        db = FirebaseFirestore.getInstance()
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        loadReports()
    }
    private fun loadReports() {
        val tvReport = findViewById<TextView>(R.id.tvReport)
        var report = "📊 LIBRARY REPORT\n" + "─".repeat(30) + "\n\n"

        db.collection("books").get().addOnSuccessListener { books ->
            report += "📚 Total Books: ${books.size()}\n"
            val totalStock = books.sumOf { it.getLong("stock")?.toInt() ?: 0 }
            report += "📦 Total Stock: $totalStock copies\n\n"

            db.collection("borrows").get().addOnSuccessListener { borrows ->
                val active   = borrows.count { it.getString("status") == "borrowed" }
                val returned = borrows.count { it.getString("status") == "returned" }
                val overdue  = borrows.count { it.getString("status") == "overdue" }
                report += "📖 Active Borrows: $active\n"
                report += "✅ Returned: $returned\n"
                report += "⚠️ Overdue: $overdue\n\n"

                db.collection("users").whereEqualTo("role", "user").get()
                    .addOnSuccessListener { users ->
                        report += "👥 Registered Students: ${users.size()}\n"
                        tvReport.text = report
                    }
            }
        }
    }
}