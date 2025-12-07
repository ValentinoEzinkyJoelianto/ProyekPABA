package com.example.proyekpaba

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class DetailEventActivity : AppCompatActivity() {
    private lateinit var event: Event
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var eventId: String = ""
    private var isRegistered = false
    private lateinit var btnAction: Button
    private lateinit var tvKapasitas: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_event)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        val tempEvent = intent.getParcelableExtra<Event>("extra_event")

        if (tempEvent != null) {
            event = tempEvent
            eventId = event.id
        } else {
            Toast.makeText(this, "Gagal memuat data event", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val ivPoster = findViewById<ImageView>(R.id.ivDetailPoster)
        val tvJudul = findViewById<TextView>(R.id.tvDetailJudul)
        val tvInfo = findViewById<TextView>(R.id.tvDetailInfo)
        val tvDesc = findViewById<TextView>(R.id.tvDetailDesc)
        tvKapasitas = findViewById(R.id.tvDetailKapasitas)
        btnAction = findViewById(R.id.btnAction)

        tvJudul.text = event.judul
        tvInfo.text = "${event.kategori} • ${event.lokasi}"
        tvDesc.text = event.deskripsi
        tvKapasitas.text = "Sisa Kuota: ${event.capacity - event.registeredCount}"

        if (event.posterBase64.isNotEmpty()) {
            try {
                val decodedString = android.util.Base64.decode(event.posterBase64, android.util.Base64.DEFAULT)
                val decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                ivPoster.setImageBitmap(decodedByte)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val currentUserEmail = auth.currentUser?.email
        val btnEdit = findViewById<Button>(R.id.btnEditEvent)
        val currentTime = System.currentTimeMillis() - 86400000
        val isEventFinished = event.dateTimestamp < currentTime

        if (currentUserEmail == event.uploaderEmail) {
            btnEdit.visibility = View.VISIBLE
            btnAction.visibility = View.GONE

            btnEdit.isEnabled = true

            btnEdit.setOnClickListener {
                val intent = Intent(this, FormEventActivity::class.java)
                intent.putExtra("extra_event", event)
                intent.putExtra("is_edit_mode", true)
                startActivity(intent)
            }
        } else {
            btnEdit.visibility = View.GONE
            btnAction.visibility = View.VISIBLE

            if (isEventFinished) {
                btnAction.isEnabled = false
                btnAction.text = "Event Telah Selesai"
                btnAction.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.GRAY)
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
        val userId = auth.currentUser!!.uid
        db.collection("events").document(eventId).collection("attendees").document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    isRegistered = true
                    btnAction.text = "Batal Daftar"
                    btnAction.backgroundTintList = getColorStateList(android.R.color.holo_red_dark)
                } else {
                    isRegistered = false
                    btnAction.text = "Daftar Event"
                    btnAction.backgroundTintList = getColorStateList(android.R.color.holo_blue_dark)
                }
            }
    }

    private fun registerEvent() {
        val userId = auth.currentUser!!.uid
        val userEmail = auth.currentUser!!.email ?: ""
        val eventRef = db.collection("events").document(event.id)
        val attendeeRef = eventRef.collection("attendees").document(userId)

        db.runTransaction { transaction ->
            val eventSnapshot = transaction.get(eventRef)
            val attendeeSnapshot = transaction.get(attendeeRef)

            val capacity = eventSnapshot.getLong("capacity") ?: 0
            val currentRegistered = eventSnapshot.getLong("registeredCount") ?: 0

            if (attendeeSnapshot.exists()) {
                throw Exception("Anda sudah terdaftar di event ini!")
            }

            if (currentRegistered >= capacity) {
                throw Exception("Event Penuh!")
            }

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
        val userId = auth.currentUser!!.uid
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