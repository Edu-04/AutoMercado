package com.automercado.app.ui.filters

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import com.automercado.app.databinding.ActivityFiltrosBinding
import com.automercado.app.util.SessionManager

/** Filtros de Inicio: rango de precio, condición y radio de ubicación. */
class FiltrosActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFiltrosBinding
    private lateinit var session: SessionManager
    private val radios = intArrayOf(5, 10, 25, 50, 100, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFiltrosBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }
        session = SessionManager(this)

        binding.spRadio.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            radios.map { if (it == 0) "Todo El Salvador" else "$it km" }
        )

        binding.sliderPrecio.addOnChangeListener { slider, _, _ -> updatePriceLabel(slider.values) }
        load()

        binding.btnAplicar.setOnClickListener {
            val v = binding.sliderPrecio.values
            session.priceMin = v[0].toInt()
            session.priceMax = v[1].toInt()
            session.filterEstado = when (binding.rgEstado.checkedRadioButtonId) {
                binding.rbNuevo.id -> "Nuevo"
                binding.rbUsado.id -> "Usado"
                binding.rbComoNuevo.id -> "Como nuevo"
                else -> ""
            }
            session.radiusKm = radios[binding.spRadio.selectedItemPosition]
            finish()
        }
        binding.btnLimpiar.setOnClickListener {
            session.priceMin = 0
            session.priceMax = 1000
            session.filterEstado = ""
            load()
        }
    }

    private fun load() {
        binding.sliderPrecio.values = listOf(session.priceMin.toFloat(), session.priceMax.toFloat())
        updatePriceLabel(binding.sliderPrecio.values)
        binding.rgEstado.check(
            when (session.filterEstado) {
                "Nuevo" -> binding.rbNuevo.id
                "Usado" -> binding.rbUsado.id
                "Como nuevo" -> binding.rbComoNuevo.id
                else -> binding.rbTodos.id
            }
        )
        binding.spRadio.setSelection(radios.indexOf(session.radiusKm).coerceAtLeast(0))
    }

    private fun updatePriceLabel(values: List<Float>) {
        val max = if (values[1] >= 1000f) "sin límite" else "$${values[1].toInt()}"
        binding.tvPrecio.text = "$${values[0].toInt()} — $max"
    }
}
