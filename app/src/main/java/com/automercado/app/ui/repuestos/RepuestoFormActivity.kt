package com.automercado.app.ui.repuestos

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.automercado.app.util.ImageUtil
import com.automercado.app.util.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.automercado.app.data.AppRepository
import com.automercado.app.databinding.ActivityRepuestoFormBinding
import com.automercado.app.util.Catalog
import com.automercado.app.util.SessionManager
import kotlinx.coroutines.launch

/** Publicar o editar un producto (se guarda en local y en Firebase; otros usuarios lo ven en Inicio). */
class RepuestoFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRepuestoFormBinding
    private lateinit var repository: AppRepository
    private lateinit var session: SessionManager
    private var editingId: String? = null
    private val fotos = mutableListOf<String>()
    private var lat: Double? = null
    private var lng: Double? = null
    private var lugar: String = ""

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { fetchApproxLocation() }

    /** Guarda solo una ubicación aproximada (difuminada hasta 1 km), nunca la exacta. */
    private fun fetchApproxLocation() {
        if (!LocationHelper.hasPermission(this)) {
            showLocation()
            return
        }
        lifecycleScope.launch {
            LocationHelper.currentLocation(this@RepuestoFormActivity)?.let {
                val (alat, alng) = LocationHelper.fuzz(it.latitude, it.longitude)
                lat = alat; lng = alng
                lugar = LocationHelper.placeName(this@RepuestoFormActivity, alat, alng)
                    ?.substringBefore(",")?.trim() ?: lugar
            }
            showLocation()
        }
    }

    private fun showLocation() {
        binding.tvLocation.text = when {
            lat != null -> "📍 Ubicación: ${lugar.ifBlank { "aproximada" }} (a menos de 1 km de ti). Así los compradores cercanos verán tu artículo."
            !LocationHelper.hasPermission(this) -> "📍 Toca aquí para activar la ubicación y que te encuentren los compradores cercanos."
            else -> "📍 No se pudo obtener la ubicación. Activa el GPS; toca aquí para reintentar."
        }
    }

    private val pickPhotos = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(ImageUtil.MAX_FOTOS)
    ) { uris ->
        if (uris.isEmpty()) return@registerForActivityResult
        lifecycleScope.launch {
            binding.btnFotos.isEnabled = false
            val nuevas = withContext(Dispatchers.IO) {
                uris.take(ImageUtil.MAX_FOTOS - fotos.size).mapNotNull { ImageUtil.uriToBase64(this@RepuestoFormActivity, it) }
            }
            fotos.addAll(nuevas)
            renderFotos()
            binding.btnFotos.isEnabled = true
        }
    }

    private fun renderFotos() {
        binding.llFotos.removeAllViews()
        val d = resources.displayMetrics.density
        val size = (96 * d).toInt()
        fotos.forEachIndexed { i, f ->
            val cell = FrameLayout(this).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams(size, size).apply { marginEnd = (8 * d).toInt() }
                setBackgroundResource(com.automercado.app.R.drawable.bg_photo)
                clipToOutline = true
            }
            cell.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(ImageUtil.bitmapFrom(f, size))
            })
            cell.addView(TextView(this).apply {
                text = "✕"
                setTextColor(android.graphics.Color.WHITE)
                textSize = 13f
                gravity = Gravity.CENTER
                setBackgroundResource(com.automercado.app.R.drawable.bg_circle_navy)
                layoutParams = FrameLayout.LayoutParams((26 * d).toInt(), (26 * d).toInt(), Gravity.TOP or Gravity.END)
                    .apply { setMargins(0, (4 * d).toInt(), (4 * d).toInt(), 0) }
                setOnClickListener { fotos.removeAt(i); renderFotos() }
            })
            binding.llFotos.addView(cell)
        }
        binding.llFotos.visibility = if (fotos.isEmpty()) View.GONE else View.VISIBLE
        binding.btnFotos.text = if (fotos.size >= ImageUtil.MAX_FOTOS) "Máximo de fotos alcanzado (${ImageUtil.MAX_FOTOS})"
            else "📷  Agregar fotos desde la galería (${fotos.size}/${ImageUtil.MAX_FOTOS})"
        binding.btnFotos.isEnabled = fotos.size < ImageUtil.MAX_FOTOS
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRepuestoFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        repository = AppRepository(this)
        session = SessionManager(this)

        binding.spCategoria.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Catalog.categorias
        )
        binding.spEstado.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Catalog.estados
        )

        editingId = intent.getStringExtra(EXTRA_ID)
        val id = editingId
        if (id != null) {
            supportActionBar?.title = "Editar publicación"
            binding.btnSave.text = "Guardar cambios"
            lifecycleScope.launch {
                repository.getRepuesto(id)?.let { r ->
                    binding.etNombre.setText(r.nombre)
                    binding.spCategoria.setSelection(Catalog.categorias.indexOf(r.categoria).coerceAtLeast(0))
                    binding.spEstado.setSelection(Catalog.estados.indexOf(r.estado).coerceAtLeast(0))
                    binding.etPrecio.setText(r.precio.toString())
                    binding.etDescripcion.setText(r.descripcion)
                    binding.etMarca.setText(r.marca)
                    binding.etModelo.setText(r.modelo)
                    fotos.clear(); fotos.addAll(ImageUtil.split(r.fotos)); renderFotos()
                    if (r.lat != null && r.lng != null) { lat = r.lat; lng = r.lng; lugar = r.lugar; showLocation() }
                }
            }
        }

        binding.btnFotos.setOnClickListener {
            pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        renderFotos()
        binding.tvLocation.setOnClickListener {
            if (LocationHelper.hasPermission(this)) fetchApproxLocation()
            else permissionLauncher.launch(LocationHelper.PERMISSIONS)
        }
        showLocation()
        if (editingId == null) {
            if (LocationHelper.hasPermission(this)) fetchApproxLocation()
            else permissionLauncher.launch(LocationHelper.PERMISSIONS)
        }
        binding.btnSave.setOnClickListener { save() }
    }

    private fun save() {
        val nombre = binding.etNombre.text.toString().trim()
        val categoria = binding.spCategoria.selectedItem as String
        val estado = binding.spEstado.selectedItem as String
        val precio = binding.etPrecio.text.toString().trim().toDoubleOrNull()
        val descripcion = binding.etDescripcion.text.toString().trim()

        if (nombre.length < 3) {
            showError("Escribe el nombre del repuesto (mínimo 3 caracteres).")
            return
        }
        if (precio == null || precio <= 0) {
            showError("Ingresa un precio válido mayor que 0.")
            return
        }
        val owner = session.loggedInEmail ?: run { finish(); return }
        hideError()
        binding.btnSave.isEnabled = false

        lifecycleScope.launch {
            if (lat == null && LocationHelper.hasPermission(this@RepuestoFormActivity)) {
                LocationHelper.currentLocation(this@RepuestoFormActivity)?.let {
                    val (alat, alng) = LocationHelper.fuzz(it.latitude, it.longitude)
                    lat = alat; lng = alng
                }
            }
            if (lugar.isBlank() && lat != null && lng != null) {
                lugar = LocationHelper.placeName(this@RepuestoFormActivity, lat!!, lng!!)
                    ?.substringBefore(",")?.trim() ?: ""
            }
            val uploaded = repository.saveRepuesto(editingId, nombre, categoria, precio, estado, descripcion, owner, fotos.toList(), lat, lng,
                binding.etMarca.text.toString(), binding.etModelo.text.toString(), lugar)
            Toast.makeText(
                this@RepuestoFormActivity,
                if (uploaded) "Publicado: ya lo pueden ver otros usuarios."
                else "Guardado en tu dispositivo. Se publicará al volver el internet.",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = android.view.View.VISIBLE
    }

    private fun hideError() {
        binding.tvError.visibility = android.view.View.GONE
    }

    companion object {
        const val EXTRA_ID = "extra_id"
    }
}
