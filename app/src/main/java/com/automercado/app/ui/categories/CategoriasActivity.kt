package com.automercado.app.ui.categories

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.automercado.app.databinding.ActivityCategoriasBinding
import com.automercado.app.databinding.ItemCategoriaBinding
import com.automercado.app.util.Catalog

/** Pantalla de categorías: al tocar una, Inicio se filtra por ella. */
class CategoriasActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityCategoriasBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val items = listOf("Todos") + Catalog.categorias
        binding.rvCategorias.layoutManager = GridLayoutManager(this, 2)
        binding.rvCategorias.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val b = ItemCategoriaBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                return object : RecyclerView.ViewHolder(b.root) {}
            }

            override fun getItemCount() = items.size

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val b = ItemCategoriaBinding.bind(holder.itemView)
                val cat = items[position]
                b.tvEmoji.text = if (cat == "Todos") "▦" else Catalog.emoji(cat)
                b.tvName.text = cat
                b.root.setOnClickListener {
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_CATEGORY, cat))
                    finish()
                }
            }
        }
    }

    companion object {
        const val EXTRA_CATEGORY = "extra_category"
    }
}
