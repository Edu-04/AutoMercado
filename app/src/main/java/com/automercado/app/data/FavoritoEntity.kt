package com.automercado.app.data

import androidx.room.Entity

/** Producto guardado como favorito por un usuario (se guarda en el dispositivo). */
@Entity(tableName = "favoritos", primaryKeys = ["userEmail", "repuestoId"])
data class FavoritoEntity(
    val userEmail: String,
    val repuestoId: String
)
