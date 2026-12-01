package com.automercado.app.ui.chat

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.automercado.app.data.ChatSync
import com.automercado.app.databinding.ActivityChatBinding
import com.automercado.app.util.SessionManager
import com.google.firebase.firestore.ListenerRegistration

/** Conversación entre comprador y vendedor sobre un producto. */
class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private lateinit var chatId: String
    private lateinit var me: String
    private var other: String = ""
    private lateinit var adapter: MessageAdapter
    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: run { finish(); return }
        me = SessionManager(this).loggedInEmail ?: run { finish(); return }
        other = intent.getStringExtra(EXTRA_OTHER) ?: ""
        supportActionBar?.title = intent.getStringExtra(EXTRA_TITLE) ?: "Chat"
        supportActionBar?.subtitle = intent.getStringExtra(EXTRA_PRODUCT)

        adapter = MessageAdapter(me)
        val lm = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.rvMessages.layoutManager = lm
        binding.rvMessages.adapter = adapter

        binding.btnSend.setOnClickListener {
            val text = binding.etMessage.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            ChatSync.sendMessage(chatId, me, other, text)
            binding.etMessage.setText("")
        }
    }

    override fun onStart() {
        super.onStart()
        listener = ChatSync.listenMessages(chatId) { list ->
            adapter.submitList(list) {
                adapter.notifyDataSetChanged()   // refresca la etiqueta "Visto"
                if (list.isNotEmpty()) binding.rvMessages.scrollToPosition(list.size - 1)
            }
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            // Al ver los mensajes del otro, quedan marcados como "Visto" para él.
            val unseen = list.filter { it.sender != me && !it.seen }.map { it.id }
            if (unseen.isNotEmpty()) ChatSync.markSeen(chatId, unseen)
        }
    }

    override fun onStop() {
        listener?.remove()
        listener = null
        super.onStop()
    }

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_OTHER = "extra_other"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_PRODUCT = "extra_product"
    }
}
