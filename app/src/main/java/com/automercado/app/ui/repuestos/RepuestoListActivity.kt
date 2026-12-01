package com.automercado.app.ui.repuestos

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.automercado.app.data.AppRepository
import com.automercado.app.data.RepuestoEntity
import com.automercado.app.databinding.ActivityRepuestoListBinding
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Punto 8: pantalla principal del CRUD de repuestos (listar + ir a crear/editar/eliminar). */
class RepuestoListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRepuestoListBinding
    private lateinit var repository: AppRepository
    private lateinit var session: SessionManager
    private lateinit var adapter: RepuestoAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRepuestoListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        repository = AppRepository(this)
        session = SessionManager(this)

        adapter = RepuestoAdapter(
            onEdit = { openForm(it.id) },
            onDelete = { confirmDelete(it) },
            onSold = { item -> lifecycleScope.launch { repository.setVendido(item.id, !item.vendido) } }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        binding.btnAdd.setOnClickListener { openForm(null) }

        val email = session.loggedInEmail ?: run { finish(); return }
        repository.observeMisRepuestos(email)
            .onEach { list ->
                adapter.submitList(list)
                binding.tvEmpty.visibility = if (list.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            }
            .launchIn(lifecycleScope)
    }

    private fun openForm(id: String?) {
        val intent = Intent(this, RepuestoFormActivity::class.java)
        if (id != null) intent.putExtra(RepuestoFormActivity.EXTRA_ID, id)
        startActivity(intent)
    }

    private fun confirmDelete(item: RepuestoEntity) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar repuesto")
            .setMessage("¿Seguro que deseas eliminar \"${item.nombre}\"?")
            .setPositiveButton("Eliminar") { _, _ ->
                lifecycleScope.launch { repository.deleteRepuesto(item.id) }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
