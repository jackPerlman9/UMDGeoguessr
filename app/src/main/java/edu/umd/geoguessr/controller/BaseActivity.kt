package edu.umd.geoguessr.controller

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import edu.umd.geoguessr.GeoApplication
import edu.umd.geoguessr.model.GameModel

/** Shared navigation and screen insets; each screen is still a separate Activity. */
open class BaseActivity : AppCompatActivity() {
    // protected exposes these helpers to our Activity subclasses. This cast accesses
    // the custom Application registered in AndroidManifest.xml.
    protected fun getApp(): GeoApplication {
        return application as GeoApplication
    }

    // A getter returns the shared model instead of making a new model for each screen.
    protected fun getModel(): GameModel {
        return getApp().getModel()
    }

    // Android calls onCreate when creating or recreating a screen.
    // savedInstanceState is null on a fresh launch and may contain state after recreation.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
    }

    // An explicit Intent names the Activity to open. startActivity leaves the current
    // screen on the back stack unless its controller also calls finish().
    protected fun go(destination: Class<out Activity>) {
        val intent = Intent(this, destination)
        startActivity(intent)
    }

    // Edge-to-edge allows drawing behind system bars. Add their occupied space
    // to the content padding so labels and buttons stay visible.
    protected fun applyScreenInsets(content: View) {
        // Capture the XML padding once. Reusing these original values prevents padding
        // from growing each time Android sends another insets update.
        val leftPadding = content.paddingLeft
        val topPadding = content.paddingTop
        val rightPadding = content.paddingRight
        val bottomPadding = content.paddingBottom

        // Same AndroidX pattern as class, while retaining the layout's own padding.
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                leftPadding + bars.left,
                topPadding + bars.top,
                rightPadding + bars.right,
                bottomPadding + bars.bottom
            )
            // Return the insets so Android can continue dispatching them to other views.
            insets
        }
        ViewCompat.requestApplyInsets(content)
    }
}
