package com.example.proyekpaba

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FormEventActivity : AppCompatActivity() {
    private lateinit var etJudul: EditText
    private lateinit var etKategori: android.widget.AutoCompleteTextView
    private lateinit var etTanggal: EditText
    private lateinit var etLokasi: EditText
    private lateinit var etCapacity: EditText
    private lateinit var etDeskripsi: EditText
    private lateinit var ivPreview: ImageView
    private lateinit var btnSimpan: Button
    private lateinit var btnPilihGambar: Button
    private lateinit var tvTitle: TextView
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var selectedImageUri: Uri? = null
    private var selectedDateTimestamp: Long = 0L
    private var currentBase64Image: String = ""
    private var isEditMode = false
    private var eventToEdit: Event? = null
    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            ivPreview.setImageURI(uri)
            currentBase64Image = uriToBase64(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_form_event)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initViews()

        val items = arrayOf("Musik", "Workshop", "Olahraga")
        val adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, items)

        (etKategori as? android.widget.AutoCompleteTextView)?.setAdapter(adapter)

        isEditMode = intent.getBooleanExtra("is_edit_mode", false)
        eventToEdit = intent.getParcelableExtra<Event>("extra_event")

        if (isEditMode && eventToEdit != null) {
            setupEditMode(eventToEdit!!)
        }

        btnPilihGambar.setOnClickListener {
            galleryLauncher.launch("image/*")
        }

        etTanggal.setOnClickListener {
            showDatePicker()
        }

        btnSimpan.setOnClickListener {
            saveEventData()
        }
    }

    private fun initViews() {
        tvTitle = findViewById(R.id.tvPageTitle)
        etJudul = findViewById(R.id.etJudul)
        etKategori = findViewById<android.widget.AutoCompleteTextView>(R.id.etKategori)
        etTanggal = findViewById(R.id.etTanggal)
        etLokasi = findViewById(R.id.etLokasi)
        etCapacity = findViewById(R.id.etCapacity)
        etDeskripsi = findViewById(R.id.etDeskripsi)
        ivPreview = findViewById(R.id.ivPreview)
        btnSimpan = findViewById(R.id.btnSimpan)
        btnPilihGambar = findViewById(R.id.btnPilihGambar)
    }

    private fun setupEditMode(event: Event) {
        tvTitle.text = "Edit Event"
        btnSimpan.text = "Update Event"

        etJudul.setText(event.judul)
        etKategori.setText(event.kategori, false)
        etTanggal.setText(event.tanggal)
        etLokasi.setText(event.lokasi)
        etCapacity.setText(event.capacity.toString())
        etDeskripsi.setText(event.deskripsi)
        currentBase64Image = event.posterBase64
        selectedDateTimestamp = event.dateTimestamp

        if (event.posterBase64.isNotEmpty()) {
            val decodedString = Base64.decode(event.posterBase64, Base64.DEFAULT)
            val decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
            ivPreview.setImageBitmap(decodedByte)
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()

        if (selectedDateTimestamp != 0L) {
            calendar.timeInMillis = selectedDateTimestamp
        }

        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val selectedCal = Calendar.getInstance()
                selectedCal.set(year, month, dayOfMonth)
                selectedCal.set(Calendar.HOUR_OF_DAY, 0)
                selectedCal.set(Calendar.MINUTE, 0)
                selectedCal.set(Calendar.SECOND, 0)
                selectedCal.set(Calendar.MILLISECOND, 0)

                selectedDateTimestamp = selectedCal.timeInMillis

                val dateFormat = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
                etTanggal.setText(dateFormat.format(selectedCal.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePickerDialog.show()
    }

    private fun saveEventData() {
        if (etJudul.text.isEmpty() || etLokasi.text.isEmpty() || etCapacity.text.isEmpty()) {
            Toast.makeText(this, "Mohon lengkapi semua data!", Toast.LENGTH_SHORT).show()
            return
        }

        btnSimpan.isEnabled = false
        btnSimpan.text = "Menyimpan..."

        val capacityInt = etCapacity.text.toString().toIntOrNull() ?: 0

        val eventData = hashMapOf<String, Any>(
            "judul" to etJudul.text.toString(),
            "kategori" to etKategori.text.toString(),
            "tanggal" to etTanggal.text.toString(),
            "dateTimestamp" to selectedDateTimestamp,
            "lokasi" to etLokasi.text.toString(),
            "capacity" to capacityInt,
            "deskripsi" to etDeskripsi.text.toString(),
            "posterBase64" to currentBase64Image,
            "uploaderEmail" to (auth.currentUser?.email ?: ""),
            "registeredCount" to if (isEditMode) eventToEdit!!.registeredCount else 0
        )

        fun goToHome() {
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            finish()
        }

        if (isEditMode && eventToEdit != null) {
            db.collection("events").document(eventToEdit!!.id)
                .update(eventData as Map<String, Any>)
                .addOnSuccessListener {
                    Toast.makeText(this, "Event Berhasil Diupdate!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Gagal Update: ${it.message}", Toast.LENGTH_SHORT).show()
                    btnSimpan.isEnabled = true
                    btnSimpan.text = "Update Event"
                }
        } else {
            db.collection("events")
                .add(eventData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Event Berhasil Dibuat!", Toast.LENGTH_SHORT).show()
                    goToHome()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Gagal Simpan: ${it.message}", Toast.LENGTH_SHORT).show()
                    btnSimpan.isEnabled = true
                    btnSimpan.text = "Simpan Event"
                }
        }
    }

    private fun uriToBase64(uri: Uri): String {
        try {
            val bitmap = MediaStore.Images.Media.getBitmap(contentResolver, uri)
            val scaledBitmap = scaleBitmap(bitmap)

            val stream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
            val byteFormat = stream.toByteArray()
            return Base64.encodeToString(byteFormat, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            return ""
        }
    }

    private fun scaleBitmap(bitmap: Bitmap): Bitmap {
        val maxWidth = 800
        val maxHeight = 800
        var width = bitmap.width
        var height = bitmap.height

        if (width > maxWidth || height > maxHeight) {
            val ratio = width.toFloat() / height.toFloat()
            if (ratio > 1) {
                width = maxWidth
                height = (width / ratio).toInt()
            } else {
                height = maxHeight
                width = (height * ratio).toInt()
            }
        }
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}