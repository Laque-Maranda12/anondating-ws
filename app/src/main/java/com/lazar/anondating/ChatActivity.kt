package com.lazar.anondating

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ChatActivity : ComponentActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var onlineText: TextView

    private lateinit var adapter: MessageAdapter
    private lateinit var liveRef: DatabaseReference
    private lateinit var presenceRef: DatabaseReference
    private lateinit var connectedRef: DatabaseReference

    private var lastSentAtMs: Long = 0L
    private var myNickname: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        val roomId = intent.getStringExtra(EXTRA_ROOM_ID)
        val roomName = intent.getStringExtra(EXTRA_ROOM_NAME)
        myNickname = intent.getStringExtra(EXTRA_NICKNAME) ?: "Гость"

        if (roomId.isNullOrBlank()) {
            Toast.makeText(this, "RoomId отсутствует", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        title = roomName ?: "Чат"

        recyclerView = findViewById(R.id.recyclerChat)
        input = findViewById(R.id.editMessage)
        sendButton = findViewById(R.id.btnSend)
        onlineText = findViewById(R.id.txtOnline)

        val myUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        adapter = MessageAdapter(myUid)
        recyclerView.adapter = adapter
        val lm = LinearLayoutManager(this)
        lm.stackFromEnd = true
        recyclerView.layoutManager = lm

        val roomRef = FirebaseDatabase.getInstance().reference.child("rooms").child(roomId)
        liveRef = roomRef.child("live")
        presenceRef = roomRef.child("presence")
        connectedRef = FirebaseDatabase.getInstance().reference.child(".info/connected")

        // Ensure my messages are removed when I disconnect
        liveRef.child(myUid).onDisconnect().removeValue()

        sendButton.setOnClickListener { sendMessage(myUid) }
    }

    override fun onStart() {
        super.onStart()
        liveRef.addValueEventListener(liveListener)
        presenceRef.addValueEventListener(presenceListener)
        trackPresence()
    }

    override fun onStop() {
        super.onStop()
        liveRef.removeEventListener(liveListener)
        presenceRef.removeEventListener(presenceListener)
        // onDisconnect will clean up own messages and presence automatically
    }

    // Rebuild message list from all senders under live/
    private val liveListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            val list = mutableListOf<Message>()
            for (senderNode in snapshot.children) {
                for (msgNode in senderNode.children) {
                    val msg = msgNode.getValue(Message::class.java)
                    if (msg != null) list.add(msg)
                }
            }
            list.sortBy { it.timestamp }
            adapter.replaceAll(list)
            if (list.isNotEmpty()) recyclerView.scrollToPosition(adapter.itemCount - 1)
        }
        override fun onCancelled(error: DatabaseError) {}
    }

    private val presenceListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            val count = snapshot.childrenCount
            onlineText.text = "Онлайн: $count"
        }
        override fun onCancelled(error: DatabaseError) {}
    }

    private fun trackPresence() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        connectedRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    val thisUser = presenceRef.child(uid)
                    thisUser.onDisconnect().removeValue()
                    thisUser.setValue(true)
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun sendMessage(myUid: String) {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        if (text.length > MAX_MESSAGE_LENGTH) {
            Toast.makeText(
                this,
                "Сообщение слишком длинное (макс ${MAX_MESSAGE_LENGTH})",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (containsBannedWords(text)) {
            Toast.makeText(this, "Сообщение содержит запрещённые слова", Toast.LENGTH_SHORT).show()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSentAtMs < MIN_MESSAGE_INTERVAL_MS) {
            Toast.makeText(this, "Слишком часто. Подождите...", Toast.LENGTH_SHORT).show()
            return
        }
        if (myUid.isBlank()) {
            Toast.makeText(this, "Не авторизован", Toast.LENGTH_SHORT).show()
            return
        }
        lastSentAtMs = now
        val msg = Message(senderId = myUid, senderName = myNickname, text = text, timestamp = now)
        liveRef.child(myUid).push().setValue(msg)
            .addOnSuccessListener { input.setText("") }
            .addOnFailureListener {
                Toast.makeText(this, "Не удалось отправить", Toast.LENGTH_SHORT).show()
            }
    }

    private fun containsBannedWords(text: String): Boolean {
        val banned = listOf(
            "дурак", "идиот", "тупой"
        )
        val lower = text.lowercase()
        return banned.any { lower.contains(it) }
    }

    companion object {
        const val EXTRA_ROOM_ID = "extra_room_id"
        const val EXTRA_ROOM_NAME = "extra_room_name"
        const val EXTRA_NICKNAME = "extra_nickname"
        const val MAX_MESSAGE_LENGTH = 500
        const val MIN_MESSAGE_INTERVAL_MS = 1000L
    }
}
