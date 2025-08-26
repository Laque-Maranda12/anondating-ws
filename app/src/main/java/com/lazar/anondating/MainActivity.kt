package com.lazar.anondating

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.ktx.getValue
import kotlin.jvm.java
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth
    private var guestName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val progress = findViewById<ProgressBar>(R.id.progressAuth)
        val roomNameInput = findViewById<TextInputEditText>(R.id.inputRoomName)
        val roomIdInput = findViewById<TextInputEditText>(R.id.inputRoomId)
        val createRoomButton = findViewById<Button>(R.id.btnCreateRoom)
        val joinByIdButton = findViewById<Button>(R.id.btnJoinById)
        val roomListButton = findViewById<Button>(R.id.btnOpenRoomList)
        val serverUrlInput = findViewById<TextInputEditText>(R.id.inputServerUrl)
        val findPartnerButton = findViewById<Button>(R.id.btnFindPartner)

        fun setUiEnabled(enabled: Boolean) {
            createRoomButton.isEnabled = enabled
            joinByIdButton.isEnabled = enabled
            roomListButton.isEnabled = enabled
            findPartnerButton.isEnabled = enabled
            progress.visibility = if (enabled) View.GONE else View.VISIBLE
        }

        setUiEnabled(false)

        val app = FirebaseApp.initializeApp(this)
        if (app == null) {
            Toast.makeText(
                this,
                "Firebase не настроен. Добавьте app/google-services.json",
                Toast.LENGTH_LONG
            ).show()
            progress.visibility = View.GONE
            return
        }

        auth = FirebaseAuth.getInstance()

        if (!isNetworkAvailable()) {
            Toast.makeText(this, "Нет подключения к интернету", Toast.LENGTH_LONG).show()
        }

        val currentUser = auth.currentUser
        if (currentUser == null) {
            auth.signInAnonymously()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        guestName = generateGuestName()
                        setUiEnabled(true)
                    } else {
                        Toast.makeText(this, "Auth failed: ${task.exception?.localizedMessage}", Toast.LENGTH_LONG).show()
                        setUiEnabled(true)
                    }
                }
        } else {
            guestName = generateGuestName()
            setUiEnabled(true)
        }

        createRoomButton.setOnClickListener {
            val name = roomNameInput.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(this, "Введите название комнаты", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (name.length > 50) {
                Toast.makeText(this, "Название слишком длинное (макс 50)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isNetworkAvailable()) {
                Toast.makeText(this, "Нет интернета", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val db = FirebaseDatabase.getInstance().reference
            val roomRef = db.child("rooms").push()
            val roomId = roomRef.key
            if (roomId == null) {
                Toast.makeText(this, "Не удалось создать комнату", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val createdAt = System.currentTimeMillis()
            val meta = RoomMeta(name = name, createdAt = createdAt)

            setUiEnabled(false)
            roomRef.child("meta").setValue(meta)
                .addOnSuccessListener {
                    setUiEnabled(true)
                    // Show share dialog with Room ID
                    MaterialAlertDialogBuilder(this)
                        .setTitle("Комната создана")
                        .setMessage("ID: $roomId\nПоделитесь этим ID для входа")
                        .setPositiveButton("Скопировать") { d, _ ->
                            copyToClipboard("roomId", roomId)
                            d.dismiss()
                            openChat(roomId, name)
                        }
                        .setNegativeButton("Открыть чат") { d, _ ->
                            d.dismiss()
                            openChat(roomId, name)
                        }
                        .show()
                }
                .addOnFailureListener {
                    setUiEnabled(true)
                    Toast.makeText(this, "Ошибка создания комнаты", Toast.LENGTH_SHORT).show()
                }
        }

        joinByIdButton.setOnClickListener {
            val id = roomIdInput.text?.toString()?.trim().orEmpty()
            if (id.isEmpty()) {
                Toast.makeText(this, "Введите ID комнаты", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isNetworkAvailable()) {
                Toast.makeText(this, "Нет интернета", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            setUiEnabled(false)
            FirebaseDatabase.getInstance().reference
                .child("rooms").child(id).child("meta")
                .addListenerForSingleValueEvent(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        setUiEnabled(true)
                        val meta = snapshot.getValue(RoomMeta::class.java)
                        if (meta == null) {
                            Toast.makeText(
                                this@MainActivity,
                                "Комната не найдена",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            openChat(id, meta.name)
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        setUiEnabled(true)
                        Toast.makeText(
                            this@MainActivity,
                            "Ошибка: ${error.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                })
        }

        findPartnerButton.setOnClickListener {
            val url = serverUrlInput.text?.toString()?.trim().orEmpty()
            if (!url.startsWith("ws://") && !url.startsWith("wss://")) {
                Toast.makeText(this, "Укажите корректный ws:// или wss:// адрес", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, PairChatActivity::class.java)
            intent.putExtra(PairChatActivity.EXTRA_WS_URL, url)
            intent.putExtra(PairChatActivity.EXTRA_NICKNAME, guestName.ifBlank { generateGuestName() })
            startActivity(intent)
        }

        roomListButton.setOnClickListener {
            startActivity(Intent(this, RoomListActivity::class.java))
        }
    }

    private fun openChat(roomId: String, name: String) {
        val intent = Intent(this, ChatActivity::class.java)
        intent.putExtra(ChatActivity.EXTRA_ROOM_ID, roomId)
        intent.putExtra(ChatActivity.EXTRA_ROOM_NAME, name)
        intent.putExtra(ChatActivity.EXTRA_NICKNAME, guestName)
        startActivity(intent)
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show()
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val nw = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(nw) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun generateGuestName(): String {
        val number = Random.nextInt(1000, 9999)
        return "Гость #$number"
    }
}

// Data model for room meta
data class RoomMeta(
    val name: String = "",
    val createdAt: Long = 0L
)