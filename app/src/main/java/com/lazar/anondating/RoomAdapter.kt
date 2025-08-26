package com.lazar.anondating

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RoomAdapter(
    private val onClick: (roomId: String, roomName: String) -> Unit,
) : ListAdapter<RoomItem, RoomViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoomViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_room, parent, false)
        return RoomViewHolder(view, onClick)
    }

    override fun onBindViewHolder(holder: RoomViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<RoomItem>() {
            override fun areItemsTheSame(oldItem: RoomItem, newItem: RoomItem): Boolean =
                oldItem.roomId == newItem.roomId

            override fun areContentsTheSame(oldItem: RoomItem, newItem: RoomItem): Boolean =
                oldItem == newItem
        }
    }
}

class RoomViewHolder(
    itemView: View,
    private val onClick: (roomId: String, roomName: String) -> Unit,
) : RecyclerView.ViewHolder(itemView) {

    private val nameView: TextView = itemView.findViewById(R.id.txtRoomName)
    private val dateView: TextView = itemView.findViewById(R.id.txtCreatedAt)

    fun bind(item: RoomItem) {
        nameView.text = item.name
        dateView.text = formatDate(item.createdAt)
        itemView.setOnClickListener { onClick(item.roomId, item.name) }
    }

    private fun formatDate(ts: Long): String {
        val df = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        return df.format(Date(ts))
    }
}
