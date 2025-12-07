package com.example.proyekpaba

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class ParticipantListActivity : AppCompatActivity() {

    private val participantList = ArrayList<String>() // List string buat nampung email
    private lateinit var adapter: SimpleParticipantAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_participant_list)

        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        val rvParticipants = findViewById<RecyclerView>(R.id.rvParticipants)

        adapter = SimpleParticipantAdapter(participantList)
        rvParticipants.layoutManager = LinearLayoutManager(this)
        rvParticipants.adapter = adapter

        val event = intent.getParcelableExtra<Event>("extra_event")

        if (event != null) {
            tvTitle.text = "Peserta: ${event.judul}"
            loadAttendeesFromFirebase(event.id)
        }
    }

    private fun loadAttendeesFromFirebase(eventId: String) {
        val db = FirebaseFirestore.getInstance()

        db.collection("events").document(eventId).collection("attendees")
            .get()
            .addOnSuccessListener { documents ->
                participantList.clear()
                for (doc in documents) {
                    val email = doc.getString("email")
                    if (email != null) {
                        participantList.add(email)
                    }
                }
                adapter.notifyDataSetChanged()

                if (participantList.isEmpty()) {
                    Toast.makeText(this, "Belum ada peserta", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal memuat peserta", Toast.LENGTH_SHORT).show()
            }
    }
}