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

        // 1. Ambil Data dari Intent
        val tempEvent = intent.getParcelableExtra<Event>("extra_event")
        if (tempEvent != null) {
            event = tempEvent
            eventId = event.id
        } else {
            Toast.makeText(this, "Gagal memuat data event", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // 2. Inisialisasi View
        val ivPoster = findViewById<ImageView>(R.id.ivDetailPoster)
        val tvJudul = findViewById<TextView>(R.id.tvDetailJudul)
        val tvInfo = findViewById<TextView>(R.id.tvDetailInfo)
        val tvDesc = findViewById<TextView>(R.id.tvDetailDesc)
        tvKapasitas = findViewById(R.id.tvDetailKapasitas)
        btnAction = findViewById(R.id.btnAction)
        btnEditEvent = findViewById(R.id.btnEditEvent)
        tvLabelPeserta = findViewById<TextView>(R.id.tvLabelPeserta)
        rvParticipants = findViewById(R.id.rvParticipantsDetail)

        // 3. Inisialisasi Adapter (PENTING: Agar tidak crash saat notify)
        participantAdapter = SimpleParticipantAdapter(participantList)
        rvParticipants.layoutManager = LinearLayoutManager(this)
        rvParticipants.adapter = participantAdapter

        // 4. Set Konten Dasar
        tvJudul.text = event.judul
        tvInfo.text = "${event.kategori} • ${event.lokasi}"
        tvDesc.text = event.deskripsi

        if (event.posterBase64.isNotEmpty()) {
            try {
                val decodedString = Base64.decode(event.posterBase64, Base64.DEFAULT)
                val decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                ivPoster.setImageBitmap(decodedByte)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // 5. Logika Role & Fitur (Gabungan)
        val currentUserId = auth.currentUser?.uid
        val currentUserEmail = auth.currentUser?.email
        val currentTime = System.currentTimeMillis() - 86400000
        val isEventFinished = event.dateTimestamp < currentTime

        // Cek apakah user adalah pemilik event (berdasarkan ID atau Email)
        if (currentUserEmail != null && currentUserEmail == event.uploaderEmail) {
            // SEMUA YANG KHUSUS PEMILIK ADA DI SINI:
            btnEditEvent.visibility = View.VISIBLE
            btnAction.visibility = View.GONE
            tvLabelPeserta.visibility = View.VISIBLE
            rvParticipants.visibility = View.VISIBLE

            btnEditEvent.setOnClickListener {
                val intent = Intent(this, EditEventActivity::class.java)
                intent.putExtra("extra_event", event)
                startActivity(intent)
            }

            loadAttendees(event.id) // Hanya pemilik yang bisa tarik data peserta
        } else {
            // MODE PARTICIPANT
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
                    btnAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#008577")) // Biru/Teal default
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

                        // Sync registeredCount di Firestore jika tidak akurat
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