package com.automercado.app.ui.chat

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.automercado.app.data.ChatSummary
import com.automercado.app.data.ChatSync
import com.automercado.app.databinding.ActivityChatListBinding
import com.automercado.app.databinding.ItemChatBinding
import com.automercado.app.util.SessionManager
import com.google.firebase.firestore.ListenerRegistration

/** Bandeja de conversaciones del usuario (como comprador o como vendedor). */
class ChatListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatListBinding
    private lateinit var me: String
    private var listener: ListenerRegistration? = null

    private val adapter = ChatAdapter { chat ->
        startActivity(
            Intent(this, ChatActivity::class.java)
                .putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id)
                .putExtra(ChatActivity.EXTRA_TITLE, chat.otherName)
                .putExtra(ChatActivity.EXTRA_OTHER, chat.otherEmail)
                .putExtra(ChatActivity.EXTRA_PRODUCT, chat.productName)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        me = SessionManager(this).loggedInEmail ?: run { finish(); return }
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter
    }

    override fun onStart() {
        super.onStart()
        listener = ChatSync.listenChats(me) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onStop() {
        listener?.remove()
        listener = null
        super.onStop()
    }

    private class ChatAdapter(private val onClick: (ChatSummary) -> Unit) :
        ListAdapter<ChatSummary, ChatAdapter.VH>(DIFF) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(private val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(c: ChatSummary) {
                b.tvName.text = c.otherName
                b.tvProduct.text = "📦 ${c.productName}"
                b.tvLast.text = c.lastMessage
                b.tvLast.setTypeface(null, if (c.unread) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                b.dotUnread.visibility = if (c.unread) View.VISIBLE else View.GONE
                b.tvTime.text = DateUtils.getRelativeTimeSpanString(
                    c.lastTimestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
                )
                b.root.setOnClickListener { onClick(c) }
            }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<ChatSummary>() {
                override fun areItemsTheSame(a: ChatSummary, b: ChatSummary) = a.id == b.id
                override fun areContentsTheSame(a: ChatSummary, b: ChatSummary) = a == b
            }
        }
    }
}
