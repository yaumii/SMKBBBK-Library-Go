package com.example.librarygo

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

data class StudentPoints(
    val uid: String = "",
    val name: String = "",
    val studentId: String = "",
    val points: Long = 0
)

class ManagePointsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var rvStudents: RecyclerView
    private lateinit var btnBack: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvTitle: TextView

    private val students = mutableListOf<StudentPoints>()
    private lateinit var adapter: PointsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_points)

        db         = FirebaseFirestore.getInstance()
        rvStudents = findViewById(R.id.rvStudents)
        btnBack    = findViewById(R.id.btnBack)
        progressBar = findViewById(R.id.progressBar)
        tvTitle    = findViewById(R.id.tvTitle)

        // Set title to Manage Points
        tvTitle.text = "Manage Rewards Points"

        adapter = PointsAdapter(students) { student, pts -> adjustPoints(student, pts) }
        rvStudents.layoutManager = LinearLayoutManager(this)
        rvStudents.adapter = adapter

        btnBack.setOnClickListener { finish() }
        loadStudents()
    }

    private fun loadStudents() {
        progressBar.visibility = View.VISIBLE
        db.collection("users").whereEqualTo("role", "user").get()
            .addOnSuccessListener { docs ->
                progressBar.visibility = View.GONE
                students.clear()
                for (doc in docs) {
                    students.add(StudentPoints(
                        uid       = doc.id,
                        name      = doc.getString("name") ?: "Unknown",
                        studentId = doc.getString("studentId") ?: "-",
                        points    = doc.getLong("points") ?: 0
                    ))
                }
                students.sortByDescending { it.points }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load users", Toast.LENGTH_SHORT).show()
            }
    }

    private fun adjustPoints(student: StudentPoints, addPts: Long) {
        val newPts = (student.points + addPts).coerceAtLeast(0)
        db.collection("users").document(student.uid)
            .update("points", newPts)
            .addOnSuccessListener {
                Toast.makeText(this, "${student.name}: ${newPts} pts", Toast.LENGTH_SHORT).show()
                loadStudents()
            }
    }
}

class PointsAdapter(
    private val students: List<StudentPoints>,
    private val onAdjust: (StudentPoints, Long) -> Unit
) : RecyclerView.Adapter<PointsAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName     : TextView = view.findViewById(R.id.tvName)
        val tvStudentId: TextView = view.findViewById(R.id.tvStudentId)
        val tvPoints   : TextView = view.findViewById(R.id.tvPoints)
        val btnAdd     : Button   = view.findViewById(R.id.btnAdd)
        val btnMinus   : Button   = view.findViewById(R.id.btnMinus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_student_points, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val s = students[position]
        holder.tvName.text      = s.name
        holder.tvStudentId.text = s.studentId
        holder.tvPoints.text    = "${s.points} pts"
        
        holder.btnAdd.setOnClickListener   { onAdjust(s, +10) }
        holder.btnMinus.setOnClickListener { onAdjust(s, -10) }
    }

    override fun getItemCount() = students.size
}
