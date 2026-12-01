package com.automercado.app.ui.home

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.automercado.app.R
import com.automercado.app.data.AppRepository
import com.automercado.app.data.FirebaseSync
import com.automercado.app.data.RepuestoEntity
import com.automercado.app.databinding.ActivityHomeBinding
import com.automercado.app.ui.auth.LoginActivity
import com.automercado.app.ui.categories.CategoriasActivity
import com.automercado.app.ui.chat.ChatListActivity
import com.automercado.app.ui.filters.FiltrosActivity
import com.automercado.app.ui.notifications.NotificationsActivity
import com.automercado.app.ui.product.ProductDetailActivity
import com.automercado.app.ui.profile.ProfileActivity
import com.automercado.app.ui.repuestos.RepuestoFormActivity
import com.automercado.app.ui.repuestos.RepuestoListActivity
import com.automercado.app.util.Catalog
import com.automercado.app.util.LocationHelper
import com.automercado.app.data.ChatSync
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.automercado.app.util.SessionManager
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Pantalla principal (entrada de la app): muestra los productos publicados por TODOS los
 * usuarios, con buscador y categorías. Los productos de otros usuarios llegan en tiempo real
 * desde Firestore y se guardan en Room para verse también sin internet.
 */
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var repository: AppRepository
    private lateinit var session: SessionManager
    private lateinit var adapter: ProductoAdapter

    private var allItems: List<RepuestoEntity> = emptyList()
    private var selectedCategory = "Todos"
    private var listener: ListenerRegistration? = null
    private var chatListener: ListenerRegistration? = null
    private var unreadChats = 0
    private var userLat: Double? = null
    private var userLng: Double? = null

    private val categoryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        result.data?.getStringExtra(CategoriasActivity.EXTRA_CATEGORY)?.let {
            selectedCategory = it
            styleChips()
            applyFilter()
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            refreshLocation()
        } else {
            updateLocationHeader()
            if (!shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
                // Denegado de forma permanente: solo se puede activar desde Ajustes.
                AlertDialog.Builder(this)
                    .setTitle("Ubicación desactivada")
                    .setMessage("Sin tu ubicación no podemos mostrarte los repuestos cercanos. Puedes activarla en Ajustes.")
                    .setPositiveButton("Abrir ajustes") { _, _ ->
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", packageName, null))
                        )
                    }
                    .setNegativeButton("Ahora no", null)
                    .show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = AppRepository(this)
        session = SessionManager(this)

        // La primera vez, las notificaciones empiezan "al día" (sin punto rojo).
        if (session.lastSeenNotif == 0L) session.lastSeenNotif = System.currentTimeMillis()

        adapter = ProductoAdapter { item ->
            startActivity(
                Intent(this, ProductDetailActivity::class.java)
                    .putExtra(ProductDetailActivity.EXTRA_ID, item.id)
            )
        }
        binding.rvProductos.layoutManager = GridLayoutManager(this, 2)
        binding.rvProductos.adapter = adapter

        buildChips()
        binding.etSearch.doAfterTextChanged { applyFilter() }

        binding.flBell.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }
        binding.tvRadius.setOnClickListener { chooseRadius() }
        binding.btnCategories.setOnClickListener {
            categoryLauncher.launch(Intent(this, CategoriasActivity::class.java))
        }
        binding.btnFilters.setOnClickListener {
            startActivity(Intent(this, FiltrosActivity::class.java))
        }
        binding.tvLocation.setOnClickListener {
            if (LocationHelper.hasPermission(this)) refreshLocation() else askLocationPermission()
        }
        binding.navChats.setOnClickListener {
            requireLogin { startActivity(Intent(this, ChatListActivity::class.java)) }
        }
        binding.navHome.setOnClickListener { binding.rvProductos.smoothScrollToPosition(0) }
        binding.navMine.setOnClickListener {
            requireLogin { startActivity(Intent(this, RepuestoListActivity::class.java)) }
        }
        binding.navPublish.setOnClickListener {
            requireLogin { startActivity(Intent(this, RepuestoFormActivity::class.java)) }
        }
        binding.navProfile.setOnClickListener {
            requireLogin { startActivity(Intent(this, ProfileActivity::class.java)) }
        }

        // Última ubicación conocida (sirve también sin internet).
        userLat = session.lastLat
        userLng = session.lastLng
        adapter.setUserLocation(userLat, userLng)
        updateLocationHeader()

        // Todos los productos publicados (local, se actualiza solo cuando llegan cambios).
        repository.observeAllRepuestos()
            .onEach { items ->
                allItems = items
                applyFilter()
                updateBell()
            }
            .launchIn(lifecycleScope)

        repository.observePendingCount()
            .onEach { n ->
                binding.tvPending.visibility = if (n > 0) View.VISIBLE else View.GONE
                binding.tvPending.text = "⏳ $n cambio(s) pendiente(s) de sincronizar con la nube"
            }
            .launchIn(lifecycleScope)
    }

    override fun onStart() {
        super.onStart()
        // Como Marketplace: al entrar se pide permiso de ubicación para mostrar lo cercano.
        if (LocationHelper.hasPermission(this)) {
            refreshLocation()
        } else if (!session.askedLocation) {
            session.askedLocation = true
            AlertDialog.Builder(this)
                .setTitle("📍 Repuestos cerca de ti")
                .setMessage("AutoMercado usa tu ubicación para mostrarte los artículos más cercanos. Al publicar, solo se guarda una ubicación aproximada (±1 km), nunca la exacta.")
                .setPositiveButton("Permitir") { _, _ -> permissionLauncher.launch(LocationHelper.PERMISSIONS) }
                .setNegativeButton("Ahora no", null)
                .show()
        }
        // Escucha en tiempo real lo que publican otros usuarios.
        listener = FirebaseSync.listenRepuestos(this) { upserts, removed ->
            lifecycleScope.launch { repository.applyRemoteChanges(upserts, removed) }
        }
        lifecycleScope.launch { repository.syncPendingChanges() }

        // Mensajes sin leer: punto en "Chats" y en la campana.
        val me = session.loggedInEmail
        if (me != null) {
            chatListener = ChatSync.listenChats(me) { chats ->
                unreadChats = chats.count { it.unread }
                binding.dotChats.visibility = if (unreadChats > 0) View.VISIBLE else View.GONE
                updateBell()
            }
        } else {
            unreadChats = 0
            binding.dotChats.visibility = View.GONE
        }
    }

    override fun onStop() {
        chatListener?.remove()
        chatListener = null
        listener?.remove()
        listener = null
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshGreeting()
        updateBell()
        updateLocationHeader()
        applyFilter()   // por si cambiaron los filtros
    }

    private fun askLocationPermission() {
        permissionLauncher.launch(LocationHelper.PERMISSIONS)
    }

    private fun refreshLocation() {
        lifecycleScope.launch {
            val loc = LocationHelper.currentLocation(this@HomeActivity)
            if (loc != null) {
                userLat = loc.latitude
                userLng = loc.longitude
                session.lastLat = loc.latitude
                session.lastLng = loc.longitude
                adapter.setUserLocation(userLat, userLng)
                updateLocationHeader()
                // Municipio según la ubicación (solo el nombre, nada exacto).
                LocationHelper.placeName(this@HomeActivity, loc.latitude, loc.longitude)?.let {
                    session.lastPlace = it
                    updateLocationHeader()
                }
            } else if (userLat == null) {
                Toast.makeText(
                    this@HomeActivity,
                    "No pudimos obtener tu ubicación. Activa el GPS del teléfono.",
                    Toast.LENGTH_LONG
                ).show()
            }
            updateLocationHeader()
            applyFilter()
        }
    }

    private fun updateLocationHeader() {
        val has = userLat != null && LocationHelper.hasPermission(this)
        binding.tvLocation.text = if (has) "📍 ${session.lastPlace ?: "Cerca de tu ubicación"}" else "📍 Activar ubicación"
        binding.tvRadius.text = if (session.radiusKm == 0) "Radio: todo ▾" else "Radio: ${session.radiusKm} km ▾"
        binding.tvRadius.visibility = if (has) View.VISIBLE else View.GONE
    }

    private fun chooseRadius() {
        val options = intArrayOf(5, 10, 25, 50, 100, 0)
        val labels = options.map { if (it == 0) "Todo El Salvador" else "$it km" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Mostrar artículos dentro de")
            .setSingleChoiceItems(labels, options.indexOf(session.radiusKm).coerceAtLeast(0)) { d, which ->
                session.radiusKm = options[which]
                d.dismiss()
                updateLocationHeader()
                applyFilter()
            }
            .show()
    }

    private fun refreshGreeting() {
        val email = session.loggedInEmail
        if (email == null) {
            binding.tvGreeting.text = "Bienvenido a AutoMercado"
        } else {
            binding.tvGreeting.text = "Hola 👋"
            lifecycleScope.launch {
                repository.getUser(email)?.let {
                    binding.tvGreeting.text = "Hola, ${it.nombre.trim().split(" ").first()} 👋"
                }
            }
        }
    }

    private fun updateBell() {
        val me = session.loggedInEmail
        val seen = session.lastSeenNotif
        val hasNew = allItems.any { it.ownerEmail != me && it.updatedAt > seen }
        binding.dotBell.visibility = if (hasNew || unreadChats > 0) View.VISIBLE else View.GONE
    }

    private fun requireLogin(block: () -> Unit) {
        if (session.loggedInEmail == null) {
            Toast.makeText(this, "Inicia sesión para continuar", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
        } else {
            block()
        }
    }

    // ---------- Categorías y filtro ----------

    private fun buildChips() {
        binding.llChips.removeAllViews()
        val categories = listOf("Todos") + Catalog.categorias
        categories.forEach { cat ->
            val chip = TextView(this).apply {
                text = if (cat == "Todos") "▦  Todos" else "${Catalog.emoji(cat)}  $cat"
                textSize = 13f
                tag = cat
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.marginEnd = dp(8) }
                setOnClickListener {
                    selectedCategory = cat
                    styleChips()
                    applyFilter()
                }
            }
            binding.llChips.addView(chip)
        }
        styleChips()
    }

    private fun styleChips() {
        for (i in 0 until binding.llChips.childCount) {
            val chip = binding.llChips.getChildAt(i) as TextView
            val selected = chip.tag == selectedCategory
            chip.setBackgroundResource(if (selected) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
            chip.setTextColor(
                ContextCompat.getColor(this, if (selected) R.color.white else R.color.navy_dark)
            )
            chip.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            chip.setPadding(dp(14), dp(8), dp(14), dp(8))
        }
    }

    private fun applyFilter() {
        val query = binding.etSearch.text.toString().trim().lowercase()
        var filtered = allItems.filter { r ->
            val inCategory = selectedCategory == "Todos" || r.categoria == selectedCategory
            val matches = query.isEmpty() ||
                r.nombre.lowercase().contains(query) ||
                r.descripcion.lowercase().contains(query) ||
                r.categoria.lowercase().contains(query) ||
                r.marca.lowercase().contains(query) ||
                r.modelo.lowercase().contains(query)
            val inPrice = r.precio >= session.priceMin &&
                (session.priceMax >= 1000 || r.precio <= session.priceMax)
            val inEstado = session.filterEstado.isEmpty() || r.estado == session.filterEstado
            inCategory && matches && inPrice && inEstado
        }

        val ulat = userLat
        val ulng = userLng
        val radius = session.radiusKm
        var hiddenByRadius = false
        if (ulat != null && ulng != null) {
            // Con ubicación: los más cercanos primero y solo dentro del radio elegido.
            val withDist = filtered.map { r ->
                val d = if (r.lat != null && r.lng != null)
                    LocationHelper.distanceKm(ulat, ulng, r.lat, r.lng) else null
                r to d
            }
            val inRadius = withDist.filter { (_, d) ->
                radius == 0 || (d != null && d <= radius)
            }
            hiddenByRadius = inRadius.size < withDist.size
            filtered = inRadius.sortedBy { it.second ?: Double.MAX_VALUE }.map { it.first }
        }

        adapter.submitList(filtered)
        binding.tvSection.text = if (selectedCategory == "Todos") "Cerca de ti" else selectedCategory
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmpty.text = when {
            allItems.isEmpty() -> "Aún no hay productos publicados.\nSé el primero en publicar uno."
            hiddenByRadius -> "No hay artículos en ese radio.\nAmplía el radio de búsqueda."
            session.priceMin > 0 || session.priceMax < 1000 || session.filterEstado.isNotEmpty() ->
                "Ningún artículo coincide con tus filtros.\nPrueba limpiarlos (⚙)."
            else -> "No encontramos productos con ese filtro."
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
