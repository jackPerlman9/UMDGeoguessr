package edu.umd.geoguessr.controller

import android.widget.CompoundButton
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.GameListener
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
    private val gameHandler = GameHandler()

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

        // Difficulty constants match the slider positions: Easy = 0, Medium = 1, Hard = 2.
        // The XML SeekBar max is 2, so its positions match these three entries.
        difficultyBar.progress = getModel().getDifficulty()
        soundSwitch.isChecked = getModel().getSound()
    }

    // A listener runs when the player interacts with a control. Controllers send
    // those requests to GameModel rather than writing preferences or Firebase here.
    private fun initializeListeners() {
        difficultyBar.setOnSeekBarChangeListener(DifficultyHandler())
        soundSwitch.setOnCheckedChangeListener(SoundHandler())
        val buttonHandler = ButtonHandler()
        findViewById<Button>(R.id.submitPhoto).setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.retry).setOnClickListener(buttonHandler)
        resumeButton.setOnClickListener(buttonHandler)
    }

    // A round with results and no pending pin resumes at its latest result.
    // Otherwise open guessing, where the saved pin can be displayed again.
    private fun resumeRound() {
        val round = getModel().getRound()
        if (round == null) return
        if (round.selected == null && round.results.isNotEmpty()) {
            go(ResultsActivity::class.java)
        } else {
            go(GuessActivity::class.java)
        }
    }

    // Listen while this screen is visible. addGameListener immediately draws current
    // model state; browse then requests the latest challenges and personal best.
    override fun onStart() {
        super.onStart()
        getModel().addGameListener(gameHandler)
        getModel().browse()
    }

    // Unregister when leaving the screen so later replies do not redraw a hidden
    // Activity. Also detach this screen's live challenge subscription.
    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        getModel().stopBrowsing()
        super.onStop()
    }

    // Render the model into labels and buttons. This method displays data;
    // Firebase reads and preference writes are performed behind the model.
    private fun updateView() {
        serviceLabel.text = getModel().getServiceDescription()
        difficultyLabel.text = String.format("Difficulty: %1\$s", Difficulty.getDisplayName(getModel().getDifficulty()))
        statusLabel.text = getModel().getMessage()
        // The personal best is nullable: there may be no saved score or no successful reply yet.
        val bestScore = getModel().getBestScore()
        if (bestScore != null) {
            statusLabel.append(String.format("\nPersonal best guess: %1\$d / 5,000", bestScore))
        }
        resumeButton.visibility = if (getModel().getRound() == null) View.GONE else View.VISIBLE
        updateChallengeButtons()
    }

    // Firebase determines how many challenge buttons are needed. Rebuild the list
    // from the latest model collection instead of hard-coding a button per photo.
    private fun updateChallengeButtons() {
        challengeList.removeAllViews()
        for ((index, challenge) in getModel().getChallenges().withIndex()) {
            val button = Button(this)
            button.text = String.format("Photo %1\$d · %2\$s", index + 1, Difficulty.getDisplayName(challenge.difficulty).lowercase()
            )
            button.isAllCaps = false
            button.setOnClickListener(ChallengeHandler(challenge.id))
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
                getModel().setDifficulty(progress)
            }
        }

        // The listener interface requires these methods, but this app needs no action
        // when dragging starts or stops; onProgressChanged handles the selection.
        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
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
                R.id.submitPhoto -> go(SubmitActivity::class.java)
                R.id.retry -> getModel().browse()
                R.id.resumeRound -> resumeRound()
            }
        }
    }

    // A dynamically generated challenge button carries its stable challenge ID.
    inner class ChallengeHandler(private val challengeId: String) : View.OnClickListener {
        override fun onClick(view: View) {
            getModel().startRound(challengeId)
            go(GuessActivity::class.java)
        }
    }

    inner class SoundHandler : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(button: CompoundButton, checked: Boolean) {
            getModel().setSound(checked)
        }
    }
}
