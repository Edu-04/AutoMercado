package com.automercado.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityLoginBinding
import com.automercado.app.ui.home.HomeActivity
import com.automercado.app.util.SessionManager
import com.automercado.app.util.Validators
import kotlinx.coroutines.launch

/**
 * Punto 2: valida correo (formato email) y contraseña (>= 8, alfanumérica).
 * Punto 3: checkbox "Recordar mis datos" guardado con SharedPreferences.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var repository: AppRepository
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = AppRepository(this)
        session = SessionManager(this)

        if (session.isRemembered) {
            binding.etEmail.setText(session.rememberedEmail)
            binding.etPassword.setText(session.rememberedPassword)
            binding.cbRemember.isChecked = true
        }

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.tvForgot.setOnClickListener {
            startActivity(android.content.Intent(this, com.automercado.app.ui.auth.RecuperarActivity::class.java))
        }
        binding.tvGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        binding.tvSkip.setOnClickListener { finish() }
    }

    private fun attemptLogin() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()

        if (!Validators.isValidEmail(email)) {
            showError("Ingresa un correo electrónico válido.")
            return
        }
        if (!Validators.isValidPassword(password)) {
            showError("La contraseña debe tener al menos 8 caracteres alfanuméricos.")
            return
        }
        hideError()
        binding.btnLogin.isEnabled = false

        lifecycleScope.launch {
            val result = repository.login(email, password)
            binding.btnLogin.isEnabled = true
            if (result.success) {
                if (binding.cbRemember.isChecked) {
                    session.saveRemembered(email, password)
                } else {
                    session.clearRemembered()
                }
                session.loggedInEmail = email.lowercase()
                startActivity(
                    Intent(this@LoginActivity, HomeActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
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
