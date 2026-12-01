package com.automercado.app.ui.product

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.data.ChatSync
import com.automercado.app.ui.auth.LoginActivity
import com.automercado.app.ui.chat.ChatActivity
import com.automercado.app.ui.seller.SellerProfileActivity
import com.automercado.app.util.LocationHelper
import com.automercado.app.databinding.ActivityProductDetailBinding
import com.automercado.app.ui.repuestos.RepuestoFormActivity
import com.automercado.app.util.Catalog
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.launch

/** Detalle de un producto publicado, con botón para contactar al vendedor por correo. */
class ProductDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private lateinit var session: SessionManager
    private lateinit var repository: AppRepository
    private var counted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val id = intent.getStringExtra(EXTRA_ID) ?: run { finish(); return }
        session = SessionManager(this)
        repository = AppRepository(this)
        val me = session.loggedInEmail

        lifecycleScope.launch {
            val r = repository.getRepuesto(id)
            if (r == null) {
                Toast.makeText(this@ProductDetailActivity, "Este producto ya no está disponible.", Toast.LENGTH_LONG).show()
                finish()
                return@launch
            }
            binding.tvEmoji.text = Catalog.emoji(r.categoria)
            val fotos = com.automercado.app.util.ImageUtil.split(r.fotos)
            if (fotos.isNotEmpty()) {
                val w = resources.displayMetrics.widthPixels
                val h = (240 * resources.displayMetrics.density).toInt()
                fotos.forEach { f ->
                    val bmp = com.automercado.app.util.ImageUtil.bitmapFrom(f, w) ?: return@forEach
                    binding.llFotos.addView(android.widget.ImageView(this@ProductDetailActivity).apply {
                        layoutParams = android.widget.LinearLayout.LayoutParams(w, h)
                        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                        setImageBitmap(bmp)
                    })
                }
                if (binding.llFotos.childCount > 0) {
                    binding.svFotos.visibility = android.view.View.VISIBLE
                    binding.tvEmoji.visibility = android.view.View.GONE
                    if (binding.llFotos.childCount > 1) {
                        binding.tvFotoCount.visibility = android.view.View.VISIBLE
                        binding.tvFotoCount.text = "📷 ${binding.llFotos.childCount} fotos · desliza ›"
                    }
                }
            }
            binding.tvEstado.text = if (r.vendido) "${r.estado} · VENDIDO" else r.estado
            binding.tvNombre.text = r.nombre
            binding.tvPrecio.text = Catalog.price(r.precio)
            val ago = DateUtils.getRelativeTimeSpanString(
                r.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            )
            val ulat = session.lastLat; val ulng = session.lastLng
            val lugarTxt = if (r.lugar.isNotBlank()) r.lugar else "aproximada"
            val dist = if (ulat != null && ulng != null && r.lat != null && r.lng != null)
                "\n📍 Ubicación: $lugarTxt, " + LocationHelper.formatKm(LocationHelper.distanceKm(ulat, ulng, r.lat, r.lng)) + " de ti"
            else if (r.lat != null) "\n📍 Ubicación: $lugarTxt (a menos de 1 km del vendedor)" else ""
            val vehiculo = listOf(r.marca, r.modelo).filter { it.isNotBlank() }.joinToString(" ")
            val vehiculoTxt = if (vehiculo.isNotBlank()) " · $vehiculo" else ""
            binding.tvMeta.text = "${r.categoria}$vehiculoTxt · publicado $ago\n👁 ${r.vistas} vistas$dist"
            binding.tvDescripcion.text = r.descripcion.ifBlank { "El vendedor no agregó descripción." }
            binding.tvSeller.text = r.ownerName.ifBlank { r.ownerEmail }

            val isOwner = me != null && me == r.ownerEmail

            // Contador de vistas: solo cuenta cuando mira otra persona (una vez por apertura).
            if (!isOwner && !counted) {
                counted = true
                repository.registerView(r.id)
            }

            // Favoritos (corazón)
            if (me != null) {
                var fav = repository.isFavorito(me, r.id)
                binding.tvFav.text = if (fav) "♥" else "♡"
                binding.tvFav.setOnClickListener {
                    lifecycleScope.launch {
                        fav = repository.toggleFavorito(me, r.id)
                        binding.tvFav.text = if (fav) "♥" else "♡"
                        Toast.makeText(this@ProductDetailActivity,
                            if (fav) "Guardado en favoritos" else "Quitado de favoritos", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                binding.tvFav.setOnClickListener {
                    Toast.makeText(this@ProductDetailActivity, "Inicia sesión para guardar favoritos", Toast.LENGTH_SHORT).show()
                }
            }

            // Perfil del vendedor
            binding.cardSeller.setOnClickListener {
                startActivity(
                    Intent(this@ProductDetailActivity, SellerProfileActivity::class.java)
                        .putExtra(SellerProfileActivity.EXTRA_EMAIL, r.ownerEmail)
                        .putExtra(SellerProfileActivity.EXTRA_NAME, r.ownerName.ifBlank { r.ownerEmail })
                )
            }
            if (isOwner) {
                binding.btnEdit.visibility = android.view.View.VISIBLE
                binding.btnContact.visibility = android.view.View.GONE
                binding.btnSold.visibility = android.view.View.VISIBLE
                binding.btnSold.text = if (r.vendido) "Volver a publicar" else "Marcar vendida"
                binding.btnSold.setOnClickListener {
                    lifecycleScope.launch {
                        repository.setVendido(r.id, !r.vendido)
                        Toast.makeText(this@ProductDetailActivity,
                            if (r.vendido) "Publicación activa de nuevo" else "Marcada como vendida",
                            Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
                binding.btnEdit.setOnClickListener {
                    startActivity(
                        Intent(this@ProductDetailActivity, RepuestoFormActivity::class.java)
                            .putExtra(RepuestoFormActivity.EXTRA_ID, r.id)
                    )
                }
            } else {
                binding.btnContact.setOnClickListener {
                    val buyer = session.loggedInEmail
                    if (buyer == null) {
                        Toast.makeText(this@ProductDetailActivity, "Inicia sesión para chatear con el vendedor", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this@ProductDetailActivity, LoginActivity::class.java))
                        return@setOnClickListener
                    }
                    lifecycleScope.launch {
                        val buyerName = repository.getUser(buyer)?.nombre ?: ""
                        val chatId = ChatSync.ensureChat(r, buyer, buyerName)
                        startActivity(
                            Intent(this@ProductDetailActivity, ChatActivity::class.java)
                                .putExtra(ChatActivity.EXTRA_CHAT_ID, chatId)
                                .putExtra(ChatActivity.EXTRA_TITLE, r.ownerName.ifBlank { r.ownerEmail })
                                .putExtra(ChatActivity.EXTRA_OTHER, r.ownerEmail)
                                .putExtra(ChatActivity.EXTRA_PRODUCT, r.nombre)
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_ID = "extra_product_id"
    }
}
