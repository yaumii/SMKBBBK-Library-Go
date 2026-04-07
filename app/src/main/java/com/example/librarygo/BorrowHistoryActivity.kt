package com.example.librarygo

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

data class BorrowRecord(
    val id: String = "",
    val bookTitle: String = "",
    val borrowDate: Long = 0,
    val dueDate: Long = 0,
    val returnDate: Long? = null,
    val status: String = "borrowed",
    var imageUrl: String = "",
    val rated: Boolean = false
)

class BorrowHistoryActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var rvHistory: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var btnBack: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_borrow_history)

        db          = FirebaseFirestore.getInstance()
        auth        = FirebaseAuth.getInstance()
        rvHistory   = findViewById(R.id.rvHistory)
        progressBar = findViewById(R.id.progressBar)
        tvEmpty     = findViewById(R.id.tvEmpty)
        btnBack     = findViewById(R.id.btnBack)

        rvHistory.layoutManager = LinearLayoutManager(this)
        btnBack.setOnClickListener { finish() }

        loadHistory()
    }

    private fun loadHistory() {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        db.collection("borrows")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { docs, _ ->
                if (docs == null) {
                    progressBar.visibility = View.GONE
                    return@addSnapshotListener
                }
                
                val records = docs.map { doc ->
                    BorrowRecord(
                        id         = doc.id,
                        bookTitle  = doc.getString("bookTitle") ?: "Unknown Book",
                        borrowDate = doc.getLong("borrowDate") ?: 0,
                        dueDate    = doc.getLong("dueDate") ?: 0,
                        returnDate = doc.getLong("returnDate"),
                        status     = doc.getString("status") ?: "borrowed",
                        imageUrl   = doc.getString("imageUrl") ?: "",
                        rated      = doc.getBoolean("rated") ?: false
                    )
                }.sortedByDescending { it.borrowDate }

                if (records.isEmpty()) {
                    progressBar.visibility = View.GONE
                    tvEmpty.visibility = View.VISIBLE
                    rvHistory.adapter = null
                } else {
                    tvEmpty.visibility = View.GONE
                    // For records with missing images, try to fetch them from the books collection
                    fetchMissingImages(records)
                }
            }
    }

    private fun fetchMissingImages(records: List<BorrowRecord>) {
        var count = 0
        if (records.isEmpty()) {
            progressBar.visibility = View.GONE
            return
        }

        records.forEach { record ->
            if (record.imageUrl.isEmpty()) {
                db.collection("books").whereEqualTo("title", record.bookTitle).get()
                    .addOnSuccessListener { bookDocs ->
                        if (!bookDocs.isEmpty) {
                            record.imageUrl = bookDocs.documents[0].getString("imageUrl") ?: ""
                        }
                        count++
                        if (count == records.size) finalizeList(records)
                    }
                    .addOnFailureListener {
                        count++
                        if (count == records.size) finalizeList(records)
                    }
            } else {
                count++
                if (count == records.size) finalizeList(records)
            }
        }
    }

    private fun finalizeList(records: List<BorrowRecord>) {
        progressBar.visibility = View.GONE
        rvHistory.adapter = HistoryAdapter(records, 
            onReturnClick = { record -> confirmReturn(record) },
            onRateClick = { record -> showRateDialog(record) }
        )
    }

    private fun showRateDialog(record: BorrowRecord) {
        val ratingBar = RatingBar(this).apply {
            numStars = 5
            stepSize = 1.0f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { 
                gravity = Gravity.CENTER
                topMargin = 20
                bottomMargin = 20
            }
        }
        
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
            addView(ratingBar)
        }

        AlertDialog.Builder(this)
            .setTitle("Rate \"${record.bookTitle}\"")
            .setMessage("How would you rate this book? You will earn +5 points!")
            .setView(container)
            .setPositiveButton("Submit") { _, _ ->
                awardRatePoints(record)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun awardRatePoints(record: BorrowRecord) {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        db.collection("borrows").document(record.id).update("rated", true)
            .addOnSuccessListener {
                db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                    val current = doc.getLong("points") ?: 0
                    db.collection("users").document(uid).update("points", current + 5)
                        .addOnSuccessListener {
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "⭐ Rating submitted! +5 points earned!", Toast.LENGTH_SHORT).show()
                        }
                }
            }
    }

    private fun confirmReturn(record: BorrowRecord) {
        AlertDialog.Builder(this)
            .setTitle("Return Book")
            .setMessage("Do you want to return \"${record.bookTitle}\"?\n\nYou will earn points for returning on time!")
            .setPositiveButton("Return Now") { _, _ -> processReturn(record) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun processReturn(record: BorrowRecord) {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        val now = System.currentTimeMillis()
        val isOnTime = now <= record.dueDate

        db.collection("borrows").document(record.id)
            .update(mapOf(
                "status" to "returned",
                "returnDate" to now
            ))
            .addOnSuccessListener {
                db.collection("books").whereEqualTo("title", record.bookTitle).get()
                    .addOnSuccessListener { books ->
                        if (!books.isEmpty) {
                            val bookDoc = books.documents[0]
                            val currentStock = bookDoc.getLong("stock") ?: 0
                            db.collection("books").document(bookDoc.id)
                                .update(mapOf("stock" to currentStock + 1, "available" to true))
                        }
                    }

                val ptsToAward = if (isOnTime) 15L else 5L
                db.collection("users").document(uid).get()
                    .addOnSuccessListener { userDoc ->
                        val currentPoints = userDoc.getLong("points") ?: 0
                        db.collection("users").document(uid)
                            .update("points", currentPoints + ptsToAward)
                    }

                progressBar.visibility = View.GONE
                Toast.makeText(this, "✅ Book returned! +$ptsToAward points earned!", Toast.LENGTH_LONG).show()
            }
    }
}

class HistoryAdapter(
    private val records: List<BorrowRecord>,
    private val onReturnClick: (BorrowRecord) -> Unit,
    private val onRateClick: (BorrowRecord) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    private val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivBook       : ImageView = view.findViewById(R.id.ivBookHistory)
        val tvBookTitle  : TextView = view.findViewById(R.id.tvBookTitle)
        val tvBorrowDate : TextView = view.findViewById(R.id.tvBorrowDate)
        val tvDueDate    : TextView = view.findViewById(R.id.tvDueDate)
        val tvStatus     : TextView = view.findViewById(R.id.tvStatus)
        val btnReturn    : Button   = view.findViewById(R.id.btnReturn)
        val btnRate      : Button   = view.findViewById(R.id.btnRate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val record = records[position]
        holder.tvBookTitle.text  = record.bookTitle
        holder.tvBorrowDate.text = "Borrowed: ${sdf.format(Date(record.borrowDate))}"
        holder.tvDueDate.text    = "Due: ${sdf.format(Date(record.dueDate))}"

        if (record.imageUrl.isNotEmpty()) {
            Glide.with(holder.itemView.context)
                .load(record.imageUrl)
                .placeholder(R.drawable.logo)
                .into(holder.ivBook)
        } else {
            holder.ivBook.setImageResource(R.drawable.logo)
        }

        when (record.status) {
            "returned" -> {
                holder.tvStatus.text = "✅ Returned"
                holder.tvStatus.setTextColor(0xFF2E7D32.toInt())
                holder.btnReturn.visibility = View.GONE
                holder.btnRate.visibility = if (record.rated) View.GONE else View.VISIBLE
            }
            "overdue" -> {
                holder.tvStatus.text = "⚠️ Overdue"
                holder.tvStatus.setTextColor(0xFFC62828.toInt())
                holder.btnReturn.visibility = View.VISIBLE
                holder.btnRate.visibility = View.GONE
            }
            else -> {
                holder.tvStatus.text = "📖 Borrowed"
                holder.tvStatus.setTextColor(0xFFC8955C.toInt())
                holder.btnReturn.visibility = View.VISIBLE
                holder.btnRate.visibility = View.GONE
            }
        }

        holder.btnReturn.setOnClickListener { onReturnClick(record) }
        holder.btnRate.setOnClickListener { onRateClick(record) }
    }

    override fun getItemCount() = records.size
}