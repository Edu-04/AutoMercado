package com.automercado.app.ui.repuestos

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.automercado.app.R
import com.automercado.app.data.RepuestoEntity
import com.automercado.app.databinding.ItemRepuestoBinding

class RepuestoAdapter(
    private val onEdit: (RepuestoEntity) -> Unit,
    private val onDelete: (RepuestoEntity) -> Unit,
    private val onSold: (RepuestoEntity) -> Unit
) : ListAdapter<RepuestoEntity, RepuestoAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRepuestoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val binding: ItemRepuestoBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: RepuestoEntity) {
            binding.tvNombre.text = item.nombre
            binding.tvDetalle.text = "${com.automercado.app.util.Catalog.emoji(item.categoria)}  ${item.categoria} · ${item.estado}"
            binding.tvPrecio.text = com.automercado.app.util.Catalog.price(item.precio)

            if (item.pendingSync) {
                binding.tvSyncBadge.visibility = android.view.View.VISIBLE
                binding.tvSyncBadge.text = "Pendiente"
                binding.tvSyncBadge.setBackgroundResource(R.drawable.bg_badge_pending)
            } else {
                binding.tvSyncBadge.visibility = android.view.View.VISIBLE
                binding.tvSyncBadge.text = "Sincronizado"
                binding.tvSyncBadge.setBackgroundResource(R.drawable.bg_badge_synced)
            }

            val vehiculo = listOf(item.marca, item.modelo).filter { it.isNotBlank() }.joinToString(" ")
            if (vehiculo.isNotBlank()) binding.tvDetalle.text = binding.tvDetalle.text.toString() + " · $vehiculo"
            binding.tvStats.text = "👁 ${item.vistas} vistas  ·  " + if (item.vendido) "✅ Vendida" else "🟢 Activa"
            binding.btnSold.text = if (item.vendido) "Reactivar" else "Marcar vendida"
            binding.btnSold.setOnClickListener { onSold(item) }
            binding.btnEdit.setOnClickListener { onEdit(item) }
            binding.btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<RepuestoEntity>() {
            override fun areItemsTheSame(a: RepuestoEntity, b: RepuestoEntity) = a.id == b.id
            override fun areContentsTheSame(a: RepuestoEntity, b: RepuestoEntity) = a == b
        }
    }
}
