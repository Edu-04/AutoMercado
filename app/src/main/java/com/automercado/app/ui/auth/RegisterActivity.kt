package com.automercado.app.ui.auth

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityRegisterBinding
import com.automercado.app.util.Validators
import kotlinx.coroutines.launch

/**
 * Punto 4: registro con correo, nombre completo, contraseña y confirmar
 * contraseña, con sus validaciones.
 * Punto 5: el nuevo usuario se guarda en Firestore (remoto) y en
 * SQLite/Room (local) vía AppRepository.register().
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var repository: AppRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = AppRepository(this)

        binding.btnRegister.setOnClickListener { attemptRegister() }
        binding.tvGoLogin.setOnClickListener { finish() }
    }

    private fun attemptRegister() {
        val nombre = binding.etNombre.text.toString()
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()
        val confirm = binding.etConfirmPassword.text.toString()

        if (!Validators.isValidName(nombre)) {
            showError("El nombre debe tener al menos 7 caracteres.")
            return
        }
        if (!Validators.isValidEmail(email)) {
            showError("Ingresa un correo electrónico válido.")
            return
        }
        if (!Validators.isValidPassword(password)) {
            showError("La contraseña debe tener al menos 8 caracteres alfanuméricos.")
            return
        }
        if (password != confirm) {
            showError("Las contraseñas no coinciden.")
            return
        }
        hideError()
        binding.btnRegister.isEnabled = false

        lifecycleScope.launch {
            val result = repository.register(email, nombre, password)
            binding.btnRegister.isEnabled = true
            if (result.success) {
                android.widget.Toast.makeText(this@RegisterActivity, result.message, android.widget.Toast.LENGTH_LONG).show()
                finish()
            } else {
                showError(result.message)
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
