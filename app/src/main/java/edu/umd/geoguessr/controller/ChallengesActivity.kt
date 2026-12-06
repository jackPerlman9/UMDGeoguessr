package edu.umd.geoguessr.controller
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import edu.umd.geoguessr.databinding.ActivityChallengesBinding
import edu.umd.geoguessr.model.Difficulty
class ChallengesActivity : BaseActivity() {
    private lateinit var ui: ActivityChallengesBinding
    private val observer: () -> Unit = { render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); ui=ActivityChallengesBinding.inflate(layoutInflater); setContentView(ui.root); inset(ui.root)
        ui.difficulty.progress=model.difficulty.ordinal; ui.sound.isChecked=model.sound
        ui.difficulty.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) { if(fromUser) model.setDifficulty(Difficulty.entries[progress]) }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        ui.sound.setOnCheckedChangeListener { _, checked -> model.setSound(checked) }
        ui.submitPhoto.setOnClickListener { go(SubmitActivity::class.java) }
        ui.retry.setOnClickListener { model.browse() }
        ui.resumeRound.setOnClickListener { go(if(model.round?.selected == null && !model.round?.results.isNullOrEmpty()) ResultsActivity::class.java else GuessActivity::class.java) }
    }
    override fun onStart() { super.onStart(); model.addObserver(observer); model.browse() }
    override fun onStop() { model.removeObserver(observer); model.stopBrowsing(); super.onStop() }
    private fun render() {
        ui.mode.text=model.serviceDescription
        ui.difficultyLabel.text="Difficulty: ${model.difficulty.name.lowercase().replaceFirstChar { it.uppercase() }}"
        ui.status.text=model.message + (model.bestScore?.let { "\nPersonal best guess: $it / 5,000" } ?: "")
        ui.resumeRound.visibility=if(model.round != null) View.VISIBLE else View.GONE
        ui.challenges.removeAllViews()
        model.challenges.forEachIndexed { i,c ->
            ui.challenges.addView(Button(this).apply {
                text="Photo ${i+1} · ${c.difficulty.name.lowercase()}"; isAllCaps=false; minHeight=120
                // Do not reveal the landmark name before the player has guessed.
                setOnClickListener { model.startRound(c.id); go(GuessActivity::class.java) }
            })
        }
    }
}
