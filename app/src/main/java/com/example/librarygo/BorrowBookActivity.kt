package com.example.librarygo

import android.os.Bundle
import android.view.View
import android.view.LayoutInflater
import android.view.ViewGroup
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

class BorrowBookActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var etSearch: EditText
    private lateinit var rvBooks: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvNoResults: TextView
    private lateinit var btnBack: ImageView

    private val allBooks = mutableListOf<Book>()
    private val filteredBooks = mutableListOf<Book>()
    private lateinit var adapter: BorrowBookAdapter

    private var studentName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_borrow_book)

        db   = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        etSearch    = findViewById(R.id.etSearch)
        rvBooks     = findViewById(R.id.rvBooks)
        progressBar = findViewById(R.id.progressBar)
        tvNoResults = findViewById(R.id.tvNoResults)
        btnBack     = findViewById(R.id.btnBack)

        btnBack.setOnClickListener { finish() }

        // Load student name first, then books
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            studentName = doc.getString("name") ?: "Unknown"
        }

        adapter = BorrowBookAdapter(filteredBooks,
            onBorrow  = { book -> showBorrowDialog(book) },
            onReserve = { book -> showReserveDialog(book) }
        )
        rvBooks.layoutManager = LinearLayoutManager(this)
        rvBooks.adapter = adapter

        loadBooks()

        etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { filterBooks(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun loadBooks() {
        progressBar.visibility = View.VISIBLE
        db.collection("books").get()
            .addOnSuccessListener { docs ->
                progressBar.visibility = View.GONE
                allBooks.clear()
                for (doc in docs) {
                    allBooks.add(Book(
                        id       = doc.id,
                        title    = doc.getString("title") ?: "",
                        author   = doc.getString("author") ?: "",
                        category = doc.getString("category") ?: "",
                        available = doc.getBoolean("available") ?: true,
                        stock    = doc.getLong("stock")?.toInt() ?: 0,
                        imageUrl = doc.getString("imageUrl") ?: ""
                    ))
                }
                filterBooks("")
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load books", Toast.LENGTH_SHORT).show()
            }
    }

    private fun filterBooks(query: String) {
        filteredBooks.clear()
        filteredBooks.addAll(
            if (query.isEmpty()) allBooks
            else allBooks.filter {
                it.title.contains(query, ignoreCase = true) ||
                        it.author.contains(query, ignoreCase = true) ||
                        it.category.contains(query, ignoreCase = true)
            }
        )
        tvNoResults.visibility = if (filteredBooks.isEmpty()) View.VISIBLE else View.GONE
        adapter.notifyDataSetChanged()
    }

    private fun showBorrowDialog(book: Book) {
        if (book.stock <= 0) {
            Toast.makeText(this, "No stock available. You can reserve it instead!", Toast.LENGTH_LONG).show()
            return
        }

        val dueDate = System.currentTimeMillis() + (14L * 24 * 60 * 60 * 1000) // 14 days
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        AlertDialog.Builder(this)
            .setTitle("Borrow Book")
            .setMessage(
                "📚 ${book.title}\n\n" +
                        "By: ${book.author}\n" +
                        "Due date: ${sdf.format(Date(dueDate))}\n\n" +
                        "You will earn +10 points for borrowing!\n" +
                        "Return on time to earn +15 points."
            )
            .setPositiveButton("Confirm Borrow") { _, _ -> processBorrow(book, dueDate) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun processBorrow(book: Book, dueDate: Long) {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE

        // Check student hasn't already borrowed this book
        db.collection("borrows")
            .whereEqualTo("uid", uid)
            .whereEqualTo("bookId", book.id)
            .whereEqualTo("status", "borrowed")
            .get()
            .addOnSuccessListener { existing ->
                if (!existing.isEmpty) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this, "You already have this book borrowed!", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val borrowData = hashMapOf(
                    "uid"          to uid,
                    "studentName"  to studentName,
                    "bookId"       to book.id,
                    "bookTitle"    to book.title,
                    "imageUrl"     to book.imageUrl,
                    "borrowDate"   to System.currentTimeMillis(),
                    "dueDate"      to dueDate,
                    "returnDate"   to null,
                    "status"       to "borrowed"
                )

                db.collection("borrows").add(borrowData)
                    .addOnSuccessListener {
                        // Reduce stock
                        val newStock = (book.stock - 1).coerceAtLeast(0)
                        db.collection("books").document(book.id)
                            .update(mapOf("stock" to newStock, "available" to (newStock > 0)))

                        // Award +10 points for borrowing
                        db.collection("users").document(uid).get()
                            .addOnSuccessListener { userDoc ->
                                val current = userDoc.getLong("points") ?: 0
                                db.collection("users").document(uid)
                                    .update("points", current + 10)
                            }

                        progressBar.visibility = View.GONE
                        Toast.makeText(this, "🎉 Borrowed successfully! +10 points earned!", Toast.LENGTH_LONG).show()
                        loadBooks()
                    }
                    .addOnFailureListener {
                        progressBar.visibility = View.GONE
                        Toast.makeText(this, "Failed to borrow. Try again.", Toast.LENGTH_SHORT).show()
                    }
            }
    }

    private fun showReserveDialog(book: Book) {
        AlertDialog.Builder(this)
            .setTitle("Reserve Book")
            .setMessage(
                "📚 ${book.title}\n\n" +
                        "This book is currently unavailable.\n" +
                        "Do you want to reserve it?\n\n" +
                        "You will be notified when it becomes available."
            )
            .setPositiveButton("Confirm Reserve") { _, _ -> processReserve(book) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun processReserve(book: Book) {
        val uid = auth.currentUser?.uid ?: return

        // Check not already reserved
        db.collection("reservations")
            .whereEqualTo("uid", uid)
            .whereEqualTo("bookId", book.id)
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener { existing ->
                if (!existing.isEmpty) {
                    Toast.makeText(this, "You already reserved this book!", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val reserveData = hashMapOf(
                    "uid"         to uid,
                    "studentName" to studentName,
                    "bookId"      to book.id,
                    "bookTitle"   to book.title,
                    "reserveDate" to System.currentTimeMillis(),
                    "status"      to "pending"
                )
                db.collection("reservations").add(reserveData)
                    .addOnSuccessListener { ref ->
                        // Notify Admin
                        val adminNotif = hashMapOf(
                            "uid"           to "admin", // Special target for admin
                            "title"         to "New Reservation! 🔖",
                            "message"       to "$studentName reserved \"${book.title}\".",
                            "timestamp"     to System.currentTimeMillis(),
                            "read"          to false,
                            "type"          to "reservation",
                            "reservationId" to ref.id,
                            "studentUid"    to uid,
                            "bookTitle"     to book.title,
                            "studentName"   to studentName
                        )
                        db.collection("notifications").add(adminNotif)
                        
                        Toast.makeText(this, "📌 Reserved successfully! Admin will notify you.", Toast.LENGTH_LONG).show()
                    }
            }
    }
}

class BorrowBookAdapter(
    private val books: List<Book>,
    private val onBorrow: (Book) -> Unit,
    private val onReserve: (Book) -> Unit
) : RecyclerView.Adapter<BorrowBookAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivBook     : ImageView = view.findViewById(R.id.ivBookBorrow)
        val tvTitle    : TextView = view.findViewById(R.id.tvTitle)
        val tvAuthor   : TextView = view.findViewById(R.id.tvAuthor)
        val tvCategory : TextView = view.findViewById(R.id.tvCategory)
        val tvStock    : TextView = view.findViewById(R.id.tvStock)
        val btnBorrow  : Button   = view.findViewById(R.id.btnBorrow)
        val btnReserve : Button   = view.findViewById(R.id.btnReserve)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_borrow_book, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val book = books[position]
        holder.tvTitle.text    = book.title
        holder.tvAuthor.text   = "by ${book.author}"
        holder.tvCategory.text = book.category
        holder.tvStock.text    = if (book.stock > 0) "✅ Available (${book.stock})" else "❌ Not Available"
        holder.tvStock.setTextColor(if (book.stock > 0) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())

        if (book.imageUrl.isNotEmpty()) {
            Glide.with(holder.itemView.context)
                .load(book.imageUrl)
                .placeholder(R.drawable.logo)
                .into(holder.ivBook)
        } else {
            holder.ivBook.setImageResource(R.drawable.logo)
        }

        if (book.stock > 0) {
            holder.btnBorrow.visibility  = View.VISIBLE
            holder.btnReserve.visibility = View.GONE
        } else {
            holder.btnBorrow.visibility  = View.GONE
            holder.btnReserve.visibility = View.VISIBLE
        }

        holder.btnBorrow.setOnClickListener  { onBorrow(book) }
        holder.btnReserve.setOnClickListener { onReserve(book) }
    }

    override fun getItemCount() = books.size
}
