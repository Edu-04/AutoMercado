package com.automercado.app.util

import java.util.Locale

/** Categorías, estados y formato compartidos por todas las pantallas. */
object Catalog {
    val categorias = listOf("Motor", "Frenos", "Suspensión", "Eléctrico", "Carrocería", "Llantas", "Luces", "Audio", "Herramientas", "Accesorios")
    val estados = listOf("Nuevo", "Usado", "Como nuevo")

    fun emoji(categoria: String): String = when (categoria) {
        "Motor" -> "⚙️"
        "Frenos" -> "🛑"
        "Suspensión" -> "🔧"
        "Eléctrico" -> "⚡"
        "Carrocería" -> "🚘"
        "Llantas" -> "⭕"
        "Luces" -> "💡"
        "Audio" -> "🔊"
        "Herramientas" -> "🛠️"
        "Accesorios" -> "🧰"
        else -> "📦"
    }

    fun price(value: Double): String = String.format(Locale.US, "\$%.2f", value)
}
