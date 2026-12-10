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
    private val banner = AdView(activity)
    private val statusLabel = TextView(activity)
    private var destroyed = false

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

    inner class BannerHandler : AdListener() {
        override fun onAdLoaded() {
            statusLabel.text = ""
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
            statusLabel.text = "Google test ad could not load. Check the network and try another result."
        }
    }

    fun resume() {
        banner.resume()
    }

    fun pause() {
        banner.pause()
    }

    fun destroy() {
        destroyed = true
        banner.destroy()
    }
}
