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

/**
 * Shared map view adapter. Like GoogleMapsV1, it obtains the GoogleMap from a
 * SupportMapFragment. The fragment handles its own lifecycle and camera state.
 * GameModel continues to own the selected point and actual photo location.
 */
class MapPanel(
    private val activity: AppCompatActivity,
    savedInstanceState: Bundle?,
    private val locationSelected: GoogleMap.OnMapClickListener?
) : OnMapReadyCallback {
    // This is a view adapter shared by three controllers. A callback sends taps
    // back to the controller; it does not read/write game data or Firebase itself.
    private val host = activity.findViewById<FrameLayout>(R.id.mapBox)
    // The GoogleMap arrives asynchronously, so it starts null. Remember marker
    // positions even before the map is ready, then draw them in onMapReady.
    private var googleMap: GoogleMap? = null
    private var selectedPoint: LatLng? = null
    private var actualPoint: LatLng? = null
    // Remember the last displayed guess/answer pair so unrelated redraws do
    // not repeatedly reset the results camera.
    private var framedResult: Pair<LatLng, LatLng>? = null
    private var guessIcon: BitmapDescriptor? = null
    private var restoringCamera = false

    // Attach to the XML fragment container. Reuse Android's restored fragment
    // after rotation; otherwise create a fresh SupportMapFragment.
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
            // Request the map and return immediately. Google later invokes this
            // object's onMapReady callback when the map object is available.
            mapFragment.getMapAsync(this)
        // A missing local key gets setup text in the map area instead of a fake map.
        } else {
            val explanation = TextView(activity)
            explanation.setText("Google Maps needs your API key. Add MAPS_API_KEY to secrets.properties in this project, then rebuild. Enable Maps SDK for Android and authorize this app package and its signing certificate. See docs/MAPS_SETUP.md for the steps.")
            explanation.setPadding(24, 24, 24, 24)
            host.removeAllViews()
            host.addView(explanation)
        }
    }

    // Check whether manifest metadata contains a key. This checks presence only;
    // Google still decides whether that key may load actual map tiles.
    private fun hasApiKey(): Boolean {
        @Suppress("DEPRECATION")
        val applicationInfo = activity.packageManager.getApplicationInfo(
            activity.packageName, PackageManager.GET_META_DATA
        )
        val key = applicationInfo.metaData?.getString("com.google.android.geo.API_KEY")
        return !key.isNullOrBlank()
    }

    // Configure the map only if the Activity still exists when the callback arrives.
    // Use campus camera bounds and zoom limits; the model separately validates pin bounds.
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
        // Start at College Park for a fresh map. Allow a restored map to retain
        // its camera; results framing may then adjust it to include both pins.
        if (!restoringCamera) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(Campus.center, 15f))
        }
        map.setOnMapClickListener(locationSelected)
        // Building labels intercept some taps, so they should also place a pin.
        map.setOnPoiClickListener(PoiHandler())
        updateMarkers()
    }

    inner class PoiHandler : GoogleMap.OnPoiClickListener {
        override fun onPoiClick(place: com.google.android.gms.maps.model.PointOfInterest) {
            locationSelected?.onMapClick(place.latLng)
        }
    }

    // Google Maps markers accept bitmap descriptors. Render our vector pin
    // into a transparent bitmap so the original UMD artwork can be used.
    private fun createGuessIcon(): BitmapDescriptor {
        val drawable = requireNotNull(ContextCompat.getDrawable(activity, R.drawable.ic_map_pin))
        val bitmap = Bitmap.createBitmap(48, 60, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
        drawable.draw(Canvas(bitmap))
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    // Controllers supply the latest display positions. A null answer hides the
    // correct location on guessing/submission screens.
    fun show(guess: LatLng?, answer: LatLng?) {
        selectedPoint = guess
        actualPoint = answer
        updateMarkers()
    }

    // Clear the previous markers and redraw from the supplied positions.
    // If GoogleMap is not ready yet, keep the positions and wait for its callback.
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
        // Results includes both pins, a connecting line, and a camera framing request.
        if (guess != null && answer != null) {
            map.addPolyline(
                PolylineOptions().add(guess, answer)
                    .color(ContextCompat.getColor(activity, R.color.map_line)).width(5f)
            )
            frameResult(guess, answer)
        }
    }

    // Only frame a changed result. host.post waits until this UI work can run;
    // the size checks avoid fitting map bounds into a container with no measured size.
    private fun frameResult(guess: LatLng, answer: LatLng) {
        val result = Pair(guess, answer)
        if (framedResult == result) return
        framedResult = result
        host.post {
            val map = googleMap
            if (map != null && !activity.isDestroyed && host.width > 0 && host.height > 0) {
                // Identical pins need a fixed zoom; otherwise fit both coordinates inside
                // a bounding box with padding so neither marker is at the edge.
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

    // Detach tap callbacks that reference the old controller. The fragment owns
    // map lifecycle cleanup; this adapter releases its own references/listeners.
    fun release() {
        googleMap?.setOnMapClickListener(null)
        googleMap?.setOnPoiClickListener(null)
        googleMap = null
    }
}
