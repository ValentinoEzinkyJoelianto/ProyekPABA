package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var eventAdapter: EventAdapter
    private var listEventMaster = ArrayList<Event>()
    private var listEventDisplay = ArrayList<Event>()
    private var currentSearchText = ""
    private var currentCategory = "Semua"
    private lateinit var drawerLayout: DrawerLayout
    private var eventListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var currentShowFull = false
    private var currentShowFinished = false
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        db = FirebaseFirestore.getInstance()

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        drawerLayout = findViewById(R.id.drawerLayout)
        val navView = findViewById<NavigationView>(R.id.navView)
        val headerView = navView.getHeaderView(0)
        val tvHeaderEmail = headerView.findViewById<TextView>(R.id.tvHeaderEmail)
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser != null) {
            tvHeaderEmail.text = currentUser.email
        }

        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        navView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_home -> drawerLayout.closeDrawer(GravityCompat.START)
                R.id.nav_my_events -> startActivity(Intent(this, MyEventsActivity::class.java))
                R.id.nav_logout -> {
                    FirebaseAuth.getInstance().signOut()
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        val rvEvents = findViewById<RecyclerView>(R.id.rvEvents)
        val fabAdd = findViewById<FloatingActionButton>(R.id.fabAdd)
        rvEvents.layoutManager = LinearLayoutManager(this)

        eventAdapter = EventAdapter(listEventDisplay, { event ->
            val intent = Intent(this, DetailEventActivity::class.java)
            intent.putExtra("extra_event", event)
            startActivity(intent)
        })
        rvEvents.adapter = eventAdapter

        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val searchView = findViewById<SearchView>(R.id.searchView)
                searchView.setQuery("", false)
                searchView.clearFocus()
                currentSearchText = ""

                when (tab?.position) {
                    0 -> {
                        currentShowFinished = false
                        currentShowFull = false
                        loadEvents(showFinished = false)
                    }
                    1 -> {
                        currentShowFinished = false
                        currentShowFull = true
                        loadEvents(showFinished = false)
                    }
                    2 -> {
                        currentShowFinished = true
                        currentShowFull = false
                        loadEvents(showFinished = true)
                    }
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        fabAdd.setOnClickListener {
            startActivity(Intent(this, FormEventActivity::class.java))
        }

        val searchView = findViewById<SearchView>(R.id.searchView)

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                currentSearchText = query ?: ""
                filterList()
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                currentSearchText = newText ?: ""
                filterList()
                return true
            }
        })

        setupFilterButtons()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
        loadEvents()
    }

    private fun loadEvents(keyword: String = "", sortBy: String = "Terbaru", showFinished: Boolean = false) {
        eventListener?.remove()
        val db = FirebaseFirestore.getInstance()
        var query: Query = db.collection("events")
        val currentTime = System.currentTimeMillis() - 86400000

        query = if (showFinished) {
            query.whereLessThan("dateTimestamp", currentTime)
        } else {
            query.whereGreaterThanOrEqualTo("dateTimestamp", currentTime)
        }

        if (keyword.isNotEmpty()) {
            query = query.whereGreaterThanOrEqualTo("judul", keyword)
                .whereLessThanOrEqualTo("judul", keyword + "\uf8ff")
        }

        query = if (sortBy == "Terbaru") {
            query.orderBy("dateTimestamp", Query.Direction.DESCENDING)
        } else {
            query.orderBy("dateTimestamp", Query.Direction.ASCENDING)
        }

        eventListener = query.addSnapshotListener { snapshots, e ->
            if (e != null) {
                Toast.makeText(this, "Listen failed: ${e.message}", Toast.LENGTH_SHORT).show()
                return@addSnapshotListener
            }

            if (snapshots != null) {
                listEventMaster.clear()
                for (doc in snapshots) {
                    val event = doc.toObject(Event::class.java)
                    event.id = doc.id
                    if (event.judul.isNotEmpty()) {
                        listEventMaster.add(event)
                    }
                }
                filterList()
            }
        }
    }
    private fun setupFilterButtons() {
        val btnSemua = findViewById<Button>(R.id.btnFilterSemua)
        val btnMusik = findViewById<Button>(R.id.btnFilterMusik)
        val btnWorkshop = findViewById<Button>(R.id.btnFilterWorkshop)
        val btnOlahraga = findViewById<Button>(R.id.btnFilterOlahraga)

        val filterListener = { kategori: String ->
            currentCategory = kategori
            filterList()
        }

        btnSemua.setOnClickListener { filterListener("Semua") }
        btnMusik.setOnClickListener { filterListener("Musik") }
        btnWorkshop.setOnClickListener { filterListener("Workshop") }
        btnOlahraga.setOnClickListener { filterListener("Olahraga") }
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
            val isFull = event.registeredCount >= event.capacity
            val matchStatus = if(currentShowFull) isFull else !isFull
            if (matchSearch && matchCategory && (currentShowFinished || matchStatus)) {
                listEventDisplay.add(event)
            }
        }
        eventAdapter.notifyDataSetChanged()
    }
    override fun onDestroy() {
        super.onDestroy()
        eventListener?.remove()
    }
}