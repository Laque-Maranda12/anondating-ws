package com.lazar.anondating

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.*

class RoomListActivity : ComponentActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var searchInput: EditText
    private lateinit var adapter: RoomAdapter
    private lateinit var dbRef: DatabaseReference

    private val allRooms: MutableList<RoomItem> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_room_list)

        recyclerView = findViewById(R.id.recyclerRooms)
        progressBar = findViewById(R.id.progressRooms)
        searchInput = findViewById(R.id.editSearch)
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = RoomAdapter { roomId, roomName ->
            val intent = Intent(this, ChatActivity::class.java)
            intent.putExtra(ChatActivity.EXTRA_ROOM_ID, roomId)
            intent.putExtra(ChatActivity.EXTRA_ROOM_NAME, roomName)
            startActivity(intent)
        }
        recyclerView.adapter = adapter

        dbRef = FirebaseDatabase.getInstance().reference.child("rooms")

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter(s?.toString().orEmpty())
            }
        })
    }

    override fun onStart() {
        super.onStart()
        loadRooms()
    }

    override fun onStop() {
        super.onStop()
        dbRef.removeEventListener(valueEventListener)
    }

    private val valueEventListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            allRooms.clear()
            for (roomSnapshot in snapshot.children) {
                val roomId = roomSnapshot.key ?: continue
                val meta = roomSnapshot.child("meta").getValue(RoomMeta::class.java)
                if (meta != null) {
                    allRooms.add(RoomItem(roomId, meta.name, meta.createdAt))
                }
            }
            allRooms.sortByDescending { it.createdAt }
            applyFilter(searchInput.text?.toString().orEmpty())
            progressBar.visibility = View.GONE
        }

        override fun onCancelled(error: DatabaseError) {
            Toast.makeText(this@RoomListActivity, "Ошибка загрузки комнат", Toast.LENGTH_SHORT)
                .show()
            progressBar.visibility = View.GONE
        }
    }

    private fun loadRooms() {
        progressBar.visibility = View.VISIBLE
        dbRef.addValueEventListener(valueEventListener)
    }

    private fun applyFilter(query: String) {
        if (query.isBlank()) {
            adapter.submitList(allRooms.toList())
        } else {
            val q = query.lowercase()
            adapter.submitList(allRooms.filter { it.name.lowercase().contains(q) })
        }
    }
}

// Simple item model for adapter rendering
data class RoomItem(
    val roomId: String,
    val name: String,
    val createdAt: Long,
)
