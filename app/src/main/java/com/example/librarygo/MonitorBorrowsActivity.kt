package com.example.librarygo

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

data class AdminBorrowRecord(
    val id: String = "",
    val uid: String = "",
    val studentName: String = "",
    val bookTitle: String = "",
    val borrowDate: Long = 0,
    val dueDate: Long = 0,
    val status: String = "borrowed"
)

class MonitorBorrowsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var rvBorrows: RecyclerView
    private lateinit var btnBack: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var spinnerFilter: Spinner

    private val records = mutableListOf<AdminBorrowRecord>()
    private lateinit var adapter: BorrowMonitorAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_monitor_borrows)

        db          = FirebaseFirestore.getInstance()
        rvBorrows   = findViewById(R.id.rvBorrows)
        btnBack     = findViewById(R.id.btnBack)
        progressBar = findViewById(R.id.progressBar)
        tvEmpty     = findViewById(R.id.tvEmpty)
        spinnerFilter = findViewById(R.id.spinnerFilter)

        adapter = BorrowMonitorAdapter(records)
        rvBorrows.layoutManager = LinearLayoutManager(this)
        rvBorrows.adapter = adapter

        btnBack.setOnClickListener { finish() }

        val filters = arrayOf("All", "Borrowed", "Returned", "Overdue")
        
        // Use custom layout for white text in spinner
        val spinnerAdapter = ArrayAdapter(this, R.layout.spinner_item_white, filters)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFilter.adapter = spinnerAdapter
        
        // Check if intent has a filter status (from dashboard)
        val initialFilter = intent.getStringExtra("FILTER_STATUS")
        if (initialFilter != null) {
            val index = filters.indexOfFirst { it.equals(initialFilter, ignoreCase = true) }
            if (index != -1) {
                spinnerFilter.setSelection(index)
            }
        }

        spinnerFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                loadBorrows(filters[pos].lowercase().let { if (it == "all") null else it })
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // loadBorrows is called by spinner listener on initialization
    }

    private fun loadBorrows(statusFilter: String?) {
        progressBar.visibility = View.VISIBLE
        val query = if (statusFilter != null)
            db.collection("borrows").whereEqualTo("status", statusFilter)
        else
            db.collection("borrows")

        query.get().addOnSuccessListener { docs ->
            progressBar.visibility = View.GONE
            records.clear()
            for (doc in docs) {
                records.add(AdminBorrowRecord(
                    id          = doc.id,
                    uid         = doc.getString("uid") ?: "",
                    studentName = doc.getString("studentName") ?: "Unknown",
                    bookTitle   = doc.getString("bookTitle") ?: "Unknown",
                    borrowDate  = doc.getLong("borrowDate") ?: 0,
                    dueDate     = doc.getLong("dueDate") ?: 0,
                    status      = doc.getString("status") ?: "borrowed"
                ))
            }
            tvEmpty.visibility = if (records.isEmpty()) View.VISIBLE else View.GONE
            adapter.notifyDataSetChanged()
        }
    }
}

class BorrowMonitorAdapter(
    private val records: List<AdminBorrowRecord>
) : RecyclerView.Adapter<BorrowMonitorAdapter.ViewHolder>() {

    private val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvStudent  : TextView = view.findViewById(R.id.tvStudent)
        val tvBook     : TextView = view.findViewById(R.id.tvBook)
        val tvDueDate  : TextView = view.findViewById(R.id.tvDueDate)
        val tvStatus   : TextView = view.findViewById(R.id.tvStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_borrow_monitor, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val r = records[position]
        holder.tvStudent.text = r.studentName
        holder.tvBook.text    = r.bookTitle
        holder.tvDueDate.text = "Due: ${sdf.format(Date(r.dueDate))}"
        when (r.status) {
            "returned" -> { holder.tvStatus.text = "✅ Returned"; holder.tvStatus.setTextColor(0xFF2E7D32.toInt()) }
            "overdue"  -> { holder.tvStatus.text = "⚠️ Overdue";  holder.tvStatus.setTextColor(0xFFC62828.toInt()) }
            else       -> { holder.tvStatus.text = "📖 Borrowed"; holder.tvStatus.setTextColor(0xFFC8955C.toInt()) }
        }
    }

    override fun getItemCount() = records.size
}