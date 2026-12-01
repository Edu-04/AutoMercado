package com.automercado.app.ui.chat

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.automercado.app.R
import com.automercado.app.data.ChatMessage
import com.automercado.app.databinding.ItemMessageBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Burbujas del chat: mías a la derecha (azul), del otro a la izquierda (blanco). */
class MessageAdapter(private val myEmail: String) :
    ListAdapter<ChatMessage, MessageAdapter.VH>(DIFF) {

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemMessageBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(m: ChatMessage) {
            val mine = m.sender == myEmail
            val ctx = b.root.context
            b.tvText.text = m.text
            // "Visto" solo en mi último mensaje y solo si el otro ya lo vio.
            val lastMine = currentList.lastOrNull { it.sender == myEmail }
            val seenLabel = if (mine && m.seen && lastMine?.id == m.id) "  ✓✓ Visto" else ""
            b.tvTime.text = timeFormat.format(Date(m.timestamp)) + seenLabel
            val lp = b.bubble.layoutParams as FrameLayout.LayoutParams
            lp.gravity = if (mine) android.view.Gravity.END else android.view.Gravity.START
            b.bubble.layoutParams = lp
            b.bubble.setBackgroundResource(if (mine) R.drawable.bg_bubble_me else R.drawable.bg_bubble_other)
            b.tvText.setTextColor(ContextCompat.getColor(ctx, if (mine) R.color.white else R.color.navy_dark))
            b.tvTime.setTextColor(ContextCompat.getColor(ctx, if (mine) R.color.border else R.color.gray_text))
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ChatMessage>() {
            override fun areItemsTheSame(a: ChatMessage, b: ChatMessage) = a.id == b.id
            override fun areContentsTheSame(a: ChatMessage, b: ChatMessage) = a == b
        }
    }
}
