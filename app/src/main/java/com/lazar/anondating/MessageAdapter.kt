package com.lazar.anondating

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatTime(ts: Long): String {
    val df = SimpleDateFormat("HH:mm", Locale.getDefault())
    return df.format(Date(ts))
}

class MessageAdapter(
    private val myUserId: String,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val messages: MutableList<Message> = mutableListOf()

    override fun getItemCount(): Int = messages.size

    override fun getItemViewType(position: Int): Int {
        val isMine = messages[position].senderId == myUserId
        return if (isMine) VIEW_TYPE_OUT else VIEW_TYPE_IN
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_OUT) {
            val v = inflater.inflate(R.layout.item_message_out, parent, false)
            OutViewHolder(v)
        } else {
            val v = inflater.inflate(R.layout.item_message_in, parent, false)
            InViewHolder(v)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = messages[position]
        when (holder) {
            is OutViewHolder -> holder.bind(msg)
            is InViewHolder -> holder.bind(msg)
        }
    }

    fun addMessage(message: Message) {
        messages.add(message)
        notifyItemInserted(messages.lastIndex)
    }

    fun replaceAll(newItems: List<Message>) {
        messages.clear()
        messages.addAll(newItems)
        notifyDataSetChanged()
    }

    class OutViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val name: TextView = itemView.findViewById(R.id.txtName)
        private val text: TextView = itemView.findViewById(R.id.txtMessage)
        private val time: TextView = itemView.findViewById(R.id.txtTime)
        fun bind(m: Message) {
            name.text = if (m.senderName.isNotBlank()) m.senderName else "Вы"
            text.text = m.text
            time.text = formatTime(m.timestamp)
        }
    }

    class InViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val name: TextView = itemView.findViewById(R.id.txtName)
        private val text: TextView = itemView.findViewById(R.id.txtMessage)
        private val time: TextView = itemView.findViewById(R.id.txtTime)
        fun bind(m: Message) {
            name.text = m.senderName
            text.text = m.text
            time.text = formatTime(m.timestamp)
        }
    }

    companion object {
        private const val VIEW_TYPE_OUT = 1
        private const val VIEW_TYPE_IN = 2
    }
}
