package com.example.proyekpaba

import android.os.Parcelable
import com.google.firebase.Timestamp
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import java.io.Serializable

@Parcelize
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
    val participants: ArrayList<String> = arrayListOf(),
    val dateTimestamp: Long = 0L
) : Parcelable {
    @IgnoredOnParcel
    var timestamp: Timestamp? = null
}