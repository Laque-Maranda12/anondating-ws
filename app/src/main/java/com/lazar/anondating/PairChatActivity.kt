package com.lazar.anondating

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import okhttp3.*
import okio.ByteString
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class PairChatActivity : ComponentActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var statusText: TextView

    private lateinit var adapter: MessageAdapter
    private var myUserId: String = java.util.UUID.randomUUID().toString()
    private var myNickname: String = "Гость"

    private var webSocket: WebSocket? = null
    private var matched: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pair_chat)

        val wsUrl = intent.getStringExtra(EXTRA_WS_URL).orEmpty()
        myNickname = intent.getStringExtra(EXTRA_NICKNAME) ?: "Гость"

        recyclerView = findViewById(R.id.recyclerChat)
        input = findViewById(R.id.editMessage)
        sendButton = findViewById(R.id.btnSend)
        statusText = findViewById(R.id.txtStatus)

        adapter = MessageAdapter(myUserId)
        recyclerView.adapter = adapter
        val lm = LinearLayoutManager(this)
        lm.stackFromEnd = true
        recyclerView.layoutManager = lm

        connect(wsUrl)

        sendButton.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            if (!matched) {
                Toast.makeText(this, "Идёт поиск собеседника...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val msg = JSONObject().apply {
                put("type", "message")
                put("text", text)
            }
            webSocket?.send(msg.toString())
            input.setText("")
        }
    }

    override fun onDestroy() {
        webSocket?.close(1000, "Bye")
        super.onDestroy()
    }

    private fun connect(url: String) {
        statusText.text = "Подключение..."
        val client = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                runOnUiThread { statusText.text = "Подключено. Поиск собеседника..." }
                val hello = JSONObject().apply {
                    put("type", "hello")
                    put("userId", myUserId)
                    put("name", myNickname)
                }
                ws.send(hello.toString())
                val find = JSONObject().apply { put("type", "find") }
                ws.send(find.toString())
            }

            override fun onMessage(ws: WebSocket, text: String) {
                val json = JSONObject(text)
                when (json.optString("type")) {
                    "matched" -> {
                        matched = true
                        val peer = json.optString("peerName", "Собеседник")
                        runOnUiThread { statusText.text = "Подключены: $peer" }
                    }

                    "message" -> {
                        val senderId = json.optString("senderId", "")
                        val senderName = json.optString("senderName", "")
                        val body = json.optString("text", "")
                        val ts = json.optLong("timestamp", System.currentTimeMillis())
                        val m = Message(
                            senderId = senderId,
                            senderName = senderName,
                            text = body,
                            timestamp = ts
                        )
                        runOnUiThread {
                            adapter.addMessage(m)
                            recyclerView.scrollToPosition(adapter.itemCount - 1)
                        }
                    }

                    "peer_left" -> {
                        matched = false
                        runOnUiThread {
                            statusText.text = "Собеседник отключился. Идёт новый поиск..."
                        }
                        ws.send(JSONObject().apply { put("type", "find") }.toString())
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {}

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                runOnUiThread { statusText.text = "Отключено" }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                runOnUiThread {
                    statusText.text = "Ошибка: ${t.localizedMessage}"
                    Toast.makeText(this@PairChatActivity, "Ошибка подключения", Toast.LENGTH_SHORT)
                        .show()
                }
            }
        })
    }

    companion object {
        const val EXTRA_WS_URL = "extra_ws_url"
        const val EXTRA_NICKNAME = "extra_nickname"
    }
}
