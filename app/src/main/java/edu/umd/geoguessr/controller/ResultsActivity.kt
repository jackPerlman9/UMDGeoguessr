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

class ResultsActivity : BaseActivity() {

    private lateinit var scoreLabel: TextView
    private lateinit var totalLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var nextButton: Button
    private lateinit var mapPanel: MapPanel
    private lateinit var adPanel: AdPanel

    private var screenReady = false
    private val gameHandler = GameHandler()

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

        mapPanel = MapPanel(this, savedInstanceState, null)
        mapPanel.show(result.guess, result.challenge.location)

        adPanel = AdPanel(this, findViewById(R.id.adBox))
        screenReady = true
        val photoView = findViewById<ImageView>(R.id.photo)

        getApp().getPhotos().load(result.challenge.photo, PhotoHandler(photoView))

        val buttonHandler = ButtonHandler()
        findViewById<Button>(R.id.home).setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.retryScore).setOnClickListener(buttonHandler)
        nextButton.setOnClickListener(buttonHandler)
    }

    private fun nextChallenge() {
        if (getModel().getRound()?.isComplete() == false) go(GuessActivity::class.java)
        finish()
    }

    override fun onStart() {
        super.onStart()
        if (screenReady) getModel().addGameListener(gameHandler)
    }

    override fun onResume() {
        super.onResume()
        if (screenReady) adPanel.resume()
    }

    override fun onPause() {
        if (screenReady) adPanel.pause()
        super.onPause()
    }

    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    override fun onDestroy() {
        if (screenReady) mapPanel.release()
        if (screenReady) adPanel.destroy()
        super.onDestroy()
    }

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

        nextButton.text = if (round.isComplete()) "Round complete" else "Next photo"
    }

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
