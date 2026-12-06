package edu.umd.geoguessr.controller
import android.os.Bundle
import android.media.ToneGenerator
import android.media.AudioManager
import android.widget.Toast
import edu.umd.geoguessr.databinding.ActivityGuessBinding
import edu.umd.geoguessr.platform.MapPanel
class GuessActivity : BaseActivity() {
    private lateinit var ui: ActivityGuessBinding
    private lateinit var map: MapPanel
    private var loadedPhoto: String? = null
    private var photoReady = false
    private val observer: () -> Unit = { render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); ui=ActivityGuessBinding.inflate(layoutInflater); setContentView(ui.root); inset(ui.root)
        if(model.round == null) { finish(); return }
        map=MapPanel(this,ui.mapBox,savedInstanceState) { point ->
            runCatching { model.selectGuess(point) }.onFailure { Toast.makeText(this,it.message,Toast.LENGTH_SHORT).show() }
        }
        ui.back.setOnClickListener { finish() }
        ui.submitGuess.setOnClickListener {
            if(model.submitGuess() != null) {
                if(model.sound) { val tone=ToneGenerator(AudioManager.STREAM_MUSIC,50); tone.startTone(ToneGenerator.TONE_PROP_ACK,150); ui.root.postDelayed({ tone.release() },250) }
                go(ResultsActivity::class.java); finish()
            }
        }
    }
    override fun onStart() { super.onStart(); if(::map.isInitialized) { map.start(); model.addObserver(observer) } }
    override fun onResume() { super.onResume(); if(::map.isInitialized) map.resume() }
    override fun onPause() { if(::map.isInitialized) map.pause(); super.onPause() }
    override fun onStop() { model.removeObserver(observer); if(::map.isInitialized) map.stop(); super.onStop() }
    override fun onDestroy() { if(::map.isInitialized) map.destroy(); super.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); if(::map.isInitialized) map.lowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); if(::map.isInitialized) map.save(outState) }
    private fun render() {
        val r=model.round ?: return
        if(r.complete) { ui.submitGuess.isEnabled=false; return }
        ui.progress.max=r.challenges.size; ui.progress.progress=r.results.size
        ui.progressLabel.text="${r.results.size} of ${r.challenges.size} guesses completed"
        ui.progress.contentDescription=ui.progressLabel.text
        ui.submitGuess.isEnabled=r.selected != null && photoReady
        ui.selection.text=if(r.selected == null) "No pin selected" else "Pin placed. Ready to guess?"
        map.show(r.selected,null)
        val source=r.current!!.photo
        if(source != loadedPhoto) { loadedPhoto=source; photoReady=false; app.photos.load(source) { if(!isDestroyed && loadedPhoto == source) { photoReady=it != null; ui.photo.setImageBitmap(it); if(it == null) ui.hint.text="Photo unavailable. Return to challenges and choose another."; ui.submitGuess.isEnabled=it != null && model.round?.selected != null } } }
    }
}
