package com.automercado.app.util

import java.security.MessageDigest

/** Hash simple (SHA-256) solo para no guardar contraseñas en texto plano en este proyecto académico. */
object PasswordUtil {
    fun hash(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
