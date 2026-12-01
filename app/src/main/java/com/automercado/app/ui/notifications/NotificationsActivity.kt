package com.automercado.app.ui.notifications

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.data.ChatSummary
import com.automercado.app.data.ChatSync
import com.automercado.app.ui.chat.ChatActivity
import com.google.firebase.firestore.ListenerRegistration
import com.automercado.app.databinding.ActivityNotificationsBinding
import com.automercado.app.ui.product.ProductDetailActivity
import com.automercado.app.util.Catalog
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Campana: últimos productos publicados por otros usuarios. */
class NotificationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val session = SessionManager(this)
        val me = session.loggedInEmail

        lifecycleScope.launch {
            products = AppRepository(this@NotificationsActivity)
                .observeAllRepuestos().first()
                .filter { it.ownerEmail != me }
                .take(30)
            session.lastSeenNotif = System.currentTimeMillis()
            render()
        }

        if (me != null) {
            chatListener = ChatSync.listenChats(me) { list ->
                unread = list.filter { it.unread }
                render()
            }
        }
    }

    override fun onDestroy() {
        chatListener?.remove()
        super.onDestroy()
    }

    private var products: List<com.automercado.app.data.RepuestoEntity> = emptyList()
    private var unread: List<ChatSummary> = emptyList()
    private var chatListener: ListenerRegistration? = null

    /** Primero los mensajes sin leer, luego los productos nuevos. */
    private fun render() {
        if (products.isEmpty() && unread.isEmpty()) {
            binding.tvEmpty.visibility = View.VISIBLE
            binding.lvNotifs.adapter = null
            return
        }
        binding.tvEmpty.visibility = View.GONE
        val lines = unread.map {
            "💬  Mensaje nuevo de ${it.otherName}\n${it.productName}: ${it.lastMessage}"
        } + products.map {
            val ago = DateUtils.getRelativeTimeSpanString(
                it.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            )
            "🆕  Nuevo: ${it.nombre} · ${Catalog.price(it.precio)}\n" +
                "Por ${it.ownerName.ifBlank { "un vendedor" }} · $ago"
        }
        binding.lvNotifs.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, lines)
        binding.lvNotifs.setOnItemClickListener { _, _, position, _ ->
            if (position < unread.size) {
                val c = unread[position]
                startActivity(
                    Intent(this, ChatActivity::class.java)
                        .putExtra(ChatActivity.EXTRA_CHAT_ID, c.id)
                        .putExtra(ChatActivity.EXTRA_TITLE, c.otherName)
                        .putExtra(ChatActivity.EXTRA_OTHER, c.otherEmail)
                        .putExtra(ChatActivity.EXTRA_PRODUCT, c.productName)
                )
            } else {
                startActivity(
                    Intent(this, ProductDetailActivity::class.java)
                        .putExtra(ProductDetailActivity.EXTRA_ID, products[position - unread.size].id)
                )
            }
        }
    }
}
