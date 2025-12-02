package com.example.proyekpaba

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream

class AddEventActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    // UI Elements
    private lateinit var ivPoster: ImageView
    private lateinit var etJudul: EditText
    private lateinit var etDeskripsi: EditText
    private lateinit var etTanggal: EditText
    private lateinit var etLokasi: EditText
    private var stringGambarKecil: String = ""
    private lateinit var spKategori: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_event)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        ivPoster = findViewById(R.id.ivPosterPreview)
        etJudul = findViewById(R.id.etJudul)
        etDeskripsi = findViewById(R.id.etDeskripsi)
        etTanggal = findViewById(R.id.etTanggal)
        etLokasi = findViewById(R.id.etLokasi)
        spKategori = findViewById(R.id.spKategori)
        val kategoriList = arrayOf("Semua", "Musik", "Workshop", "Olahraga", "Seminar", "Lainnya")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, kategoriList)
        spKategori.adapter = adapter

        val btnPilih = findViewById<Button>(R.id.btnPilihGambar)
        val btnSimpan = findViewById<Button>(R.id.btnSimpanEvent)

        btnPilih.setOnClickListener {
            getContent.launch("image/*")
        }

        btnSimpan.setOnClickListener {
            simpanData()
        }

        val btnBack = findViewById<android.widget.ImageButton>(R.id.btnBackAdd)
        btnBack.setOnClickListener {
            finish()
        }
    }

    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val inputStream = contentResolver.openInputStream(uri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            // Resize gambar biar gak berat di Firestore
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, 400, 300, true)
            ivPoster.setImageBitmap(scaledBitmap)

            // Ubah ke Base64 String
            stringGambarKecil = bitmapToBase64(scaledBitmap)
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 60, stream)
        val byteArrays = stream.toByteArray()
        return Base64.encodeToString(byteArrays, Base64.DEFAULT)
    }

    private fun simpanData() {
        val judul = etJudul.text.toString()
        val desc = etDeskripsi.text.toString()
        val tgl = etTanggal.text.toString()
        val loc = etLokasi.text.toString()
        val selectedKategori = spKategori.selectedItem.toString()
        val strKapasitas = findViewById<EditText>(R.id.etKapasitas).text.toString()

        if (judul.isEmpty() || desc.isEmpty() || stringGambarKecil.isEmpty() || strKapasitas.isEmpty()) {
            Toast.makeText(this, "Lengkapi data!", Toast.LENGTH_SHORT).show()
            return
        }

        // Siapkan Data
        val eventData = hashMapOf(
            "judul" to judul,
            "deskripsi" to desc,
            "tanggal" to tgl,
            "lokasi" to loc,
            "kategori" to selectedKategori,
            "posterBase64" to stringGambarKecil,
            "uploaderEmail" to auth.currentUser?.email,
            "capacity" to strKapasitas.toInt(),
            "registeredCount" to 0,
            "timestamp" to FieldValue.serverTimestamp()
        )

        db.collection("events").add(eventData)
            .addOnSuccessListener {
                Toast.makeText(this, "Event Berhasil Disimpan!", Toast.LENGTH_SHORT).show()
                finish() // Kembali ke menu utama
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }
}