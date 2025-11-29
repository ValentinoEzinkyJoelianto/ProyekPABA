package com.example.proyekpaba

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {

    // 1. Hapus Storage, cukup Auth & Firestore
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etEmail: EditText
    private lateinit var etPass: EditText
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        etEmail = findViewById(R.id.etEmail)
        etPass = findViewById(R.id.etPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnUpload = findViewById<Button>(R.id.btnUploadPoster)

        // --- REGISTER ---
        btnRegister.setOnClickListener {
            val email = etEmail.text.toString()
            val pass = etPass.text.toString()
            if (email.isNotEmpty() && pass.isNotEmpty()) registerUser(email, pass)
        }

        // --- LOGIN ---
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString()
            val pass = etPass.text.toString()
            if (email.isNotEmpty() && pass.isNotEmpty()) loginUser(email, pass)
        }

        // --- UPLOAD POSTER (Simpan ke Firestore) ---
        btnUpload.setOnClickListener {
            // Cek login dulu
            if (auth.currentUser == null) {
                Toast.makeText(this, "Login dulu sebelum upload!", Toast.LENGTH_SHORT).show()
            } else {
                getContent.launch("image/*")
            }
        }
    }

    // ==========================================
    // LOGIC GAMBAR KE STRING (BASE64)
    // ==========================================

    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val inputStream = contentResolver.openInputStream(uri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, 400, 400, true)
            val base64Image = bitmapToBase64(scaledBitmap)
            savePosterToFirestore(base64Image)
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
        val byteArrays = stream.toByteArray()
        return Base64.encodeToString(byteArrays, Base64.DEFAULT)
    }

    private fun savePosterToFirestore(base64String: String) {
        Toast.makeText(this, "Sedang menyimpan...", Toast.LENGTH_SHORT).show()

        val posterData = hashMapOf(
            "uploader" to auth.currentUser?.email,
            "imageBase64" to base64String,
            "uploadedAt" to FieldValue.serverTimestamp()
        )

        db.collection("posters")
            .add(posterData)
            .addOnSuccessListener {
                Toast.makeText(this, "Upload Poster ke Database Sukses!", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
                Log.e("FirestoreError", e.message.toString())
            }
    }

    // ==========================================
    // AUTHENTICATION
    // ==========================================

    private fun registerUser(email: String, pass: String) {
        auth.createUserWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                Toast.makeText(this, "Register Berhasil", Toast.LENGTH_SHORT).show()
                // Simpan data user kosong ke Firestore
                val userMap = hashMapOf("email" to email, "role" to "user")
                db.collection("users").document(it.user!!.uid).set(userMap)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Register Gagal: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun loginUser(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                Toast.makeText(this, "Login Berhasil!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Login Gagal: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }
}