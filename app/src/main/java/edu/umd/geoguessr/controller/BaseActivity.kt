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
    protected val app: GeoApplication
        get() = application as GeoApplication

    protected val model: GameModel
        get() = app.model

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
    }

    protected fun go(destination: Class<out Activity>) {
        val intent = Intent(this, destination)
        startActivity(intent)
    }

    protected fun applyScreenInsets(content: View) {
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
            insets
        }
        ViewCompat.requestApplyInsets(content)
    }
}
