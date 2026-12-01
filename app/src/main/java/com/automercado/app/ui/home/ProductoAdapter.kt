package com.automercado.app.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.automercado.app.data.RepuestoEntity
import com.automercado.app.databinding.ItemProductoBinding
import com.automercado.app.util.Catalog

/** Tarjeta de producto de la cuadrícula principal ("Cerca de ti"). */
class ProductoAdapter(
    private val onClick: (RepuestoEntity) -> Unit
) : ListAdapter<RepuestoEntity, ProductoAdapter.VH>(DIFF) {

    private var userLat: Double? = null
    private var userLng: Double? = null

    /** Ubicación del usuario para mostrar "a X km" en cada tarjeta. */
    fun setUserLocation(lat: Double?, lng: Double?) {
        userLat = lat
        userLng = lng
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemProductoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemProductoBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: RepuestoEntity) {
            b.tvEmoji.text = Catalog.emoji(item.categoria)
            val first = com.automercado.app.util.ImageUtil.split(item.fotos).firstOrNull()
            val bmp = first?.let { com.automercado.app.util.ImageUtil.bitmapFrom(it, 400) }
            if (bmp != null) {
                b.ivFoto.setImageBitmap(bmp)
                b.ivFoto.visibility = android.view.View.VISIBLE
                b.tvEmoji.visibility = android.view.View.GONE
            } else {
                b.ivFoto.visibility = android.view.View.GONE
                b.tvEmoji.visibility = android.view.View.VISIBLE
            }
            b.tvBadge.text = item.estado
            b.tvNombre.text = item.nombre
            val seller = item.ownerName.ifBlank { "Vendedor" }
            b.tvSub.text = "${item.categoria} · $seller"
            b.tvPrecio.text = Catalog.price(item.precio)
            val ulat = userLat; val ulng = userLng
            if (ulat != null && ulng != null && item.lat != null && item.lng != null) {
                b.tvDist.text = "📍 " + com.automercado.app.util.LocationHelper.formatKm(
                    com.automercado.app.util.LocationHelper.distanceKm(ulat, ulng, item.lat, item.lng)
                )
                b.tvDist.visibility = android.view.View.VISIBLE
            } else {
                b.tvDist.visibility = android.view.View.GONE
            }
            b.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<RepuestoEntity>() {
            override fun areItemsTheSame(a: RepuestoEntity, b: RepuestoEntity) = a.id == b.id
            override fun areContentsTheSame(a: RepuestoEntity, b: RepuestoEntity) = a == b
        }
    }
}
