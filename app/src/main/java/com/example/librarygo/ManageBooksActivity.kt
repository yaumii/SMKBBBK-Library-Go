package com.example.librarygo

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.firestore.FirebaseFirestore

class ManageBooksActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var rvBooks: RecyclerView
    private lateinit var fabAddBook: FloatingActionButton
    private lateinit var btnBack: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var tvBookCount: TextView

    private val books = mutableListOf<Book>()
    private lateinit var adapter: AdminBookAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_books)

        db          = FirebaseFirestore.getInstance()
        rvBooks     = findViewById(R.id.rvBooks)
        fabAddBook  = findViewById(R.id.btnAddBook)
        btnBack     = findViewById(R.id.btnBack)
        progressBar = findViewById(R.id.progressBar)
        tvEmpty     = findViewById(R.id.tvEmpty)
        tvBookCount = findViewById(R.id.tvBookCount)

        adapter = AdminBookAdapter(
            books,
            onEdit   = { book -> showAddEditDialog(book) },
            onDelete = { book -> confirmDelete(book) }
        )
        rvBooks.layoutManager = LinearLayoutManager(this)
        rvBooks.adapter = adapter

        btnBack.setOnClickListener { finish() }
        fabAddBook.setOnClickListener { showAddEditDialog(null) }

        loadBooks()
    }

    private fun loadBooks() {
        progressBar.visibility = View.VISIBLE
        tvEmpty.visibility     = View.GONE

        db.collection("books")
            .orderBy("title")
            .get()
            .addOnSuccessListener { docs ->
                progressBar.visibility = View.GONE
                books.clear()
                for (doc in docs) {
                    books.add(Book(
                        id        = doc.id,
                        title     = doc.getString("title") ?: "",
                        author    = doc.getString("author") ?: "",
                        category  = doc.getString("category") ?: "",
                        available = doc.getBoolean("available") ?: true,
                        stock     = doc.getLong("stock")?.toInt() ?: 0,
                        imageUrl  = doc.getString("imageUrl") ?: ""
                    ))
                }
                tvBookCount.text = "${books.size} book(s) in library"
                tvEmpty.visibility = if (books.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load books: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showAddEditDialog(book: Book?) {
        val isEditing = book != null
        val view      = LayoutInflater.from(this).inflate(R.layout.dialog_add_book, null)

        val etTitle    = view.findViewById<EditText>(R.id.etTitle)
        val etAuthor   = view.findViewById<EditText>(R.id.etAuthor)
        val etCategory = view.findViewById<EditText>(R.id.etCategory)
        val etImageUrl = view.findViewById<EditText>(R.id.etImageUrl)
        val etStock    = view.findViewById<EditText>(R.id.etStock)
        val spinnerCategory = view.findViewById<Spinner>(R.id.spinnerCategory)

        // Category dropdown
        val categories = arrayOf(
            "Select Category", "Fiction", "Non-Fiction", "Science",
            "History", "Mathematics", "Literature", "Reference",
            "Biography", "Comic", "Other"
        )
        spinnerCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)

        if (isEditing) {
            etTitle.setText(book!!.title)
            etAuthor.setText(book.author)
            etImageUrl.setText(book.imageUrl)
            etStock.setText(book.stock.toString())
            val catIndex = categories.indexOf(book.category).takeIf { it >= 0 } ?: 0
            spinnerCategory.setSelection(catIndex)
        }

        val dialog = AlertDialog.Builder(this)
            .setPositiveButton(if (isEditing) "Save Changes" else "Add Book", null)
            .setNegativeButton("Cancel", null)
            .setView(view)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title    = etTitle.text.toString().trim()
                val author   = etAuthor.text.toString().trim()
                val imageUrl = etImageUrl.text.toString().trim()
                val category = if (spinnerCategory.selectedItemPosition > 0)
                    categories[spinnerCategory.selectedItemPosition]
                else etCategory.text.toString().trim()
                val stockStr = etStock.text.toString().trim()
                val stock    = stockStr.toIntOrNull()

                // Validation
                when {
                    title.isEmpty()    -> { etTitle.error = "Book title is required"; return@setOnClickListener }
                    author.isEmpty()   -> { etAuthor.error = "Author is required"; return@setOnClickListener }
                    category.isEmpty() -> { Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                    stock == null      -> { etStock.error = "Enter a valid stock number"; return@setOnClickListener }
                    stock < 0          -> { etStock.error = "Stock cannot be negative"; return@setOnClickListener }
                }

                val data = hashMapOf(
                    "title"     to title,
                    "author"    to author,
                    "category"  to category,
                    "imageUrl"  to imageUrl,
                    "stock"     to stock!!,
                    "available" to (stock > 0)
                )

                progressBar.visibility = View.VISIBLE
                dialog.dismiss()

                if (!isEditing) {
                    db.collection("books").add(data)
                        .addOnSuccessListener {
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "✅ \"$title\" added successfully!", Toast.LENGTH_LONG).show()
                            loadBooks()
                        }
                        .addOnFailureListener { e ->
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    db.collection("books").document(book!!.id).update(data as Map<String, Any>)
                        .addOnSuccessListener {
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "✅ \"$title\" updated!", Toast.LENGTH_LONG).show()
                            loadBooks()
                        }
                        .addOnFailureListener { e ->
                            progressBar.visibility = View.GONE
                            Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            }
        }
        dialog.show()
    }

    private fun confirmDelete(book: Book) {
        AlertDialog.Builder(this)
            .setTitle("🗑️ Delete Book")
            .setMessage("Are you sure you want to delete\n\"${book.title}\"?\n\nThis cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                progressBar.visibility = View.VISIBLE
                db.collection("books").document(book.id).delete()
                    .addOnSuccessListener {
                        progressBar.visibility = View.GONE
                        Toast.makeText(this, "\"${book.title}\" deleted.", Toast.LENGTH_SHORT).show()
                        loadBooks()
                    }
                    .addOnFailureListener {
                        progressBar.visibility = View.GONE
                        Toast.makeText(this, "Failed to delete.", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

// ── Adapter ───────────────────────────────────────────────────────────────
class AdminBookAdapter(
    private val books: List<Book>,
    private val onEdit:   (Book) -> Unit,
    private val onDelete: (Book) -> Unit
) : RecyclerView.Adapter<AdminBookAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivBook     : ImageView = view.findViewById(R.id.ivBookAdmin)
        val tvTitle    : TextView = view.findViewById(R.id.tvTitle)
        val tvAuthor   : TextView = view.findViewById(R.id.tvAuthor)
        val tvCategory : TextView = view.findViewById(R.id.tvCategory)
        val tvStock    : TextView = view.findViewById(R.id.tvStock)
        val tvAvail    : TextView = view.findViewById(R.id.tvAvail)
        val btnEdit    : Button   = view.findViewById(R.id.btnEdit)
        val btnDelete  : Button   = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context)
            .inflate(R.layout.item_admin_book, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val book = books[position]
        holder.tvTitle.text    = book.title
        holder.tvAuthor.text   = "by ${book.author}"
        holder.tvCategory.text = book.category
        holder.tvStock.text    = "Stock: ${book.stock}"

        if (book.imageUrl.isNotEmpty()) {
            Glide.with(holder.itemView.context)
                .load(book.imageUrl)
                .placeholder(R.drawable.logo)
                .into(holder.ivBook)
        } else {
            holder.ivBook.setImageResource(R.drawable.logo)
        }

        if (book.stock > 0) {
            holder.tvAvail.text = "✅ Available"
            holder.tvAvail.setTextColor(0xFF2E7D32.toInt())
        } else {
            holder.tvAvail.text = "❌ Out of Stock"
            holder.tvAvail.setTextColor(0xFFC62828.toInt())
        }

        holder.btnEdit.setOnClickListener   { onEdit(book) }
        holder.btnDelete.setOnClickListener { onDelete(book) }
    }

    override fun getItemCount() = books.size
}