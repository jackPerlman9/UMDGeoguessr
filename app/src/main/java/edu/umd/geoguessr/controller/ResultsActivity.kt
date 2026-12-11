package edu.umd.geoguessr.controller

import android.graphics.Bitmap
import edu.umd.geoguessr.model.PhotoLoadListener
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.GameListener
import android.view.View
import edu.umd.geoguessr.platform.AdPanel
import edu.umd.geoguessr.platform.MapPanel

/** Results and guessing read the same challenge and round from GameModel. */
class ResultsActivity : BaseActivity() {
    // These controls display a result already stored in GameModel; the screen
    // does not calculate a second result or copy data into Intent extras.
    private lateinit var scoreLabel: TextView
    private lateinit var totalLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var nextButton: Button
    private lateinit var mapPanel: MapPanel
    private lateinit var adPanel: AdPanel
    // A score-save callback changes the model message and asks this screen to redraw.
    private var screenReady = false
    private val gameHandler = GameHandler()

    // Use the most recently completed result. The safe-call chain returns null
    // if no round or result is available, so an invalid results screen can close safely.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = getModel().getRound()?.results?.lastOrNull()
        if (result == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_results)
        applyScreenInsets(findViewById(R.id.content))
        scoreLabel = findViewById(R.id.score)
        totalLabel = findViewById(R.id.total)
        statusLabel = findViewById(R.id.status)
        nextButton = findViewById(R.id.next)

        // A null selection callback makes this a display-only map. The red pin is
        // the guess, the gold pin is the answer, and the line connects them.
        mapPanel = MapPanel(this, savedInstanceState, null)
        mapPanel.show(result.guess, result.challenge.location)
        // AdPanel owns the Google test banner and its SDK callbacks.
        adPanel = AdPanel(this, findViewById(R.id.adBox))
        screenReady = true
        val photoView = findViewById<ImageView>(R.id.photo)
        // Reload the same challenge photo through PhotoModel. If this Activity has
        // closed before the reply arrives, do not touch its old ImageView.
        getApp().getPhotos().load(result.challenge.photo, PhotoHandler(photoView))

        // finish returns to the previous screen. Retry asks the model to save the
        // same result ID again; it does not award points or append another result.
        val buttonHandler = ButtonHandler()
        findViewById<Button>(R.id.home).setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.retryScore).setOnClickListener(buttonHandler)
        nextButton.setOnClickListener(buttonHandler)
    }

    // Submitting already advanced the model's current-photo index. Open guessing
    // only when another photo remains, then close this results screen.
    private fun nextChallenge() {
        if (getModel().getRound()?.isComplete() == false) go(GuessActivity::class.java)
        finish()
    }

    // Observe model changes only while results is visible, including score-save status.
    override fun onStart() {
        super.onStart()
        if (screenReady) getModel().addGameListener(gameHandler)
    }

    // Resume the banner when this screen becomes active.
    override fun onResume() {
        super.onResume()
        if (screenReady) adPanel.resume()
    }

    // Pause banner work when another screen covers this Activity.
    override fun onPause() {
        if (screenReady) adPanel.pause()
        super.onPause()
    }

    // Remove the redraw callback so the model does not retain a hidden Activity.
    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    // Release map listeners and destroy the banner when this screen is discarded.
    // Initialization checks handle the early return when there was no result.
    override fun onDestroy() {
        if (screenReady) mapPanel.release()
        if (screenReady) adPanel.destroy()
        super.onDestroy()
    }

    // Format points, distance, photo title, and round total from the shared model.
    // getString fills the placeholders in strings.xml rather than hard-coding full labels.
    private fun updateView() {
        val round = getModel().getRound()
        if (round == null) return
        val result = round.results.lastOrNull()
        if (result == null) return
        scoreLabel.text = String.format("%1\$d / 5,000 points · %2\$d m away\n%3\$s", result.points, result.distanceMeters.toInt(), result.challenge.title
        )
        totalLabel.text = String.format("Round total: %1\$d · %2\$d of %3\$d completed\nRed pin: your guess. Gold pin: photo location.", round.getTotalPoints(), round.results.size, round.challenges.size
        )
        statusLabel.text = getModel().getMessage()
        // The same button advances an unfinished round or closes a completed one.
        nextButton.text = if (round.isComplete()) "Round complete" else "Next photo"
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
                R.id.home -> {
                    finish()
                }
                R.id.retryScore -> {
                    getModel().saveLatestScore()
                }
                R.id.next -> {
                    nextChallenge()
                }
            }
        }
    }

    inner class PhotoHandler(private val photoView: ImageView) : PhotoLoadListener {
        override fun onResult(bitmap: Bitmap?) {
            if (!isDestroyed && !isFinishing) photoView.setImageBitmap(bitmap)
        }
    }
}
