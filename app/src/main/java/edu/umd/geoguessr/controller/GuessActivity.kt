package edu.umd.geoguessr.controller

import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.GeoPoint
import edu.umd.geoguessr.platform.MapPanel

/** Controller: display a challenge, accept a map pin, and ask the model to score it. */
class GuessActivity : BaseActivity() {
    private lateinit var photoView: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressLabel: TextView
    private lateinit var selectionLabel: TextView
    private lateinit var hintLabel: TextView
    private lateinit var guessButton: Button
    private lateinit var mapPanel: MapPanel

    private var requestedPhoto: String? = null
    private var photoReady = false
    private val modelListener: () -> Unit = { updateView() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (model.round == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_guess)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()
        mapPanel = MapPanel(this, savedInstanceState, ::selectLocation)
        guessButton.setOnClickListener { submitGuess() }
        findViewById<Button>(R.id.back).setOnClickListener { finish() }
    }

    private fun initializeViews() {
        photoView = findViewById(R.id.photo)
        progressBar = findViewById(R.id.progress)
        progressLabel = findViewById(R.id.progressLabel)
        selectionLabel = findViewById(R.id.selection)
        hintLabel = findViewById(R.id.hint)
        guessButton = findViewById(R.id.submitGuess)
    }

    private fun selectLocation(point: GeoPoint) {
        try {
            model.selectGuess(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, error.message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun submitGuess() {
        if (model.submitGuess() == null) return
        if (model.sound) playGuessSound()
        go(ResultsActivity::class.java)
        finish()
    }

    private fun playGuessSound() {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 50)
        tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
        guessButton.postDelayed({ tone.release() }, 250)
    }

    override fun onStart() {
        super.onStart()
        if (::mapPanel.isInitialized) model.addObserver(modelListener)
    }

    override fun onStop() {
        model.removeObserver(modelListener)
        super.onStop()
    }

    override fun onDestroy() {
        if (::mapPanel.isInitialized) mapPanel.release()
        super.onDestroy()
    }

    private fun updateView() {
        val round = model.round ?: return
        if (round.complete) {
            guessButton.isEnabled = false
            return
        }
        progressBar.max = round.challenges.size
        progressBar.progress = round.results.size
        progressLabel.text = getString(
            R.string.round_progress, round.results.size, round.challenges.size
        )
        progressBar.contentDescription = progressLabel.text
        selectionLabel.setText(
            if (round.selected == null) R.string.no_pin_selected else R.string.pin_selected
        )
        mapPanel.show(round.selected, null)

        val challenge = round.current ?: return
        if (challenge.photo != requestedPhoto) {
            requestedPhoto = challenge.photo
            photoReady = false
            loadChallengePhoto(challenge.photo)
        }
        guessButton.isEnabled = round.selected != null && photoReady
    }

    private fun loadChallengePhoto(source: String) {
        app.photos.load(source) { bitmap -> showLoadedPhoto(source, bitmap) }
    }

    private fun showLoadedPhoto(source: String, bitmap: Bitmap?) {
        // Ignore a response belonging to an old screen or a previous photo.
        if (isDestroyed || isFinishing || requestedPhoto != source) return
        photoReady = bitmap != null
        photoView.setImageBitmap(bitmap)
        if (bitmap == null) hintLabel.setText(R.string.photo_unavailable)
        guessButton.isEnabled = photoReady && model.round?.selected != null
    }
}
