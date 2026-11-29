package com.nthb.kibooz.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.nthb.kibooz.BuildConfig
import com.nthb.kibooz.R
import com.nthb.kibooz.ui.theme.KiboozTheme
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay

/**
 * Pemilih lokasi interaktif berbasis OpenStreetMap (tanpa API key berbayar).
 * Pengguna dapat menggeser peta, mengetuk titik tertentu, mencari nama sekolah/jalan/kota,
 * atau memusatkan pin ke posisi GPS saat ini, lalu mengembalikan alamat hasil format lewat [EXTRA_ADDRESS].
 */
class PickLocationActivity : AppCompatActivity() {

    // Dibuat setelah konfigurasi osmdroid di onCreate, dan layar Compose hanya menampungnya
    private val mapView by lazy { MapView(this) }
    private lateinit var geocoder: LocationGeocoder

    private var ui by mutableStateOf(PickLocationState())

    private var currentLat = DEFAULT_LAT
    private var currentLon = DEFAULT_LON
    private var currentAddress: String = ""
    private var reverseJob: Job? = null
    private var searchJob: Job? = null
    private var gpsCancellation: CancellationSignal? = null
    private var warnedFallbackOnce = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingReverseRunnable = Runnable {
        val center = mapView.mapCenter
        fetchAddressForPoint(center.latitude, center.longitude)
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                moveToCurrentLocation()
            } else {
                Toast.makeText(this, R.string.lokasi_izin_ditolak, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Konfigurasi cache internal sebelum inflating MapView agar berjalan tanpa izin penyimpanan eksternal (Android 10+)
        val osmConfig = Configuration.getInstance()
        osmConfig.load(applicationContext, getSharedPreferences("osmdroid_prefs", MODE_PRIVATE))
        val osmBase = File(cacheDir, "osmdroid")
        osmConfig.osmdroidBasePath = osmBase
        osmConfig.osmdroidTileCache = File(osmBase, "tiles")
        osmConfig.userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME} (https://kibooz.syafahadyan.com)"

        geocoder = LocationGeocoder(this)
        setupMap()

        setContent {
            KiboozTheme {
                PickLocationScreen(state = ui, map = mapView, actions = actions)
            }
        }

        resolveInitialPosition()
        // Teks pencarian yang diketik sebelum layar dibuat ulang dipulihkan lebih akhir daripada alamat awal
        savedInstanceState?.getString(STATE_SEARCH_TEXT)?.let { ui = ui.copy(searchText = it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SEARCH_TEXT, ui.searchText)
    }

    private fun setupMap() {
        val map = mapView
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setUseDataConnection(true)
        map.setMultiTouchControls(true)
        map.minZoomLevel = 4.0
        map.maxZoomLevel = 19.5
        map.controller.setZoom(16.0)
        map.controller.setCenter(GeoPoint(DEFAULT_LAT, DEFAULT_LON))

        val tapOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                hideSearchResults()
                hideKeyboard()
                map.controller.animateTo(p)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        })
        map.overlays.add(tapOverlay)

        map.addMapListener(
            DelayedMapListener(
                object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        scheduleReverseAtCenter()
                        return true
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        scheduleReverseAtCenter()
                        return true
                    }
                },
                350L
            )
        )
    }

    // Dibuat sekali, supaya layar tidak menggambar ulang isinya hanya karena objek aksi baru
    private val actions by lazy {
        PickLocationActions(
            onBack = {
                setResult(Activity.RESULT_CANCELED)
                finish()
            },
            onSearchText = { ui = ui.copy(searchText = it) },
            onSearch = { performSearch(ui.searchText) },
            onClear = {
                ui = ui.copy(searchText = "")
                hideSearchResults()
            },
            onPickResult = { candidate ->
                hideSearchResults()
                ui = ui.copy(searchText = candidate.title)
                focusMapPoint(candidate.latitude, candidate.longitude, zoom = 17.0, prefilledAddress = candidate.address)
            },
            onMyLocation = ::onMyLocationClicked,
            onUse = ::useCurrentLocation
        )
    }

    private fun onMyLocationClicked() {
        hideSearchResults()
        if (hasLocationPermission()) {
            moveToCurrentLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun useCurrentLocation() {
        val result = Intent()
            .putExtra(EXTRA_ADDRESS, pickedAddress(currentAddress, currentLat, currentLon))
            .putExtra(EXTRA_LATITUDE, currentLat)
            .putExtra(EXTRA_LONGITUDE, currentLon)
        setResult(Activity.RESULT_OK, result)
        finish()
    }

    private fun resolveInitialPosition() {
        val initialAddress = intent.getStringExtra(EXTRA_INITIAL_ADDRESS)?.trim().orEmpty()
        if (initialAddress.isNotEmpty()) {
            ui = ui.copy(searchText = initialAddress)
            val parsedCoords = LocationAddressFormatter.parseCoordinates(initialAddress)
            if (parsedCoords != null) {
                focusMapPoint(parsedCoords.first, parsedCoords.second, zoom = 16.5)
                return
            }

            lifecycleScope.launch {
                ui = ui.copy(reversing = true)
                val matches = geocoder.search(initialAddress)
                val first = matches.firstOrNull()
                if (first != null) {
                    focusMapPoint(first.latitude, first.longitude, zoom = 16.5, prefilledAddress = first.address)
                } else if (hasLocationPermission()) {
                    moveToCurrentLocation()
                } else {
                    focusMapPoint(DEFAULT_LAT, DEFAULT_LON, zoom = 15.0)
                }
            }
            return
        }

        if (hasLocationPermission()) {
            moveToCurrentLocation()
        } else {
            focusMapPoint(DEFAULT_LAT, DEFAULT_LON, zoom = 15.0)
        }
    }

    private fun performSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        hideKeyboard()

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            ui = ui.copy(searching = true)
            try {
                when (val outcome = searchOutcome(geocoder.search(clean))) {
                    SearchOutcome.NotFound -> {
                        hideSearchResults()
                        Toast.makeText(this@PickLocationActivity, R.string.lokasi_tidak_ditemukan, Toast.LENGTH_SHORT).show()
                    }
                    is SearchOutcome.Single -> {
                        hideSearchResults()
                        val match = outcome.match
                        focusMapPoint(match.latitude, match.longitude, zoom = 17.0, prefilledAddress = match.address)
                    }
                    is SearchOutcome.Many -> ui = ui.copy(results = outcome.matches)
                }
            } finally {
                ui = ui.copy(searching = false)
            }
        }
    }

    private fun hideSearchResults() {
        ui = ui.copy(results = emptyList())
    }

    private fun focusMapPoint(latitude: Double, longitude: Double, zoom: Double = 16.5, prefilledAddress: String? = null) {
        currentLat = latitude
        currentLon = longitude
        ui = ui.copy(coordinates = getString(R.string.lokasi_koordinat_format, latitude, longitude))
        mapView.controller.setZoom(zoom)
        mapView.controller.animateTo(GeoPoint(latitude, longitude))

        if (!prefilledAddress.isNullOrBlank()) {
            reverseJob?.cancel()
            currentAddress = prefilledAddress
            ui = ui.copy(address = prefilledAddress, reversing = false)
        } else {
            fetchAddressForPoint(latitude, longitude)
        }
    }

    private fun scheduleReverseAtCenter() {
        mainHandler.removeCallbacks(pendingReverseRunnable)
        mainHandler.postDelayed(pendingReverseRunnable, 420L)
    }

    private fun fetchAddressForPoint(latitude: Double, longitude: Double) {
        currentLat = latitude
        currentLon = longitude
        ui = ui.copy(coordinates = getString(R.string.lokasi_koordinat_format, latitude, longitude))

        reverseJob?.cancel()
        reverseJob = lifecycleScope.launch {
            ui = ui.copy(reversing = true, address = null)
            val result = geocoder.reverse(latitude, longitude)
            currentAddress = result.address
            ui = ui.copy(address = result.address, reversing = false)

            if (result.isCoordinateFallback && !warnedFallbackOnce) {
                warnedFallbackOnce = true
                Toast.makeText(this@PickLocationActivity, R.string.lokasi_fallback_offline, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    private fun moveToCurrentLocation() {
        if (!hasLocationPermission()) return
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return

        val provider = when {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            locationManager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) -> LocationManager.PASSIVE_PROVIDER
            else -> null
        }

        // Tampilkan lokasi terakhir terlebih dahulu supaya peta terasa instan jika tersedia
        val cached = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        if (cached != null) {
            focusMapPoint(cached.latitude, cached.longitude, zoom = 17.0)
        }

        if (provider == null) {
            if (cached == null) {
                Toast.makeText(this, R.string.lokasi_gps_tidak_aktif, Toast.LENGTH_LONG).show()
                fetchAddressForPoint(currentLat, currentLon)
            }
            return
        }

        gpsCancellation?.cancel()
        val signal = CancellationSignal()
        gpsCancellation = signal

        ui = ui.copy(reversing = true)
        LocationManagerCompat.getCurrentLocation(
            locationManager,
            provider,
            signal,
            ContextCompat.getMainExecutor(this)
        ) { fresh: Location? ->
            ui = ui.copy(reversing = false)
            if (fresh != null) {
                focusMapPoint(fresh.latitude, fresh.longitude, zoom = 17.0)
            } else if (cached == null) {
                Toast.makeText(this, R.string.lokasi_gps_tidak_aktif, Toast.LENGTH_LONG).show()
                fetchAddressForPoint(currentLat, currentLon)
            }
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(pendingReverseRunnable)
        gpsCancellation?.cancel()
        reverseJob?.cancel()
        searchJob?.cancel()
        mapView.onDetach()
        super.onDestroy()
    }

    companion object {
        private const val STATE_SEARCH_TEXT = "state_search_text"

        const val EXTRA_INITIAL_ADDRESS = "extra_initial_address"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"

        // Titik awal default (Kota Malang) bila belum ada alamat atau izin lokasi
        private const val DEFAULT_LAT = -7.96662
        private const val DEFAULT_LON = 112.63263

        fun intent(context: Context, initialAddress: String? = null): Intent =
            Intent(context, PickLocationActivity::class.java).apply {
                if (!initialAddress.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_ADDRESS, initialAddress.trim())
                }
            }
    }
}
