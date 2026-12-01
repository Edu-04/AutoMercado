package com.automercado.app.ui.favorites

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityFavoritosBinding
import com.automercado.app.ui.home.ProductoAdapter
import com.automercado.app.ui.product.ProductDetailActivity
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Productos que el usuario guardó con el corazón. */
class FavoritosActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityFavoritosBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val me = SessionManager(this).loggedInEmail ?: run { finish(); return }
        val adapter = ProductoAdapter { item ->
            startActivity(
                Intent(this, ProductDetailActivity::class.java)
                    .putExtra(ProductDetailActivity.EXTRA_ID, item.id)
            )
        }
        binding.rvFavoritos.layoutManager = GridLayoutManager(this, 2)
        binding.rvFavoritos.adapter = adapter

        AppRepository(this).observeFavoritos(me)
            .onEach { list ->
                adapter.submitList(list)
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
            .launchIn(lifecycleScope)
    }
}
