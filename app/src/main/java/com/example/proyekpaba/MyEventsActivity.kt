package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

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

        eventAdapter = EventAdapter(
            listEvents,
            onItemClick = { event ->
                val intent = Intent(this, DetailEventActivity::class.java)
                intent.putExtra("extra_event", event)
                startActivity(intent)
            },
            onEditClick = { event ->
                val intent = Intent(this, FormEventActivity::class.java)
                intent.putExtra("extra_event", event)
                intent.putExtra("is_edit_mode", true)
                startActivity(intent)
            }
        )

        rvEvents.layoutManager = LinearLayoutManager(this)
        rvEvents.adapter = eventAdapter

        eventAdapter.showEditButton = true
        loadOrganizerEvents()

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                if (tab?.position == 0) {
                    eventAdapter.showEditButton = true
                    loadOrganizerEvents()
                } else {
                    eventAdapter.showEditButton = false
                    loadParticipantEvents()
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun loadOrganizerEvents() {
        showLoading(true)
        db.collection("events")
            .whereEqualTo("uploaderEmail", currentUser?.email)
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
    }

    private fun loadParticipantEvents() {
        showLoading(true)
        db.collectionGroup("attendees")
            .whereEqualTo("email", currentUser?.email)
            .get()
            .addOnSuccessListener { documents ->
                val tasks = mutableListOf<com.google.android.gms.tasks.Task<com.google.firebase.firestore.DocumentSnapshot>>()
                for (doc in documents) {
                    val eventRef = doc.reference.parent.parent
                    eventRef?.let { tasks.add(it.get()) }
                }

                com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(tasks)
                    .addOnSuccessListener { snapshots ->
                        listEvents.clear()
                        for (snap in snapshots) {
                            val event = snap.toObject(Event::class.java)
                            if (event != null) {
                                event.id = snap.id
                                listEvents.add(event)
                            }
                        }
                        eventAdapter.notifyDataSetChanged()
                        showLoading(false)
                    }
            }
    }

    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        rvEvents.visibility = if (isLoading) View.GONE else View.VISIBLE
    }
}