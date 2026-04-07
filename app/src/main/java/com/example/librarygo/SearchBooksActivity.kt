package com.example.librarygo

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore

data class Book(
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val category: String = "",
    val available: Boolean = true,
    val stock: Int = 0,
    val imageUrl: String = ""
)

class SearchBooksActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var etSearch: EditText
    private lateinit var rvBooks: RecyclerView
    private lateinit var tvNoResults: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBack: ImageView

    private val allBooks = mutableListOf<Book>()
    private val filteredBooks = mutableListOf<Book>()
    private lateinit var adapter: BookAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_books)

        db          = FirebaseFirestore.getInstance()
        etSearch    = findViewById(R.id.etSearch)
        rvBooks     = findViewById(R.id.rvBooks)
        tvNoResults = findViewById(R.id.tvNoResults)
        progressBar = findViewById(R.id.progressBar)
        btnBack     = findViewById(R.id.btnBack)

        adapter = BookAdapter(filteredBooks)
        rvBooks.layoutManager = LinearLayoutManager(this)
        rvBooks.adapter = adapter

        btnBack.setOnClickListener { finish() }

        loadBooks()

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filterBooks(s.toString()) }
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
                    allBooks.add(
                        Book(
                            id        = doc.id,
                            title     = doc.getString("title") ?: "",
                            author    = doc.getString("author") ?: "",
                            category  = doc.getString("category") ?: "",
                            available = doc.getBoolean("available") ?: true,
                            stock     = doc.getLong("stock")?.toInt() ?: 0,
                            imageUrl  = doc.getString("imageUrl") ?: ""
                        )
                    )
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
        if (query.isEmpty()) {
            filteredBooks.addAll(allBooks)
        } else {
            filteredBooks.addAll(allBooks.filter {
                it.title.contains(query, ignoreCase = true) ||
                        it.author.contains(query, ignoreCase = true) ||
                        it.category.contains(query, ignoreCase = true)
            })
        }
        tvNoResults.visibility = if (filteredBooks.isEmpty()) View.VISIBLE else View.GONE
        adapter.notifyDataSetChanged()
    }
}

class BookAdapter(private val books: List<Book>) :
    RecyclerView.Adapter<BookAdapter.BookViewHolder>() {

    inner class BookViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivBook     : ImageView   = view.findViewById(R.id.ivBook)
        val tvTitle    : TextView    = view.findViewById(R.id.tvTitle)
        val tvAuthor   : TextView    = view.findViewById(R.id.tvAuthor)
        val tvCategory : TextView    = view.findViewById(R.id.tvCategory)
        val tvStatus   : TextView    = view.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_book, parent, false)
        return BookViewHolder(view)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = books[position]
        holder.tvTitle.text    = book.title
        holder.tvAuthor.text   = "by ${book.author}"
        holder.tvCategory.text = book.category
        
        if (book.imageUrl.isNotEmpty()) {
            Glide.with(holder.itemView.context)
                .load(book.imageUrl)
                .placeholder(R.drawable.logo)
                .into(holder.ivBook)
        } else {
            holder.ivBook.setImageResource(R.drawable.logo)
        }

        if (book.available && book.stock > 0) {
            holder.tvStatus.text              = "Available (${book.stock})"
            holder.tvStatus.setTextColor(0xFF2E7D32.toInt())
        } else {
            holder.tvStatus.text              = "Not Available"
            holder.tvStatus.setTextColor(0xFFC62828.toInt())
        }
    }

    override fun getItemCount() = books.size
}