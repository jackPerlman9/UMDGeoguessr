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
import edu.umd.geoguessr.model.GeoPoint

/**
 * Shared map view adapter. Like GoogleMapsV1, it obtains the GoogleMap from a
 * SupportMapFragment. The fragment handles its own lifecycle and camera state.
 * GameModel continues to own the selected point and actual photo location.
 */
class MapPanel(
    private val activity: AppCompatActivity,
    savedInstanceState: Bundle?,
    private val locationSelected: ((GeoPoint) -> Unit)?
) : OnMapReadyCallback {
    private val host = activity.findViewById<FrameLayout>(R.id.mapBox)
    private var googleMap: GoogleMap? = null
    private var selectedPoint: GeoPoint? = null
    private var actualPoint: GeoPoint? = null
    private var framedResult: Pair<GeoPoint, GeoPoint>? = null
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
            explanation.setText(R.string.maps_setup_required)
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
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(toMapPoint(Campus.center), 15f))
        }
        map.setOnMapClickListener { point -> selectPoint(point) }
        // Building labels intercept some taps, so they should also place a pin.
        map.setOnPoiClickListener { place -> selectPoint(place.latLng) }
        updateMarkers()
    }

    private fun selectPoint(point: LatLng) {
        locationSelected?.invoke(GeoPoint(point.latitude, point.longitude))
    }

    private fun createGuessIcon(): BitmapDescriptor {
        val drawable = requireNotNull(ContextCompat.getDrawable(activity, R.drawable.ic_map_pin))
        val bitmap = Bitmap.createBitmap(48, 60, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
        drawable.draw(Canvas(bitmap))
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    fun show(guess: GeoPoint?, answer: GeoPoint?) {
        selectedPoint = guess
        actualPoint = answer
        updateMarkers()
    }

    private fun updateMarkers() {
        val map = googleMap ?: return
        map.clear()
        val guess = selectedPoint
        val answer = actualPoint
        if (guess != null) {
            map.addMarker(
                MarkerOptions().position(toMapPoint(guess))
                    .title(activity.getString(R.string.your_guess)).icon(guessIcon)
            )
        }
        if (answer != null) {
            map.addMarker(
                MarkerOptions().position(toMapPoint(answer))
                    .title(activity.getString(R.string.photo_location))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW))
            )
        }
        if (guess != null && answer != null) {
            map.addPolyline(
                PolylineOptions().add(toMapPoint(guess), toMapPoint(answer))
                    .color(ContextCompat.getColor(activity, R.color.map_line)).width(5f)
            )
            frameResult(guess, answer)
        }
    }

    private fun frameResult(guess: GeoPoint, answer: GeoPoint) {
        val result = Pair(guess, answer)
        if (framedResult == result) return
        framedResult = result
        host.post {
            val map = googleMap
            if (map != null && !activity.isDestroyed && host.width > 0 && host.height > 0) {
                if (guess == answer) {
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(toMapPoint(answer), 17f))
                } else {
                    val bounds = LatLngBounds.Builder()
                        .include(toMapPoint(guess)).include(toMapPoint(answer)).build()
                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 60))
                }
            }
        }
    }

    private fun toMapPoint(point: GeoPoint): LatLng {
        return LatLng(point.latitude, point.longitude)
    }

    fun release() {
        googleMap?.setOnMapClickListener(null)
        googleMap?.setOnPoiClickListener(null)
        googleMap = null
    }
}
