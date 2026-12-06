package edu.umd.geoguessr.controller
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import edu.umd.geoguessr.GeoApplication
open class BaseActivity : Activity() {
    protected val app get() = application as GeoApplication
    protected val model get() = app.model
    protected fun go(type: Class<out Activity>) { startActivity(Intent(this,type)) }
    protected fun inset(root: View) {
        val left=root.paddingLeft; val top=root.paddingTop; val right=root.paddingRight; val bottom=root.paddingBottom
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(left+bars.left,top+bars.top,right+bars.right,bottom+bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(left+insets.systemWindowInsetLeft,top+insets.systemWindowInsetTop,right+insets.systemWindowInsetRight,bottom+insets.systemWindowInsetBottom)
            }
            insets
        }
        root.requestApplyInsets()
    }
}
