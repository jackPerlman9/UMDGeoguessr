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

class ChallengesActivity : BaseActivity() {

    private lateinit var difficultyBar: SeekBar
    private lateinit var difficultyLabel: TextView
    private lateinit var soundSwitch: SwitchCompat
    private lateinit var serviceLabel: TextView
    private lateinit var statusLabel: TextView
    private lateinit var challengeList: LinearLayout
    private lateinit var resumeButton: Button

    private val gameHandler = GameHandler()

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

        difficultyBar.progress = getModel().getDifficulty()
        soundSwitch.isChecked = getModel().getSound()
    }

    private fun initializeListeners() {
        difficultyBar.setOnSeekBarChangeListener(DifficultyHandler())
        soundSwitch.setOnCheckedChangeListener(SoundHandler())
        val buttonHandler = ButtonHandler()
        findViewById<Button>(R.id.submitPhoto).setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.retry).setOnClickListener(buttonHandler)
        resumeButton.setOnClickListener(buttonHandler)
    }

    private fun resumeRound() {
        val round = getModel().getRound()
        if (round == null) return
        if (round.selected == null && round.results.isNotEmpty()) {
            go(ResultsActivity::class.java)
        } else {
            go(GuessActivity::class.java)
        }
    }

    override fun onStart() {
        super.onStart()
        getModel().addGameListener(gameHandler)
        getModel().browse()
    }

    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        getModel().stopBrowsing()
        super.onStop()
    }

    private fun updateView() {
        serviceLabel.text = getModel().getServiceDescription()
        difficultyLabel.text = String.format("Difficulty: %1\$s", Difficulty.getDisplayName(getModel().getDifficulty()))
        statusLabel.text = getModel().getMessage()

        val bestScore = getModel().getBestScore()
        if (bestScore != null) {
            statusLabel.append(String.format("\nPersonal best guess: %1\$d / 5,000", bestScore))
        }
        resumeButton.visibility = if (getModel().getRound() == null) View.GONE else View.VISIBLE
        updateChallengeButtons()
    }

    private fun updateChallengeButtons() {
        challengeList.removeAllViews()
        for ((index, challenge) in getModel().getChallenges().withIndex()) {
            val button = Button(this)
            button.text = String.format("Photo %1\$d · %2\$s", index + 1, Difficulty.getDisplayName(challenge.difficulty).lowercase()
            )
            button.isAllCaps = false
            button.setOnClickListener(ChallengeHandler(challenge.id))

            challengeList.addView(button)
        }
    }

    inner class DifficultyHandler : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {

            if (fromUser) {
                getModel().setDifficulty(progress)
            }
        }

        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }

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
