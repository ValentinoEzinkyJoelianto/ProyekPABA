package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var eventAdapter: EventAdapter

    // List Master (Semua Data) & List Tampil (Filter)
    private var listEventMaster = ArrayList<Event>()
    private var listEventDisplay = ArrayList<Event>()

    // Variabel status filter saat ini
    private var currentSearchText = ""
    private var currentCategory = "Semua"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        db = FirebaseFirestore.getInstance()

        val rvEvents = findViewById<RecyclerView>(R.id.rvEvents)
        val fabAdd = findViewById<FloatingActionButton>(R.id.fabAdd)
        val searchView = findViewById<SearchView>(R.id.searchView)

        val btnSemua = findViewById<Button>(R.id.btnFilterSemua)
        val btnMusik = findViewById<Button>(R.id.btnFilterMusik)
        val btnWorkshop = findViewById<Button>(R.id.btnFilterWorkshop)
        val btnOlahraga = findViewById<Button>(R.id.btnFilterOlahraga)

        rvEvents.layoutManager = LinearLayoutManager(this)
        eventAdapter = EventAdapter(listEventDisplay)
        rvEvents.adapter = eventAdapter

        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddEventActivity::class.java))
        }

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false
            override fun onQueryTextChange(newText: String?): Boolean {
                currentSearchText = newText ?: ""
                filterList()
                return true
            }
        })

        val filterListener = { kategori: String ->
            currentCategory = kategori
            filterList()
        }

        btnSemua.setOnClickListener { filterListener("Semua") }
        btnMusik.setOnClickListener { filterListener("Musik") }
        btnWorkshop.setOnClickListener { filterListener("Workshop") }
        btnOlahraga.setOnClickListener { filterListener("Olahraga") }

        loadData()
    }

    private fun loadData() {
        db.collection("events")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { value, error ->
                if (error != null) return@addSnapshotListener

                if (value != null) {
                    listEventMaster.clear()
                    for (document in value) {
                        val event = document.toObject(Event::class.java)
                        event.id = document.id
                        listEventMaster.add(event)
                    }
                    filterList()
                }
            }
    }

    private fun filterList() {
        listEventDisplay.clear()

        val searchQuery = currentSearchText.lowercase(Locale.getDefault())

        for (event in listEventMaster) {
            val matchSearch = event.judul.lowercase(Locale.getDefault()).contains(searchQuery)

            val matchCategory = if (currentCategory == "Semua") true
            else event.kategori.equals(currentCategory, ignoreCase = true)

            if (matchSearch && matchCategory) {
                listEventDisplay.add(event)
            }
        }
        eventAdapter.notifyDataSetChanged()
    }
}