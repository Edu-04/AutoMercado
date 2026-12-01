package com.automercado.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Usuario registrado. Se persiste en local (Room/SQLite) y en remoto (Firestore).
 * `pendingSync` queda en true cuando un cambio no pudo subirse a la nube
 * (por ejemplo, sin conexión a internet) y debe reintentarse después
 * desde la pantalla de Perfil (punto 9 del enunciado).
 */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val email: String,
    val nombre: String,
    val passwordHash: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
)
