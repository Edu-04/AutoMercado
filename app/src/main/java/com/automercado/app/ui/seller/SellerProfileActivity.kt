package com.automercado.app.ui.seller

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.automercado.app.data.AppRepository
import com.automercado.app.data.ChatSync
import com.automercado.app.data.RepuestoEntity
import com.automercado.app.databinding.ActivitySellerProfileBinding
import com.automercado.app.ui.auth.LoginActivity
import com.automercado.app.ui.chat.ChatActivity
import com.automercado.app.ui.home.ProductoAdapter
import com.automercado.app.ui.product.ProductDetailActivity
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Perfil del vendedor: su nombre, sus publicaciones activas y botón para escribirle. */
class SellerProfileActivity : AppCompatActivity() {

    private var items: List<RepuestoEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySellerProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val email = intent.getStringExtra(EXTRA_EMAIL) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: email
        val me = SessionManager(this).loggedInEmail
        val repository = AppRepository(this)

        binding.tvName.text = name
        binding.tvInitials.text = name.trim().split(" ").filter { it.isNotBlank() }
            .take(2).joinToString("") { it.first().uppercase() }

        val adapter = ProductoAdapter { item ->
            startActivity(
                Intent(this, ProductDetailActivity::class.java)
                    .putExtra(ProductDetailActivity.EXTRA_ID, item.id)
            )
        }
        binding.rvProductos.layoutManager = GridLayoutManager(this, 2)
        binding.rvProductos.adapter = adapter

        repository.observeVendedor(email)
            .onEach { list ->
                items = list
                adapter.submitList(list)
                binding.tvCount.text = "${list.size} publicación(es) activa(s)"
                binding.btnMessage.visibility =
                    if (list.isNotEmpty() && me != email) View.VISIBLE else View.GONE
            }
            .launchIn(lifecycleScope)

        binding.btnMessage.setOnClickListener {
            if (me == null) {
                startActivity(Intent(this, LoginActivity::class.java))
                return@setOnClickListener
            }
            val product = items.firstOrNull() ?: return@setOnClickListener
            lifecycleScope.launch {
                val buyerName = repository.getUser(me)?.nombre ?: ""
                val chatId = ChatSync.ensureChat(product, me, buyerName)
                startActivity(
                    Intent(this@SellerProfileActivity, ChatActivity::class.java)
                        .putExtra(ChatActivity.EXTRA_CHAT_ID, chatId)
                        .putExtra(ChatActivity.EXTRA_TITLE, name)
                        .putExtra(ChatActivity.EXTRA_OTHER, email)
                        .putExtra(ChatActivity.EXTRA_PRODUCT, product.nombre)
                )
            }
        }
    }

    companion object {
        const val EXTRA_EMAIL = "extra_seller_email"
        const val EXTRA_NAME = "extra_seller_name"
    }
}
