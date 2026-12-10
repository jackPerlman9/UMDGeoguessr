package edu.umd.geoguessr.platform

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout

/** Let Google Maps handle map drags instead of scrolling the surrounding page. */
class MapTouchFrameLayout(context: Context, attributes: AttributeSet?) :
    FrameLayout(context, attributes) {

    // Android normally lets a parent ScrollView intercept dragging. While a
    // map gesture is in progress, ask the parent to let the map receive it.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val gestureFinished = event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        // After finger-up or cancellation, allow normal page scrolling again.
        // super still dispatches the event to the Google Maps child view.
        parent.requestDisallowInterceptTouchEvent(!gestureFinished)
        return super.dispatchTouchEvent(event)
    }
}
