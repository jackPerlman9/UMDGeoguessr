package edu.umd.geoguessr.platform

import android.app.Activity
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

/** Same AdView/AdRequest and lifecycle pattern as BannerAdvertisingV4. */
class AdPanel(private val activity: Activity, box: FrameLayout) {
    // A small view helper owns the SDK banner and a loading/error label.
    // ResultsActivity forwards lifecycle events instead of managing SDK calls inline.
    private val banner = AdView(activity)
    private val statusLabel = TextView(activity)
    // Asynchronous initialization can finish after the screen closes. This flag
    // prevents starting a new ad request on a destroyed panel.
    private var destroyed = false

    // Configure the banner and place it in the XML adBox container.
    init {
        statusLabel.text = "Loading Google test ad…"
        banner.setAdSize(AdSize.BANNER)
        // Google's official Android test banner ID; never request production ads here.
        banner.adUnitId = "ca-app-pub-3940256099942544/6300978111"
        banner.adListener = BannerHandler()
        box.addView(statusLabel)
        box.addView(banner)

        // Initialize the SDK off the UI thread, then request the banner on the UI.
        Thread {
            MobileAds.initialize(activity.applicationContext) {
                activity.runOnUiThread {
                    if (!destroyed) banner.loadAd(AdRequest.Builder().build())
                }
            }
        }.start()
    }

    // Google invokes these callbacks when an ad request succeeds or fails.
    // The status label is cleared when the banner itself is ready to display.
    inner class BannerHandler : AdListener() {
        override fun onAdLoaded() {
            statusLabel.text = ""
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
            statusLabel.text = "Google test ad could not load. Check the network and try another result."
        }
    }

    // Forward ResultsActivity.onResume so the SDK can resume banner work.
    fun resume() {
        banner.resume()
    }

    // Forward ResultsActivity.onPause while the screen is no longer active.
    fun pause() {
        banner.pause()
    }

    // Permanently release this banner instance and block late initialization work.
    fun destroy() {
        destroyed = true
        banner.destroy()
    }
}
