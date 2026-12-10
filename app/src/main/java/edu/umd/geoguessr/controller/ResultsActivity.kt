package edu.umd.geoguessr.controller

import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import edu.umd.geoguessr.R
import edu.umd.geoguessr.platform.AdPanel
import edu.umd.geoguessr.platform.MapPanel

/** Results and guessing read the same challenge and round from GameModel. */
class ResultsActivity : BaseActivity() {
    private lateinit var scoreLabel: TextView
    private lateinit var totalLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var nextButton: Button
    private lateinit var mapPanel: MapPanel
    private lateinit var adPanel: AdPanel
    private val modelListener: () -> Unit = { updateView() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = model.round?.results?.lastOrNull()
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
        val photoView = findViewById<ImageView>(R.id.photo)
        app.photos.load(result.challenge.photo) { bitmap ->
            if (!isDestroyed && !isFinishing) photoView.setImageBitmap(bitmap)
        }

        findViewById<Button>(R.id.home).setOnClickListener { finish() }
        findViewById<Button>(R.id.retryScore).setOnClickListener { model.saveLatestScore() }
        nextButton.setOnClickListener { nextChallenge() }
    }

    private fun nextChallenge() {
        if (model.round?.complete == false) go(GuessActivity::class.java)
        finish()
    }

    override fun onStart() {
        super.onStart()
        if (::mapPanel.isInitialized) model.addObserver(modelListener)
    }

    override fun onResume() {
        super.onResume()
        if (::adPanel.isInitialized) adPanel.resume()
    }

    override fun onPause() {
        if (::adPanel.isInitialized) adPanel.pause()
        super.onPause()
    }

    override fun onStop() {
        model.removeObserver(modelListener)
        super.onStop()
    }

    override fun onDestroy() {
        if (::mapPanel.isInitialized) mapPanel.release()
        if (::adPanel.isInitialized) adPanel.destroy()
        super.onDestroy()
    }

    private fun updateView() {
        val round = model.round ?: return
        val result = round.results.lastOrNull() ?: return
        scoreLabel.text = getString(
            R.string.result_score, result.points, result.distanceMeters.toInt(), result.challenge.title
        )
        totalLabel.text = getString(
            R.string.result_total, round.totalPoints, round.results.size, round.challenges.size
        )
        statusLabel.text = model.message
        nextButton.setText(if (round.complete) R.string.round_complete else R.string.next_photo)
    }
}
