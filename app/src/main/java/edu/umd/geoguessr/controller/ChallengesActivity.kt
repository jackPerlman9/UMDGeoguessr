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
    // These references connect controller code to controls declared in activity_challenges.xml.
    // initializeViews assigns them after setContentView has inflated that XML.
    private lateinit var difficultyBar: SeekBar
    private lateinit var difficultyLabel: TextView
    private lateinit var soundSwitch: SwitchCompat
    private lateinit var serviceLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var challengeList: LinearLayout
    private lateinit var resumeButton: Button

    // The model calls this listener after a Firebase result or game-state change.
    private val modelListener: () -> Unit = { updateView() }

    // Set up this screen once per Activity instance: inflate XML, adjust padding,
    // find controls, then connect their input events to model actions.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_challenges)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()
        initializeListeners()
    }

    // findViewById looks up each XML android:id. Initial switch/slider values come
    // from model preferences, which the local store loads from the phone.
    private fun initializeViews() {
        difficultyBar = findViewById(R.id.difficulty)
        difficultyLabel = findViewById(R.id.difficultyLabel)
        soundSwitch = findViewById(R.id.sound)
        serviceLabel = findViewById(R.id.mode)
        statusLabel = findViewById(R.id.status)
        challengeList = findViewById(R.id.challenges)
        resumeButton = findViewById(R.id.resumeRound)

        // Enum ordinal is the zero-based position: Easy = 0, Medium = 1, Hard = 2.
        // The XML SeekBar max is 2, so its positions match these three entries.
        difficultyBar.progress = model.difficulty.ordinal
        soundSwitch.isChecked = model.sound
    }

    // A listener runs when the player interacts with a control. Controllers send
    // those requests to GameModel rather than writing preferences or Firebase here.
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

    // A round with results and no pending pin resumes at its latest result.
    // Otherwise open guessing, where the saved pin can be displayed again.
    private fun resumeRound() {
        val round = model.round ?: return
        if (round.selected == null && round.results.isNotEmpty()) {
            go(ResultsActivity::class.java)
        } else {
            go(GuessActivity::class.java)
        }
    }

    // Listen while this screen is visible. addObserver immediately draws current
    // model state; browse then requests the latest challenges and personal best.
    override fun onStart() {
        super.onStart()
        model.addObserver(modelListener)
        model.browse()
    }

    // Unregister when leaving the screen so later replies do not redraw a hidden
    // Activity. Also detach this screen's live challenge subscription.
    override fun onStop() {
        model.removeObserver(modelListener)
        model.stopBrowsing()
        super.onStop()
    }

    // Render the model into labels and buttons. This method displays data;
    // Firebase reads and preference writes are performed behind the model.
    private fun updateView() {
        serviceLabel.text = model.serviceDescription
        difficultyLabel.text = getString(R.string.difficulty_value, model.difficulty.displayName)
        statusLabel.text = model.message
        // The personal best is nullable: there may be no saved score or no successful reply yet.
        val bestScore = model.bestScore
        if (bestScore != null) {
            statusLabel.append(getString(R.string.personal_best, bestScore))
        }
        resumeButton.visibility = if (model.round == null) View.GONE else View.VISIBLE
        updateChallengeButtons()
    }

    // Firebase determines how many challenge buttons are needed. Rebuild the list
    // from the latest model collection instead of hard-coding a button per photo.
    private fun updateChallengeButtons() {
        challengeList.removeAllViews()
        for ((index, challenge) in model.challenges.withIndex()) {
            val button = Button(this)
            button.text = getString(
                R.string.challenge_button, index + 1, challenge.difficulty.displayName.lowercase()
            )
            button.isAllCaps = false
            button.setOnClickListener {
                // Use the stable challenge ID to start with the tapped photo, then navigate.
                model.startRound(challenge.id)
                go(GuessActivity::class.java)
            }
            // Like TicTacToe's generated buttons: names are hidden until the guess.
            challengeList.addView(button)
        }
    }

    // inner lets this listener access the Activity's model. Android passes the new
    // slider position and whether a user gesture caused the change.
    inner class DifficultyHandler : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
            // Ignore changes made by initialization code; only a player gesture changes difficulty.
            if (fromUser) {
                model.setDifficulty(Difficulty.entries[progress])
            }
        }

        // The listener interface requires these methods, but this app needs no action
        // when dragging starts or stops; onProgressChanged handles the selection.
        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }
}
