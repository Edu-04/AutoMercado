package com.automercado.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Producto (repuesto o accesorio) publicado en el marketplace.
 * Se guarda en Room (local) y en Firestore (nube). `pendingSync` marca los cambios
 * que aún no se han subido (sin internet) para reintentarlos después.
 */
@Entity(tableName = "repuestos")
data class RepuestoEntity(
    @PrimaryKey val id: String,
    val nombre: String,
    val categoria: String,
    val precio: Double,
    val estado: String,
    val descripcion: String,
    /** Marca y modelo del vehículo al que pertenece el repuesto. */
    val marca: String = "",
    val modelo: String = "",
    val ownerEmail: String,
    val ownerName: String = "",
    /** Fotos en Base64 separadas por "|" (máx. 3). */
    val fotos: String = "",
    /** Ubicación APROXIMADA (difuminada ~1 km); null si el vendedor no activó la ubicación. */
    val lat: Double? = null,
    val lng: Double? = null,
    /** Municipio donde se publicó (ej. "Apopa"); no es la ubicación exacta. */
    val lugar: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    /** Publicación marcada como vendida. */
    val vendido: Boolean = false,
    /** Veces que otros usuarios abrieron la publicación. */
    val vistas: Int = 0,
    val pendingSync: Boolean = false,
    val deleted: Boolean = false
)
