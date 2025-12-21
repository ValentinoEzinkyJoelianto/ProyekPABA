package com.example.proyekpaba

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class EventAdapter(
    private val listEvent: ArrayList<Event>,
    private val onItemClick: (Event) -> Unit,
    private val onEditClick: ((Event) -> Unit)? = null
) : RecyclerView.Adapter<EventAdapter.EventViewHolder>() {

    var showEditButton: Boolean = false

    inner class EventViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvJudul: TextView = itemView.findViewById(R.id.tvCardJudul)
        val tvTanggal: TextView = itemView.findViewById(R.id.tvCardTanggal)
        val ivPoster: ImageView = itemView.findViewById(R.id.ivCardPoster)
        val btnEdit: Button? = itemView.findViewById(R.id.btnEditEvent)
        val tvKategori: TextView = itemView.findViewById(R.id.tvCardCategory)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_event, parent, false)
        return EventViewHolder(view)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        val event = listEvent[position]
        holder.tvJudul.text = event.judul
        holder.tvTanggal.text = "${event.tanggal} • ${event.lokasi}"
        holder.tvKategori.text = event.kategori

        if (!event.posterBase64.isNullOrEmpty()) {
            try {
                val decodedBytes = Base64.decode(event.posterBase64, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                holder.ivPoster.setImageBitmap(bitmap)
            } catch (e: Exception) {
                holder.ivPoster.setImageResource(R.drawable.ic_default_poster)
            }
        } else {
            holder.ivPoster.setImageResource(R.drawable.ic_default_poster)
        }

        if (showEditButton && onEditClick != null) {
            holder.btnEdit?.visibility = View.VISIBLE
            holder.btnEdit?.setOnClickListener { onEditClick.invoke(event) }
        } else {
            holder.btnEdit?.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { onItemClick(event) }
    }

    override fun getItemCount(): Int = listEvent.size
}