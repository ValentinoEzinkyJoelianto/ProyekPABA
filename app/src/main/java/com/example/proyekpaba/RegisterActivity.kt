package com.example.proyekpaba

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val etNama = findViewById<EditText>(R.id.etRegNama)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etPass = findViewById<EditText>(R.id.etRegPassword)
        val btnReg = findViewById<Button>(R.id.btnRegisterFinal)
        val tvLogin = findViewById<TextView>(R.id.tvToLogin)

        btnReg.setOnClickListener {
            val nama = etNama.text.toString()
            val email = etEmail.text.toString()
            val pass = etPass.text.toString()

            if (nama.isNotEmpty() && email.isNotEmpty() && pass.isNotEmpty()) {
                registerUser(nama, email, pass)
            } else {
                Toast.makeText(this, "Isi semua data!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnBack = findViewById<Button>(R.id.btnBackRegister)
        btnBack.setOnClickListener {
            finish()
        }

        tvLogin.setOnClickListener {
            finish()
        }
    }

    private fun registerUser(nama: String, email: String, pass: String) {
        auth.createUserWithEmailAndPassword(email, pass)
            .addOnSuccessListener { task ->
                val userId = task.user?.uid
                // Simpan data user ke Firestore
                val userMap = hashMapOf(
                    "nama" to nama,
                    "email" to email,
                    "role" to "user" // Default role user biasa
                )

                if (userId != null) {
                    db.collection("users").document(userId).set(userMap)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Register Berhasil!", Toast.LENGTH_SHORT).show()
                            // Langsung masuk ke Main Menu
                            val intent = Intent(this, MainActivity::class.java)
                            // Clear history agar user tidak bisa back ke halaman register
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                            finish()
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }
}