package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class MyEventsActivity : AppCompatActivity() {

    private lateinit var rvEvents: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var eventAdapter: EventAdapter
    private val listEvents = ArrayList<Event>()

    private val db = FirebaseFirestore.getInstance()
    private val currentUser = FirebaseAuth.getInstance().currentUser

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_events) // Pastikan layout XML sudah dibuat (lihat Langkah 4)

        rvEvents = findViewById(R.id.rvMyEvents)
        progressBar = findViewById(R.id.progressBar) // Tambahkan ProgressBar di XML nanti
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)

        // Setup Adapter
        eventAdapter = EventAdapter(listEvents) { event ->
            // Klik item -> Ke Detail
            val intent = Intent(this, DetailEventActivity::class.java)
            intent.putExtra("extra_event", event)
            startActivity(intent)
        }
        rvEvents.layoutManager = LinearLayoutManager(this)
        rvEvents.adapter = eventAdapter

        // Cek Login
        if (currentUser == null) {
            Toast.makeText(this, "Harap login terlebih dahulu", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Default Load: Organizer
        loadOrganizerEvents()

        // Tab Listener
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> loadOrganizerEvents()   // Tab Kiri: Organizer
                    1 -> loadParticipantEvents() // Tab Kanan: Participant
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun loadOrganizerEvents() {
        showLoading(true)
        val email = currentUser?.email ?: ""

        // QUERY 1: Ambil event dimana uploaderEmail == email saya
        db.collection("events")
            .whereEqualTo("uploaderEmail", email)
            .get()
            .addOnSuccessListener { documents ->
                listEvents.clear()
                for (doc in documents) {
                    // Convert dokumen ke object Event
                    // Pastikan nama field di Firestore SAMA PERSIS dengan di Event.kt
                    val event = doc.toObject(Event::class.java)
                    event.id = doc.id // Simpan ID dokumen
                    listEvents.add(event)
                }
                eventAdapter.notifyDataSetChanged()
                showLoading(false)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal memuat data: ${e.message}", Toast.LENGTH_SHORT).show()
                showLoading(false)
            }
    }

    private fun loadParticipantEvents() {
        showLoading(true)
        val email = currentUser?.email ?: ""

        // QUERY 2: Ambil event dimana array 'participants' berisi email saya
        db.collection("events")
            .whereArrayContains("participants", email)
            .get()
            .addOnSuccessListener { documents ->
                listEvents.clear()
                for (doc in documents) {
                    val event = doc.toObject(Event::class.java)
                    event.id = doc.id
                    listEvents.add(event)
                }
                eventAdapter.notifyDataSetChanged()
                showLoading(false)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal memuat data: ${e.message}", Toast.LENGTH_SHORT).show()
                showLoading(false)
            }
    }

    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        rvEvents.visibility = if (isLoading) View.GONE else View.VISIBLE
    }
}