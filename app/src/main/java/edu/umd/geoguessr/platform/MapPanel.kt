package edu.umd.geoguessr.platform

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Campus
import edu.umd.geoguessr.model.GeoPoint

/** Google Map of UMD College Park. Game coordinates belong to GameModel. */
class MapPanel(
    activity: Activity,
    box: FrameLayout,
    state: Bundle?,
    private val choose: ((GeoPoint) -> Unit)?
) {
    private var mapView: MapView? = null
    private var map: GoogleMap? = null
    private var guess: GeoPoint? = null
    private var answer: GeoPoint? = null
    private var framedResult: Pair<GeoPoint, GeoPoint>? = null
    private val bounds = LatLngBounds(
        LatLng(Campus.south, Campus.west),
        LatLng(Campus.north, Campus.east)
    )
    private val pin: BitmapDescriptor by lazy {
        val drawable = activity.getDrawable(R.drawable.ic_map_pin)!!
        val bitmap = Bitmap.createBitmap(48, 60, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, 48, 60)
        drawable.draw(Canvas(bitmap))
        BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    init {
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        box.addView(content, FrameLayout.LayoutParams(-1, -1))
        content.addView(TextView(activity).apply {
            setText(R.string.campus_name)
            setTextColor(Color.DKGRAY)
            setPadding(12, 8, 12, 8)
        })
        @Suppress("DEPRECATION")
        val info = activity.packageManager.getApplicationInfo(activity.packageName, PackageManager.GET_META_DATA)
        val apiKey = info.metaData?.getString("com.google.android.geo.API_KEY")
        if (apiKey.isNullOrBlank()) {
            content.addView(TextView(activity).apply {
                setText(R.string.maps_setup_required)
                setTextColor(Color.DKGRAY)
                setPadding(24, 24, 24, 24)
            })
        } else {
            // Map children consume gestures. Handle interception at dispatch so panning
            // the map does not scroll the surrounding screen.
            val view = object : MapView(activity) {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                    parent.requestDisallowInterceptTouchEvent(
                        event.actionMasked != MotionEvent.ACTION_UP &&
                            event.actionMasked != MotionEvent.ACTION_CANCEL
                    )
                    return super.dispatchTouchEvent(event)
                }
            }
            mapView = view
            view.contentDescription = activity.getString(R.string.campus_map_description)
            content.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
            view.onCreate(state?.getBundle("googleMap"))
            view.getMapAsync { google ->
                map = google
                google.mapType = GoogleMap.MAP_TYPE_NORMAL
                google.setLatLngBoundsForCameraTarget(bounds)
                google.setMinZoomPreference(14f)
                google.setMaxZoomPreference(20f)
                google.uiSettings.isMapToolbarEnabled = false
                google.uiSettings.isZoomControlsEnabled = true
                if (state?.getBundle("googleMap")?.isEmpty != false) {
                    google.moveCamera(CameraUpdateFactory.newLatLngZoom(Campus.center.latLng(), 15f))
                }
                google.setOnMapClickListener { p -> choose?.invoke(GeoPoint(p.latitude, p.longitude)) }
                // Building labels can intercept map taps; they should place a guess too.
                google.setOnPoiClickListener { poi ->
                    choose?.invoke(GeoPoint(poi.latLng.latitude, poi.latLng.longitude))
                }
                redraw()
            }
        }
    }

    fun show(guess: GeoPoint?, answer: GeoPoint?) {
        this.guess = guess
        this.answer = answer
        redraw()
    }

    private fun redraw() {
        val google = map ?: return
        google.clear()
        guess?.let {
            google.addMarker(MarkerOptions().position(it.latLng()).title("Your guess").icon(pin))
        }
        answer?.let {
            google.addMarker(MarkerOptions().position(it.latLng()).title("Photo location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW)))
        }
        val selected = guess ?: return
        val actual = answer ?: return
        google.addPolyline(PolylineOptions().add(selected.latLng(), actual.latLng())
            .color(Color.DKGRAY).width(5f))
        val result = selected to actual
        if (framedResult != result) {
            framedResult = result
            mapView?.post {
                if (mapView?.width == 0 || mapView?.height == 0) return@post
                val camera = if (selected == actual) {
                    CameraUpdateFactory.newLatLngZoom(actual.latLng(), 17f)
                } else {
                    val resultBounds = LatLngBounds.Builder()
                        .include(selected.latLng()).include(actual.latLng()).build()
                    CameraUpdateFactory.newLatLngBounds(resultBounds, 60)
                }
                google.moveCamera(camera)
            }
        }
    }

    fun start() { mapView?.onStart() }
    fun resume() { mapView?.onResume() }
    fun pause() { mapView?.onPause() }
    fun stop() { mapView?.onStop() }
    fun destroy() { mapView?.onDestroy(); mapView = null; map = null }
    fun lowMemory() { mapView?.onLowMemory() }
    fun save(state: Bundle) {
        val mapState = Bundle()
        mapView?.onSaveInstanceState(mapState)
        state.putBundle("googleMap", mapState)
    }

    private fun GeoPoint.latLng() = LatLng(latitude, longitude)
}
