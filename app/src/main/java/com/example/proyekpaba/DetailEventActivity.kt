package com.example.proyekpaba

import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class DetailEventActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var eventId: String = ""
    private var isRegistered = false // Status user saat ini

    private lateinit var btnAction: Button
    private lateinit var tvKapasitas: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_event)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // 1. Terima Data dari Intent
        val event = intent.getSerializableExtra("extra_event") as? Event
        if (event == null) {
            finish()
            return
        }
        eventId = event.id

        // 2. Setup UI Awal
        val ivPoster = findViewById<ImageView>(R.id.ivDetailPoster)
        val tvJudul = findViewById<TextView>(R.id.tvDetailJudul)
        val tvInfo = findViewById<TextView>(R.id.tvDetailInfo)
        val tvDesc = findViewById<TextView>(R.id.tvDetailDesc)
        tvKapasitas = findViewById<TextView>(R.id.tvDetailKapasitas)
        btnAction = findViewById(R.id.btnAction)

        tvJudul.text = event.judul
        tvInfo.text = "${event.tanggal} • ${event.lokasi} • ${event.kategori}"
        tvDesc.text = event.deskripsi
        updateCapacityUI(event.registeredCount, event.capacity)

        // Decode Gambar
        if (event.posterBase64.isNotEmpty()) {
            val decodedBytes = Base64.decode(event.posterBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            ivPoster.setImageBitmap(bitmap)
        }

        // 3. Cek Status Pendaftaran User (Apakah sudah daftar?)
        checkRegistrationStatus()

        // 4. Listener Tombol
        btnAction.setOnClickListener {
            if (isRegistered) {
                cancelRegistration() // Kalau sudah daftar -> Batal
            } else {
                registerEvent() // Kalau belum -> Daftar
            }
        }

        val btnBack = findViewById<android.widget.ImageButton>(R.id.btnBackDetail)
        btnBack.setOnClickListener {
            finish()
        }
    }

    private fun updateCapacityUI(current: Int, max: Int) {
        tvKapasitas.text = "Terisi: $current / $max Peserta"
    }

    // --- FUNGSI CEK STATUS ---
    private fun checkRegistrationStatus() {
        val userId = auth.currentUser!!.uid
        // Cek di subcollection 'attendees'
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

    // --- TRANSACTION: DAFTAR EVENT ---
    private fun registerEvent() {
        val userId = auth.currentUser!!.uid
        val userEmail = auth.currentUser!!.email ?: ""
        val eventRef = db.collection("events").document(eventId)
        val attendeeRef = eventRef.collection("attendees").document(userId)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(eventRef)
            val capacity = snapshot.getLong("capacity") ?: 0
            val currentRegistered = snapshot.getLong("registeredCount") ?: 0

            // Validasi Kapasitas
            if (currentRegistered >= capacity) {
                throw Exception("Event Penuh!")
            }

            // 1. Tambah Counter (+1)
            transaction.update(eventRef, "registeredCount", currentRegistered + 1)

            // 2. Masukkan data ke subcollection attendees
            val attendeeData = hashMapOf(
                "email" to userEmail,
                "joinedAt" to com.google.firebase.Timestamp.now()
            )
            transaction.set(attendeeRef, attendeeData)
        }.addOnSuccessListener {
            Toast.makeText(this, "Berhasil Mendaftar!", Toast.LENGTH_SHORT).show()
            checkRegistrationStatus()
            refreshEventData() // Update tampilan angka terbaru
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // --- TRANSACTION: BATAL DAFTAR ---
    private fun cancelRegistration() {
        val userId = auth.currentUser!!.uid
        val eventRef = db.collection("events").document(eventId)
        val attendeeRef = eventRef.collection("attendees").document(userId)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(eventRef)
            val currentRegistered = snapshot.getLong("registeredCount") ?: 0

            // 1. Kurangi Counter (-1)
            if (currentRegistered > 0) {
                transaction.update(eventRef, "registeredCount", currentRegistered - 1)
            }

            // 2. Hapus data dari subcollection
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
        db.collection("events").document(eventId).get().addOnSuccessListener {
            val current = it.getLong("registeredCount")?.toInt() ?: 0
            val max = it.getLong("capacity")?.toInt() ?: 0
            updateCapacityUI(current, max)
        }
    }
}