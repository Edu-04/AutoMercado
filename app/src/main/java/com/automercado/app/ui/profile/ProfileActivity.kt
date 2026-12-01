package com.automercado.app.ui.profile

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityProfileBinding
import com.automercado.app.util.SessionManager
import com.automercado.app.util.Validators
import kotlinx.coroutines.launch

/**
 * Punto 6/7: ver y actualizar nombre y contraseña del usuario (pide
 * confirmación antes de guardar), sincronizando en nube y local.
 * Punto 9: botón para reintentar la sincronización de cambios pendientes
 * (de perfil y de repuestos) cuando antes no hubo internet.
 */
class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var repository: AppRepository
    private lateinit var session: SessionManager
    private var userEmail: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        repository = AppRepository(this)
        session = SessionManager(this)
        userEmail = session.loggedInEmail ?: run { finish(); return }

        binding.tvEmail.text = userEmail

        lifecycleScope.launch {
            repository.getUser(userEmail)?.let { binding.etNombre.setText(it.nombre) }
        }

        binding.btnSave.setOnClickListener { confirmAndSave() }
        binding.btnSync.setOnClickListener { syncNow() }
        binding.btnMine.setOnClickListener {
            startActivity(android.content.Intent(this, com.automercado.app.ui.repuestos.RepuestoListActivity::class.java))
        }
        binding.btnFavs.setOnClickListener {
            startActivity(android.content.Intent(this, com.automercado.app.ui.favorites.FavoritosActivity::class.java))
        }
        binding.btnLogout.setOnClickListener {
            session.logout()
            startActivity(
                android.content.Intent(this, com.automercado.app.ui.home.HomeActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }

        refreshSyncStatus()
    }

    private fun confirmAndSave() {
        val nombre = binding.etNombre.text.toString()
        val nuevaPassword = binding.etNuevaPassword.text.toString()

        if (!Validators.isValidName(nombre)) {
            showError("El nombre debe tener al menos 7 caracteres.")
            return
        }
        if (nuevaPassword.isNotBlank() && !Validators.isValidPassword(nuevaPassword)) {
            showError("La nueva contraseña debe tener al menos 8 caracteres alfanuméricos.")
            return
        }
        hideError()

        // "solicitando confirmación" (punto 6)
        AlertDialog.Builder(this)
            .setTitle("Confirmar cambios")
            .setMessage("¿Deseas actualizar tu perfil con estos datos?")
            .setPositiveButton("Sí, actualizar") { _, _ -> saveProfile(nombre, nuevaPassword) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun saveProfile(nombre: String, nuevaPassword: String) {
        binding.btnSave.isEnabled = false
        lifecycleScope.launch {
            val result = repository.updateProfile(
                userEmail, nombre, nuevaPassword.ifBlank { null }
            )
            binding.btnSave.isEnabled = true
            binding.etNuevaPassword.setText("")
            android.widget.Toast.makeText(this@ProfileActivity, result.message, android.widget.Toast.LENGTH_LONG).show()
            refreshSyncStatus()
        }
    }

    private fun syncNow() {
        binding.btnSync.isEnabled = false
        binding.tvSyncStatus.text = "Sincronizando..."
        lifecycleScope.launch {
            val result = repository.syncPendingChanges()
            binding.btnSync.isEnabled = true
            binding.tvSyncStatus.text =
                "Sincronizados: ${result.usersSynced} perfil(es), ${result.repuestosSynced} repuesto(s). " +
                    if (result.stillPending > 0) "Pendientes: ${result.stillPending} (sin internet o Firebase no configurado)."
                    else "No quedan cambios pendientes."
        }
    }

    private fun refreshSyncStatus() {
        lifecycleScope.launch {
            val result = repository.syncPendingChanges()
            binding.tvSyncStatus.text = if (result.stillPending > 0) {
                "Tienes ${result.stillPending} cambio(s) pendientes de sincronizar."
            } else {
                "Todo sincronizado con la nube."
            }
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = android.view.View.VISIBLE
    }

    private fun hideError() {
        binding.tvError.visibility = android.view.View.GONE
    }
}
