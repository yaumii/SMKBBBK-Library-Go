package com.example.librarygo

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

data class StudentManage(
    val uid: String = "",
    val name: String = "",
    val studentId: String = ""
)

class ManageStudentsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var rvStudents: RecyclerView
    private lateinit var btnBack: ImageView
    private lateinit var progressBar: ProgressBar

    private val students = mutableListOf<StudentManage>()
    private lateinit var adapter: StudentManageAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_students)

        db         = FirebaseFirestore.getInstance()
        rvStudents = findViewById(R.id.rvStudents)
        btnBack    = findViewById(R.id.btnBack)
        progressBar = findViewById(R.id.progressBar)

        adapter = StudentManageAdapter(students) { student -> confirmDeleteUser(student) }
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
                    students.add(StudentManage(
                        uid       = doc.id,
                        name      = doc.getString("name") ?: "Unknown",
                        studentId = doc.getString("studentId") ?: "-"
                    ))
                }
                students.sortBy { it.name }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load users", Toast.LENGTH_SHORT).show()
            }
    }

    private fun confirmDeleteUser(student: StudentManage) {
        AlertDialog.Builder(this)
            .setTitle("Delete User")
            .setMessage("Are you sure you want to permanently delete ${student.name} from the system?")
            .setPositiveButton("Delete") { _, _ -> deleteUser(student) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteUser(student: StudentManage) {
        progressBar.visibility = View.VISIBLE
        db.collection("users").document(student.uid).delete()
            .addOnSuccessListener {
                cleanupUserData(student.uid)
                progressBar.visibility = View.GONE
                Toast.makeText(this, "User deleted successfully", Toast.LENGTH_SHORT).show()
                loadStudents()
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                Toast.makeText(this, "Error deleting user", Toast.LENGTH_SHORT).show()
            }
    }

    private fun cleanupUserData(uid: String) {
        db.collection("borrows").whereEqualTo("uid", uid).get().addOnSuccessListener { docs ->
            for (doc in docs) { db.collection("borrows").document(doc.id).delete() }
        }
        db.collection("reservations").whereEqualTo("uid", uid).get().addOnSuccessListener { docs ->
            for (doc in docs) { db.collection("reservations").document(doc.id).delete() }
        }
        db.collection("notifications").whereEqualTo("uid", uid).get().addOnSuccessListener { docs ->
            for (doc in docs) { db.collection("notifications").document(doc.id).delete() }
        }
    }
}

class StudentManageAdapter(
    private val students: List<StudentManage>,
    private val onDelete: (StudentManage) -> Unit
) : RecyclerView.Adapter<StudentManageAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName     : TextView = view.findViewById(R.id.tvName)
        val tvStudentId: TextView = view.findViewById(R.id.tvStudentId)
        val btnDelete  : ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_student_manage, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val s = students[position]
        holder.tvName.text      = s.name
        holder.tvStudentId.text = s.studentId
        holder.btnDelete.setOnClickListener { onDelete(s) }
    }

    override fun getItemCount() = students.size
}
