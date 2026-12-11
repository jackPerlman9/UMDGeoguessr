package edu.umd.geoguessr.platform

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Campus

class MapPanel(
    private val activity: AppCompatActivity,
    savedInstanceState: Bundle?,
    private val locationSelected: GoogleMap.OnMapClickListener?
) : OnMapReadyCallback {

    private val host = activity.findViewById<FrameLayout>(R.id.mapBox)

    private var googleMap: GoogleMap? = null
    private var selectedPoint: LatLng? = null
    private var actualPoint: LatLng? = null

    private var framedResult: Pair<LatLng, LatLng>? = null
    private var guessIcon: BitmapDescriptor? = null
    private var restoringCamera = false

    init {
        if (hasApiKey()) {
            val manager = activity.supportFragmentManager
            val restoredFragment = manager.findFragmentById(R.id.campusMap) as? SupportMapFragment
            val mapFragment: SupportMapFragment
            if (restoredFragment != null) {
                mapFragment = restoredFragment
                restoringCamera = savedInstanceState != null
            } else {
                mapFragment = SupportMapFragment.newInstance()
                manager.beginTransaction().replace(R.id.campusMap, mapFragment).commitNow()
            }

            mapFragment.getMapAsync(this)

        } else {
            val explanation = TextView(activity)
            explanation.setText("Google Maps needs your API key. Add MAPS_API_KEY to secrets.properties in this project, then rebuild. Enable Maps SDK for Android and authorize this app package and its signing certificate. See docs/MAPS_SETUP.md for the steps.")
            explanation.setPadding(24, 24, 24, 24)
            host.removeAllViews()
            host.addView(explanation)
        }
    }

    private fun hasApiKey(): Boolean {
        @Suppress("DEPRECATION")
        val applicationInfo = activity.packageManager.getApplicationInfo(
            activity.packageName, PackageManager.GET_META_DATA
        )
        val key = applicationInfo.metaData?.getString("com.google.android.geo.API_KEY")
        return !key.isNullOrBlank()
    }

    override fun onMapReady(map: GoogleMap) {
        if (activity.isDestroyed || activity.isFinishing) return
        googleMap = map
        guessIcon = createGuessIcon()
        map.mapType = GoogleMap.MAP_TYPE_NORMAL
        map.setLatLngBoundsForCameraTarget(
            LatLngBounds(LatLng(Campus.south, Campus.west), LatLng(Campus.north, Campus.east))
        )
        map.setMinZoomPreference(14f)
        map.setMaxZoomPreference(20f)
        map.uiSettings.isMapToolbarEnabled = false
        map.uiSettings.isZoomControlsEnabled = true

        if (!restoringCamera) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(Campus.center, 15f))
        }
        map.setOnMapClickListener(locationSelected)

        map.setOnPoiClickListener(PoiHandler())
        updateMarkers()
    }

    inner class PoiHandler : GoogleMap.OnPoiClickListener {
        override fun onPoiClick(place: com.google.android.gms.maps.model.PointOfInterest) {
            locationSelected?.onMapClick(place.latLng)
        }
    }

    private fun createGuessIcon(): BitmapDescriptor {
        val drawable = requireNotNull(ContextCompat.getDrawable(activity, R.drawable.ic_map_pin))
        val bitmap = Bitmap.createBitmap(48, 60, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
        drawable.draw(Canvas(bitmap))
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    fun show(guess: LatLng?, answer: LatLng?) {
        selectedPoint = guess
        actualPoint = answer
        updateMarkers()
    }

    private fun updateMarkers() {
        val map = googleMap
        if (map == null) return
        map.clear()
        val guess = selectedPoint
        val answer = actualPoint
        if (guess != null) {
            map.addMarker(
                MarkerOptions().position(guess)
                    .title("Your guess").icon(guessIcon)
            )
        }
        if (answer != null) {
            map.addMarker(
                MarkerOptions().position(answer)
                    .title("Photo location")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW))
            )
        }

        if (guess != null && answer != null) {
            map.addPolyline(
                PolylineOptions().add(guess, answer)
                    .color(ContextCompat.getColor(activity, R.color.black)).width(5f)
            )
            frameResult(guess, answer)
        }
    }

    private fun frameResult(guess: LatLng, answer: LatLng) {
        val result = Pair(guess, answer)
        if (framedResult == result) return
        framedResult = result
        host.post {
            val map = googleMap
            if (map != null && !activity.isDestroyed && host.width > 0 && host.height > 0) {

                if (guess == answer) {
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(answer, 17f))
                } else {
                    val bounds = LatLngBounds.Builder()
                        .include(guess).include(answer).build()
                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 60))
                }
            }
        }
    }

    fun release() {
        googleMap?.setOnMapClickListener(null)
        googleMap?.setOnPoiClickListener(null)
        googleMap = null
    }
}
