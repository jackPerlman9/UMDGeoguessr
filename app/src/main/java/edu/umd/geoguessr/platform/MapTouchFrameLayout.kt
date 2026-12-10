package edu.umd.geoguessr.platform

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout

/** Let Google Maps handle map drags instead of scrolling the surrounding page. */
class MapTouchFrameLayout(context: Context, attributes: AttributeSet?) :
    FrameLayout(context, attributes) {

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val gestureFinished = event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        parent.requestDisallowInterceptTouchEvent(!gestureFinished)
        return super.dispatchTouchEvent(event)
    }
}
