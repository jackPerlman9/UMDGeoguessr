package edu.umd.geoguessr.platform
import android.app.Activity
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.gms.ads.*
class AdPanel(activity: Activity,box: FrameLayout) {
    private val ad=AdView(activity)
    private var destroyed=false
    private val status=TextView(activity).apply { text="Loading Google test ad…" }
    init {
        ad.setAdSize(AdSize.BANNER)
        ad.adUnitId="ca-app-pub-3940256099942544/6300978111"
        box.addView(status)
        box.addView(ad)
        ad.adListener=object: AdListener() {
            override fun onAdLoaded() { status.text="" }
            override fun onAdFailedToLoad(error: LoadAdError) { status.text="Google test ad could not load. Check the network and try another result." }
        }
        Thread {
            MobileAds.initialize(activity.applicationContext) {
                activity.runOnUiThread { if(!destroyed) ad.loadAd(AdRequest.Builder().build()) }
            }
        }.start()
    }
    fun resume() { ad.resume() }; fun pause() { ad.pause() }; fun destroy() { destroyed=true; ad.destroy() }
}
