package edu.umd.geoguessr.controller
import android.os.Bundle
import edu.umd.geoguessr.databinding.ActivityResultsBinding
import edu.umd.geoguessr.platform.MapPanel
import edu.umd.geoguessr.platform.AdPanel
class ResultsActivity : BaseActivity() {
    private lateinit var ui: ActivityResultsBinding
    private lateinit var map: MapPanel
    private lateinit var ad: AdPanel
    private val observer: () -> Unit = { render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); ui=ActivityResultsBinding.inflate(layoutInflater); setContentView(ui.root); inset(ui.root)
        val result=model.round?.results?.lastOrNull()
        if(result == null) { finish(); return }
        map=MapPanel(this,ui.mapBox,savedInstanceState,null)
        map.show(result.guess,result.challenge.location)
        app.photos.load(result.challenge.photo) { if(!isDestroyed) ui.photo.setImageBitmap(it) }
        ad=AdPanel(this,ui.adBox)
        ui.home.setOnClickListener { finish() }
        ui.retryScore.setOnClickListener { model.saveLatestScore() }
        ui.next.setOnClickListener { if(model.round?.complete == false) go(GuessActivity::class.java); finish() }
    }
    override fun onStart() { super.onStart(); if(::map.isInitialized) { map.start(); model.addObserver(observer) } }
    override fun onResume() { super.onResume(); if(::map.isInitialized) map.resume(); if(::ad.isInitialized) ad.resume() }
    override fun onPause() { if(::map.isInitialized) map.pause(); if(::ad.isInitialized) ad.pause(); super.onPause() }
    override fun onStop() { model.removeObserver(observer); if(::map.isInitialized) map.stop(); super.onStop() }
    override fun onDestroy() { if(::map.isInitialized) map.destroy(); if(::ad.isInitialized) ad.destroy(); super.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); if(::map.isInitialized) map.lowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); if(::map.isInitialized) map.save(outState) }
    private fun render() {
        val r=model.round ?: return; val result=r.results.lastOrNull() ?: return
        ui.score.text="${result.points} / 5,000 points · ${result.distanceMeters.toInt()} m away\n${result.challenge.title}"
        ui.total.text="Round total: ${r.totalPoints} · ${r.results.size} of ${r.challenges.size} completed\nRed pin: your guess. Gold pin: photo location."
        ui.status.text=model.message
        ui.next.text=if(r.complete) "Round complete" else "Next photo"
    }
}
