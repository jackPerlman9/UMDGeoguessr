package edu.umd.geoguessr.controller

import edu.umd.geoguessr.model.PhotoLoadListener
import com.google.android.gms.maps.GoogleMap
import android.graphics.Bitmap
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.GameListener
import android.view.View
import com.google.android.gms.maps.model.LatLng
import edu.umd.geoguessr.platform.MapPanel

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

    private var screenReady = false
    private val gameHandler = GameHandler()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (getModel().getRound() == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_guess)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()

        mapPanel = MapPanel(this, savedInstanceState, MapHandler())
        screenReady = true
        val buttonHandler = ButtonHandler()
        guessButton.setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.back).setOnClickListener(buttonHandler)
    }

    private fun initializeViews() {
        photoView = findViewById(R.id.photo)
        progressBar = findViewById(R.id.progress)
        progressLabel = findViewById(R.id.progressLabel)
        selectionLabel = findViewById(R.id.selection)
        hintLabel = findViewById(R.id.hint)
        guessButton = findViewById(R.id.submitGuess)
    }

    private fun selectLocation(point: LatLng) {
        try {
            getModel().selectGuess(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, error.message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun submitGuess() {
        if (getModel().submitGuess() == null) return
        if (getModel().getSound()) playGuessSound()

        go(ResultsActivity::class.java)
        finish()
    }

    private fun playGuessSound() {
        val pool = SoundPool.Builder().setMaxStreams(1).build()
        pool.setOnLoadCompleteListener { soundPool, soundId, status ->
            if (status == 0) {
                soundPool.play(soundId, 0.5f, 0.5f, 1, 0, 1.0f)
                Handler(Looper.getMainLooper()).postDelayed({ soundPool.release() }, 300)
            } else {
                soundPool.release()
            }
        }

        if (pool.load(applicationContext, R.raw.guess_sound, 1) == 0) pool.release()
    }

    override fun onStart() {
        super.onStart()
        if (screenReady) getModel().addGameListener(gameHandler)
    }

    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    override fun onDestroy() {
        if (screenReady) mapPanel.release()
        super.onDestroy()
    }

    private fun updateView() {
        val round = getModel().getRound()
        if (round == null) return
        if (round.isComplete()) {
            guessButton.isEnabled = false
            return
        }

        progressBar.max = round.challenges.size
        progressBar.progress = round.results.size
        progressLabel.text = String.format("%1\$d of %2\$d guesses completed", round.results.size, round.challenges.size
        )
        progressBar.contentDescription = progressLabel.text
        selectionLabel.text = if (round.selected == null) "No pin selected" else "Pin placed. Ready to guess?"

        mapPanel.show(round.selected, null)

        val challenge = round.getCurrent()

        if (challenge == null) return

        if (challenge.photo != requestedPhoto) {
            requestedPhoto = challenge.photo
            photoReady = false
            loadChallengePhoto(challenge.photo)
        }
        guessButton.isEnabled = round.selected != null && photoReady
    }

    private fun loadChallengePhoto(source: String) {
        getApp().getPhotos().load(source, PhotoHandler(source))
    }

    private fun showLoadedPhoto(source: String, bitmap: Bitmap?) {

        if (isDestroyed || isFinishing || requestedPhoto != source) return
        photoReady = bitmap != null
        photoView.setImageBitmap(bitmap)
        if (bitmap == null) hintLabel.setText("Photo unavailable. Return to challenges and choose another.")

        guessButton.isEnabled = photoReady && getModel().getRound()?.selected != null
    }

    inner class GameHandler : GameListener {
        override fun onGameChanged() {
            updateView()
        }
    }

    inner class ButtonHandler : View.OnClickListener {
        override fun onClick(view: View) {
            when (view.id) {
                R.id.submitGuess -> submitGuess()
                R.id.back -> finish()
            }
        }
    }

    inner class MapHandler : GoogleMap.OnMapClickListener {
        override fun onMapClick(point: LatLng) {
            selectLocation(point)
        }
    }

    inner class PhotoHandler(private val source: String) : PhotoLoadListener {
        override fun onResult(bitmap: Bitmap?) {
            showLoadedPhoto(source, bitmap)
        }
    }
}
