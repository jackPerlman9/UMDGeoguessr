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

/** Controller: display a challenge, accept a map pin, and ask the model to score it. */
class GuessActivity : BaseActivity() {
    // View references are assigned from activity_guess.xml after the layout is inflated.
    private lateinit var photoView: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressLabel: TextView
    private lateinit var selectionLabel: TextView
    private lateinit var hintLabel: TextView
    private lateinit var guessButton: Button
    private lateinit var mapPanel: MapPanel

    // Remember which asynchronous image request belongs to this screen.
    // A String? can hold a URL or null; photoReady prevents guessing before loading succeeds.
    private var requestedPhoto: String? = null
    private var photoReady = false
    // This function is registered with the model so state changes trigger a redraw.
    private var screenReady = false
    private val gameHandler = GameHandler()

    // Require an existing round before showing controls. This guard also handles
    // a screen being recreated when no usable saved round exists.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (getModel().getRound() == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_guess)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()
        // MapHandler receives Google Maps taps through its named SDK listener.
        // passes the Google Maps LatLng directly to the model.
        mapPanel = MapPanel(this, savedInstanceState, MapHandler())
        screenReady = true
        val buttonHandler = ButtonHandler()
        guessButton.setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.back).setOnClickListener(buttonHandler)
    }

    // Link XML IDs to typed Kotlin references, including the horizontal round-progress bar.
    private fun initializeViews() {
        photoView = findViewById(R.id.photo)
        progressBar = findViewById(R.id.progress)
        progressLabel = findViewById(R.id.progressLabel)
        selectionLabel = findViewById(R.id.selection)
        hintLabel = findViewById(R.id.hint)
        guessButton = findViewById(R.id.submitGuess)
    }

    // The model validates and saves the pin. Invalid campus coordinates produce
    // a short Toast message instead of crashing the Activity.
    private fun selectLocation(point: LatLng) {
        try {
            getModel().selectGuess(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, error.message, Toast.LENGTH_SHORT).show()
        }
    }

    // The model computes and saves the result. If it returns null, required
    // guess data is missing, so stay on this screen without navigating.
    private fun submitGuess() {
        if (getModel().submitGuess() == null) return
        if (getModel().getSound()) playGuessSound()
        // Results reads the same shared round. Finish this guessing screen so Back
        // does not reopen an already submitted guess.
        go(ResultsActivity::class.java)
        finish()
    }

    // Duck Hunting sound slides use SoundPool.Builder, load, and play.
    // Wait for loading before playing; release after the short sound has finished.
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
        // The screen closes immediately after a guess; the main Handler still releases
        // the pool even when its old button has detached from the window.
        if (pool.load(applicationContext, R.raw.guess_sound, 1) == 0) pool.release()
    }

    // Register only after screen setup succeeded; onCreate can return early.
    override fun onStart() {
        super.onStart()
        if (screenReady) getModel().addGameListener(gameHandler)
    }

    // Stop model-driven redraws while this Activity is no longer visible.
    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    // Drop map event listeners when this Activity is destroyed.
    // SupportMapFragment itself handles the Google Map lifecycle.
    override fun onDestroy() {
        if (screenReady) mapPanel.release()
        super.onDestroy()
    }

    // Read one round snapshot and render progress, selected pin, photo, and button state.
    private fun updateView() {
        val round = getModel().getRound()
        if (round == null) return
        if (round.isComplete()) {
            guessButton.isEnabled = false
            return
        }
        // Completed results are the progress value; the number of photos is the maximum.
        // The text/contentDescription also communicates progress without relying on the bar.
        progressBar.max = round.challenges.size
        progressBar.progress = round.results.size
        progressLabel.text = String.format("%1\$d of %2\$d guesses completed", round.results.size, round.challenges.size
        )
        progressBar.contentDescription = progressLabel.text
        selectionLabel.text = if (round.selected == null) "No pin selected" else "Pin placed. Ready to guess?"
        // Only show the player's pin here. Passing no answer keeps the actual location hidden.
        mapPanel.show(round.selected, null)

        val challenge = round.getCurrent()

        if (challenge == null) return
        // Request an image only when its source changes; model notifications should
        // not repeatedly download the same photo.
        if (challenge.photo != requestedPhoto) {
            requestedPhoto = challenge.photo
            photoReady = false
            loadChallengePhoto(challenge.photo)
        }
        guessButton.isEnabled = round.selected != null && photoReady
    }

    // PhotoModel handles network/decoding work, then delivers its callback on the UI thread.
    private fun loadChallengePhoto(source: String) {
        getApp().getPhotos().load(source, PhotoHandler(source))
    }

    // This runs after image loading finishes, possibly much later than the original request.
    private fun showLoadedPhoto(source: String, bitmap: Bitmap?) {
        // Ignore a response belonging to an old screen or a previous photo.
        if (isDestroyed || isFinishing || requestedPhoto != source) return
        photoReady = bitmap != null
        photoView.setImageBitmap(bitmap)
        if (bitmap == null) hintLabel.setText("Photo unavailable. Return to challenges and choose another.")
        // Both a loaded photo and a selected pin are required before the button can submit.
        guessButton.isEnabled = photoReady && getModel().getRound()?.selected != null
    }

    // Step 1: implement the listener; the field above creates its handler object.
    // onStart registers that object and onStop removes it.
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
