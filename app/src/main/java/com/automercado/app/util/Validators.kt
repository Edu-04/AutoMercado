package com.automercado.app.util

import android.util.Patterns

/**
 * Reglas de validación pedidas en el enunciado:
 *  - Correo: formato válido de email.
 *  - Contraseña: longitud mínima 8, alfanumérica (al menos una letra y un número).
 *  - Nombre completo: longitud mínima 7.
 */
object Validators {

    fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    fun isValidPassword(password: String): Boolean {
        if (password.length < 8) return false
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val isAlphanumeric = password.all { it.isLetterOrDigit() }
        return hasLetter && hasDigit && isAlphanumeric
    }

    fun isValidName(name: String): Boolean = name.trim().length >= 7
}
