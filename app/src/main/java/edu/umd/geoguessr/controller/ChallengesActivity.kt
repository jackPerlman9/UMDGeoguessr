package edu.umd.geoguessr.controller

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Difficulty

/** Controller for choosing difficulty, changing settings, and starting a round. */
class ChallengesActivity : BaseActivity() {
    private lateinit var difficultyBar: SeekBar
    private lateinit var difficultyLabel: TextView
    private lateinit var soundSwitch: SwitchCompat
    private lateinit var serviceLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var challengeList: LinearLayout
    private lateinit var resumeButton: Button

    // The model calls this listener after a Firebase result or game-state change.
    private val modelListener: () -> Unit = { updateView() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_challenges)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()
        initializeListeners()
    }

    private fun initializeViews() {
        difficultyBar = findViewById(R.id.difficulty)
        difficultyLabel = findViewById(R.id.difficultyLabel)
        soundSwitch = findViewById(R.id.sound)
        serviceLabel = findViewById(R.id.mode)
        statusLabel = findViewById(R.id.status)
        challengeList = findViewById(R.id.challenges)
        resumeButton = findViewById(R.id.resumeRound)

        difficultyBar.progress = model.difficulty.ordinal
        soundSwitch.isChecked = model.sound
    }

    private fun initializeListeners() {
        difficultyBar.setOnSeekBarChangeListener(DifficultyHandler())
        soundSwitch.setOnCheckedChangeListener { _, enabled ->
            model.setSound(enabled)
        }
        findViewById<Button>(R.id.submitPhoto).setOnClickListener {
            go(SubmitActivity::class.java)
        }
        findViewById<Button>(R.id.retry).setOnClickListener {
            model.browse()
        }
        resumeButton.setOnClickListener { resumeRound() }
    }

    private fun resumeRound() {
        val round = model.round ?: return
        if (round.selected == null && round.results.isNotEmpty()) {
            go(ResultsActivity::class.java)
        } else {
            go(GuessActivity::class.java)
        }
    }

    override fun onStart() {
        super.onStart()
        model.addObserver(modelListener)
        model.browse()
    }

    override fun onStop() {
        model.removeObserver(modelListener)
        model.stopBrowsing()
        super.onStop()
    }

    private fun updateView() {
        serviceLabel.text = model.serviceDescription
        difficultyLabel.text = getString(R.string.difficulty_value, model.difficulty.displayName)
        statusLabel.text = model.message
        val bestScore = model.bestScore
        if (bestScore != null) {
            statusLabel.append(getString(R.string.personal_best, bestScore))
        }
        resumeButton.visibility = if (model.round == null) View.GONE else View.VISIBLE
        updateChallengeButtons()
    }

    private fun updateChallengeButtons() {
        challengeList.removeAllViews()
        for ((index, challenge) in model.challenges.withIndex()) {
            val button = Button(this)
            button.text = getString(
                R.string.challenge_button, index + 1, challenge.difficulty.displayName.lowercase()
            )
            button.isAllCaps = false
            button.setOnClickListener {
                model.startRound(challenge.id)
                go(GuessActivity::class.java)
            }
            // Like TicTacToe's generated buttons: names are hidden until the guess.
            challengeList.addView(button)
        }
    }

    inner class DifficultyHandler : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) {
                model.setDifficulty(Difficulty.entries[progress])
            }
        }

        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }
}
