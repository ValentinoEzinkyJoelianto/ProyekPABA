package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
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

    // Variabel untuk Drawer
    private lateinit var drawerLayout: DrawerLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Cek Login
        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        db = FirebaseFirestore.getInstance()

        // --- SETUP DRAWER & TOOLBAR ---
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar) // Mengganti Action Bar bawaan dengan Toolbar kita

        drawerLayout = findViewById(R.id.drawerLayout)
        val navView = findViewById<NavigationView>(R.id.navView)
        val headerView = navView.getHeaderView(0) // Ambil header urutan pertama
        val tvHeaderEmail = headerView.findViewById<TextView>(R.id.tvHeaderEmail)
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser != null) {
            tvHeaderEmail.text = currentUser.email
        }

        // Membuat tombol garis tiga (Hamburger) berputar saat diklik
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Handle Klik Menu di Sidebar
        navView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_home -> {
                    // Sudah di home, tutup aja drawer
                    drawerLayout.closeDrawer(GravityCompat.START)
                }

                // --- BAGIAN INI SUDAH DITAMBAHKAN ---
                R.id.nav_my_events -> {
                    val intent = Intent(this, MyEventsActivity::class.java)
                    startActivity(intent)
                }
                // ------------------------------------

                R.id.nav_logout -> {
                    // LOGIKA LOGOUT DI SINI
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

        // --- SETUP KOMPONEN LAIN ---
        val rvEvents = findViewById<RecyclerView>(R.id.rvEvents)
        val fabAdd = findViewById<FloatingActionButton>(R.id.fabAdd)
        val searchView = findViewById<SearchView>(R.id.searchView)
        rvEvents.layoutManager = LinearLayoutManager(this)

        eventAdapter = EventAdapter(listEventDisplay) { event ->
            val intent = Intent(this, DetailEventActivity::class.java)
            intent.putExtra("extra_event", event)
            startActivity(intent)
        }
        rvEvents.adapter = eventAdapter

        setupFilterButtons()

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

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Cek apakah Drawer sedang terbuka?
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    // Jika ya, tutup drawer
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    // Jika tidak, biarkan sistem menangani Back
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        loadData()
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

            if (matchSearch && matchCategory) {
                listEventDisplay.add(event)
            }
        }
        eventAdapter.notifyDataSetChanged()
    }
}