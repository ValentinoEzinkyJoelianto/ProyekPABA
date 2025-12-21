package com.example.proyekpaba

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class DetailEventActivity : AppCompatActivity() {
    private lateinit var event: Event
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var eventId: String = ""
    private var isRegistered = false

    private lateinit var btnAction: Button
    private lateinit var btnEditEvent: Button
    private lateinit var tvKapasitas: TextView
    private lateinit var tvLabelPeserta: TextView
    private lateinit var rvParticipants: RecyclerView
    private val participantList = ArrayList<String>()
    private lateinit var participantAdapter: SimpleParticipantAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_event)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        val tempEvent = intent.getParcelableExtra<Event>("extra_event")
        if (tempEvent == null) {
            finish()
            return
        }
        event = tempEvent
        eventId = event.id

        val ivPoster = findViewById<ImageView>(R.id.ivDetailPoster)
        val tvJudul = findViewById<TextView>(R.id.tvDetailJudul)
        val tvInfo = findViewById<TextView>(R.id.tvDetailInfo)
        val tvDesc = findViewById<TextView>(R.id.tvDetailDesc)
        tvKapasitas = findViewById(R.id.tvDetailKapasitas)
        btnAction = findViewById(R.id.btnAction)
        btnEditEvent = findViewById(R.id.btnEditEvent)
        tvLabelPeserta = findViewById<TextView>(R.id.tvLabelPeserta)
        rvParticipants = findViewById(R.id.rvParticipantsDetail)

        participantAdapter = SimpleParticipantAdapter(participantList)
        rvParticipants.layoutManager = LinearLayoutManager(this)
        rvParticipants.adapter = participantAdapter

        tvJudul.text = event.judul
        tvInfo.text = "${event.kategori} • ${event.lokasi}"
        tvDesc.text = event.deskripsi

        if (event.posterBase64.isNotEmpty()) {
            val decoded = Base64.decode(event.posterBase64, Base64.DEFAULT)
            ivPoster.setImageBitmap(BitmapFactory.decodeByteArray(decoded, 0, decoded.size))
        }

        val currentUserEmail = auth.currentUser?.email
        val currentTime = System.currentTimeMillis() - 86400000
        val isEventFinished = event.dateTimestamp < currentTime

        if (currentUserEmail != null && currentUserEmail == event.uploaderEmail) {
            btnEditEvent.visibility = View.VISIBLE
            btnAction.visibility = View.GONE
            tvLabelPeserta.visibility = View.VISIBLE
            rvParticipants.visibility = View.VISIBLE

            btnEditEvent.setOnClickListener {
                val intent = Intent(this, FormEventActivity::class.java)
                intent.putExtra("extra_event", event)
                intent.putExtra("is_edit_mode", true)
                startActivity(intent)
            }

            loadAttendees(event.id)
        } else {
            btnEditEvent.visibility = View.GONE
            btnAction.visibility = View.VISIBLE
            tvLabelPeserta.visibility = View.GONE
            rvParticipants.visibility = View.GONE

            if (isEventFinished) {
                btnAction.isEnabled = false
                btnAction.text = "Event Telah Selesai"
                btnAction.backgroundTintList = ColorStateList.valueOf(Color.GRAY)
            } else {
                btnAction.isEnabled = true
                checkRegistrationStatus()
                btnAction.setOnClickListener {
                    if (isRegistered) cancelRegistration() else registerEvent()
                }
            }
        }
        refreshEventData()
    }

    private fun updateCapacityUI(current: Int, max: Int) {
        tvKapasitas.text = "Terisi: $current / $max Peserta"
    }

    private fun checkRegistrationStatus() {
        val userId = auth.currentUser?.uid ?: return
        db.collection("events").document(eventId).collection("attendees").document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    isRegistered = true
                    btnAction.text = "Batal Daftar"
                    btnAction.backgroundTintList = ColorStateList.valueOf(Color.RED)
                } else {
                    isRegistered = false
                    btnAction.text = "Daftar Event"
                    btnAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#008577"))
                }
            }
    }

    private fun registerEvent() {
        val userId = auth.currentUser?.uid ?: return
        val userEmail = auth.currentUser?.email ?: ""
        val eventRef = db.collection("events").document(eventId)
        val attendeeRef = eventRef.collection("attendees").document(userId)

        db.runTransaction { transaction ->
            val eventSnapshot = transaction.get(eventRef)
            val attendeeSnapshot = transaction.get(attendeeRef)

            val capacity = eventSnapshot.getLong("capacity") ?: 0
            val currentRegistered = eventSnapshot.getLong("registeredCount") ?: 0

            if (attendeeSnapshot.exists()) throw Exception("Anda sudah terdaftar!")
            if (currentRegistered >= capacity) throw Exception("Event Penuh!")

            transaction.update(eventRef, "registeredCount", currentRegistered + 1)

            val attendeeData = hashMapOf(
                "email" to userEmail,
                "joinedAt" to com.google.firebase.Timestamp.now()
            )
            transaction.set(attendeeRef, attendeeData)
        }.addOnSuccessListener {
            Toast.makeText(this, "Berhasil Mendaftar!", Toast.LENGTH_SHORT).show()
            checkRegistrationStatus()
            refreshEventData()
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cancelRegistration() {
        val userId = auth.currentUser?.uid ?: return
        val eventRef = db.collection("events").document(eventId)
        val attendeeRef = eventRef.collection("attendees").document(userId)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(eventRef)
            val currentRegistered = snapshot.getLong("registeredCount") ?: 0

            if (currentRegistered > 0) {
                transaction.update(eventRef, "registeredCount", currentRegistered - 1)
            }
            transaction.delete(attendeeRef)
        }.addOnSuccessListener {
            Toast.makeText(this, "Pendaftaran Dibatalkan", Toast.LENGTH_SHORT).show()
            checkRegistrationStatus()
            refreshEventData()
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshEventData() {
        val eventRef = db.collection("events").document(eventId)
        eventRef.get().addOnSuccessListener { eventDoc ->
            if (eventDoc.exists()) {
                val max = eventDoc.getLong("capacity")?.toInt() ?: 0
                eventRef.collection("attendees").get()
                    .addOnSuccessListener { attendeesSnapshot ->
                        val realCount = attendeesSnapshot.size()
                        updateCapacityUI(realCount, max)

                        val savedCount = eventDoc.getLong("registeredCount")?.toInt() ?: 0
                        if (savedCount != realCount) {
                            eventRef.update("registeredCount", realCount)
                        }
                    }
            }
        }
    }

    private fun loadAttendees(eventId: String) {
        db.collection("events").document(eventId).collection("attendees")
            .get()
            .addOnSuccessListener { documents ->
                participantList.clear()
                for (doc in documents) {
                    participantList.add(doc.getString("email") ?: "")
                }
                participantAdapter.notifyDataSetChanged()
            }
    }
}