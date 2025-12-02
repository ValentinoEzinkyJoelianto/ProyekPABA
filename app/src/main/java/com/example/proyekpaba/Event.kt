package com.example.proyekpaba

import com.google.firebase.Timestamp
import java.io.Serializable

data class Event(
    var id: String = "",
    val judul: String = "",
    val deskripsi: String = "",
    val tanggal: String = "",
    val lokasi: String = "",
    val kategori: String = "",
    val posterBase64: String = "",
    val uploaderEmail: String = "",
    val capacity: Int = 0,
    val registeredCount: Int = 0,
    val participants: ArrayList<String> = arrayListOf()
) : Serializable {
    @Transient
    var timestamp: Timestamp? = null
}