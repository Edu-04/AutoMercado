package com.automercado.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityRecuperarBinding
import com.automercado.app.util.Validators
import kotlinx.coroutines.launch

/** Recuperar contraseña: se verifica correo + nombre registrado y se define una nueva. */
class RecuperarActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecuperarBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecuperarBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnReset.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val nombre = binding.etNombre.text.toString()
            val pass = binding.etPassword.text.toString()
            val confirm = binding.etConfirm.text.toString()
            when {
                !Validators.isValidEmail(email) -> error("Escribe un correo válido.")
                !Validators.isValidName(nombre) -> error("Escribe tu nombre completo (mínimo 7 caracteres).")
                !Validators.isValidPassword(pass) -> error("La contraseña debe tener 8 o más caracteres, solo letras y números, con al menos una letra y un número.")
                pass != confirm -> error("Las contraseñas no coinciden.")
                else -> {
                    binding.tvError.visibility = View.GONE
                    binding.btnReset.isEnabled = false
                    lifecycleScope.launch {
                        val r = AppRepository(this@RecuperarActivity).resetPassword(email, nombre, pass)
                        binding.btnReset.isEnabled = true
                        if (r.success) {
                            Toast.makeText(this@RecuperarActivity, r.message, Toast.LENGTH_LONG).show()
                            finish()
                        } else {
                            error(r.message)
                        }
                    }
                }
            }
        }
    }

    private fun error(msg: String) {
        binding.tvError.text = msg
        binding.tvError.visibility = View.VISIBLE
    }
}
