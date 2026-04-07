package com.example.librarygo

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RewardsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var tvPoints: TextView
    private lateinit var tvLevel: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBack: ImageView
    private lateinit var btnRedeemComic: Button
    private lateinit var btnRedeemPencil: Button
    private lateinit var btnRedeemChampion: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rewards)

        db   = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        tvPoints        = findViewById(R.id.tvPoints)
        tvLevel         = findViewById(R.id.tvLevel)
        progressBar     = findViewById(R.id.progressBar)
        btnBack         = findViewById(R.id.btnBack)
        btnRedeemComic    = findViewById(R.id.btnRedeemComic)
        btnRedeemPencil   = findViewById(R.id.btnRedeemPencil)
        btnRedeemChampion = findViewById(R.id.btnRedeemChampion)

        btnBack.setOnClickListener { finish() }

        loadPoints()

        btnRedeemComic.setOnClickListener    { redeemReward("Comic Book", 50) }
        btnRedeemPencil.setOnClickListener   { redeemReward("Pencil Case", 80) }
        btnRedeemChampion.setOnClickListener { redeemReward("Reading Champion Title", 150) }
    }

    private fun loadPoints() {
        val uid = auth.currentUser?.uid ?: return
        progressBar.visibility = View.VISIBLE
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                progressBar.visibility = View.GONE
                val points = doc.getLong("points") ?: 0
                tvPoints.text = "$points Points"
                tvLevel.text = when {
                    points >= 150 -> "🏆 Reading Champion"
                    points >= 80  -> "⭐ Bookworm"
                    points >= 50  -> "📚 Avid Reader"
                    else          -> "🌱 Beginner"
                }
            }
    }

    private fun redeemReward(rewardName: String, cost: Int) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val currentPoints = doc.getLong("points") ?: 0
                if (currentPoints >= cost) {
                    db.collection("users").document(uid)
                        .update("points", currentPoints - cost)
                        .addOnSuccessListener {
                            tvPoints.text = "${currentPoints - cost} Points"
                            Toast.makeText(this, "🎉 $rewardName redeemed!", Toast.LENGTH_LONG).show()
                        }
                } else {
                    Toast.makeText(this, "Not enough points! Need $cost pts.", Toast.LENGTH_SHORT).show()
                }
            }
    }
}