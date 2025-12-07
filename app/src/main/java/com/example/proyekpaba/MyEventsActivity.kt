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
        setContentView(R.layout.activity_my_events)

        rvEvents = findViewById(R.id.rvMyEvents)
        progressBar = findViewById(R.id.progressBar)
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)

        // --- UPDATE DI SINI ---
        eventAdapter = EventAdapter(listEvents) { event ->
            // Cek Tab mana yang sedang aktif
            val currentTabPosition = tabLayout.selectedTabPosition

            if (currentTabPosition == 0) {
                // TAB 0: ORGANIZER -> Buka Daftar Peserta
                val intent = Intent(this, ParticipantListActivity::class.java)
                intent.putExtra("extra_event", event)
                startActivity(intent)
            } else {
                // TAB 1: PARTICIPANT -> Buka Detail Event (Seperti biasa)
                val intent = Intent(this, DetailEventActivity::class.java)
                intent.putExtra("extra_event", event)
                startActivity(intent)
            }
        }
        // ----------------------

        rvEvents.layoutManager = LinearLayoutManager(this)
        rvEvents.adapter = eventAdapter

        // ... Sisa kode ke bawah (Cek Login, load data, tab listener) SAMA PERSIS ...
        if (currentUser == null) {
            Toast.makeText(this, "Harap login terlebih dahulu", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> loadOrganizerEvents()
                    1 -> loadParticipantEvents()
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    override fun onResume() {
        super.onResume()

        // Cek tab mana yang sedang aktif saat ini
        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)

        if (tabLayout.selectedTabPosition == 0) {
            loadOrganizerEvents()   // Jika di tab Organizer, refresh data organizer
        } else {
            loadParticipantEvents() // Jika di tab Participant, refresh data participant
        }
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

        db.collectionGroup("attendees")
            .whereEqualTo("email", email)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (querySnapshot.isEmpty) {
                    listEvents.clear()
                    eventAdapter.notifyDataSetChanged()
                    showLoading(false)
                    return@addOnSuccessListener
                }

                val tasks = ArrayList<com.google.android.gms.tasks.Task<com.google.firebase.firestore.DocumentSnapshot>>()

                for (doc in querySnapshot) {
                    val eventRef = doc.reference.parent.parent

                    if (eventRef != null) {
                        tasks.add(eventRef.get())
                    }
                }

                com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(tasks)
                    .addOnSuccessListener { eventSnapshots ->
                        listEvents.clear()
                        for (eventDoc in eventSnapshots) {
                            val event = eventDoc.toObject(Event::class.java)
                            if (event != null) {
                                event.id = eventDoc.id
                                listEvents.add(event)
                            }
                        }
                        eventAdapter.notifyDataSetChanged()
                        showLoading(false)
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal mengambil detail event: ${e.message}", Toast.LENGTH_SHORT).show()
                        showLoading(false)
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal memuat list peserta: ${e.message}", Toast.LENGTH_SHORT).show()
                showLoading(false)
            }
    }

    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        rvEvents.visibility = if (isLoading) View.GONE else View.VISIBLE
    }
}