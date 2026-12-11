package edu.umd.geoguessr.controller

import edu.umd.geoguessr.model.SubmissionListener
import edu.umd.geoguessr.model.PhotoImportListener
import com.google.android.gms.maps.GoogleMap
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Difficulty
import edu.umd.geoguessr.model.GameListener
import android.view.View
import com.google.android.gms.maps.model.LatLng
import edu.umd.geoguessr.platform.MapPanel

class SubmitActivity : BaseActivity() {

    private lateinit var titleInput: EditText
    private lateinit var photoView: ImageView
    private lateinit var statusLabel: TextView
    private lateinit var selectionLabel: TextView
    private lateinit var chooseButton: Button
    private lateinit var submitButton: Button
    private lateinit var mapPanel: MapPanel

    private lateinit var photoPicker: ActivityResultLauncher<Array<String>>

    private var displayedPhoto: ByteArray? = null
    private val gameHandler = GameHandler()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_submit)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()

        photoPicker = registerForActivityResult(
            ActivityResultContracts.OpenDocument(), PhotoSelectionHandler()
        )

        titleInput.setText(getModel().getDraftTitle())
        titleInput.addTextChangedListener(TitleHandler())
        mapPanel = MapPanel(this, savedInstanceState, MapHandler())

        val buttonHandler = ButtonHandler()
        chooseButton.setOnClickListener(buttonHandler)
        submitButton.setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.back).setOnClickListener(buttonHandler)
    }

    private fun initializeViews() {
        titleInput = findViewById(R.id.photoTitle)
        photoView = findViewById(R.id.photo)
        statusLabel = findViewById(R.id.status)
        selectionLabel = findViewById(R.id.selection)
        chooseButton = findViewById(R.id.choosePhoto)
        submitButton = findViewById(R.id.publish)
    }

    private fun selectLocation(point: LatLng) {
        try {
            getModel().updateDraftPoint(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, "Choose a location inside campus", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importPhoto(uri: Uri) {
        statusLabel.setText("Preparing photo…")
        getApp().getPhotos().importPhoto(uri, PhotoHandler())
    }

    private fun submitPhoto() {
        getModel().submitPhoto(SubmissionHandler())
    }

    override fun onStart() {
        super.onStart()
        getModel().addGameListener(gameHandler)
    }

    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    override fun onDestroy() {
        mapPanel.release()
        super.onDestroy()
    }

    private fun updateView() {
        statusLabel.text = getModel().getMessage()
        chooseButton.isEnabled = !getModel().getSubmitting()
        submitButton.isEnabled = !getModel().getSubmitting()
        val location = getModel().getDraftPoint()
        selectionLabel.text = if (location == null) {
            "Tap the photo location on campus"
        } else {
            String.format("Photo location selected · %1\$s difficulty", Difficulty.getDisplayName(getModel().getDifficulty()).lowercase())
        }

        mapPanel.show(location, null)

        val photo = getModel().getDraftPhoto()

        if (photo != null && photo !== displayedPhoto) {
            displayedPhoto = photo
            photoView.setImageBitmap(getApp().getPhotos().preview(photo))
        } else if (photo == null) {
            displayedPhoto = null
            photoView.setImageDrawable(null)
        }

        if (!getModel().getSubmitting() && getModel().getDraftTitle().isEmpty() && titleInput.text.isNotEmpty()) {
            titleInput.setText("")
        }
    }

    inner class PhotoSelectionHandler : ActivityResultCallback<Uri?> {
        override fun onActivityResult(result: Uri?) {
            if (result != null) importPhoto(result)
        }
    }

    inner class TitleHandler : TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun afterTextChanged(text: Editable?) {}
        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
            getModel().updateDraftTitle(text.toString())
        }
    }

    inner class GameHandler : GameListener {
        override fun onGameChanged() {
            updateView()
        }
    }

    inner class ButtonHandler : View.OnClickListener {
        override fun onClick(view: View) {
            when (view.id) {
                R.id.choosePhoto -> photoPicker.launch(arrayOf("image/*"))
                R.id.publish -> submitPhoto()
                R.id.back -> finish()
            }
        }
    }

    inner class MapHandler : GoogleMap.OnMapClickListener {
        override fun onMapClick(point: LatLng) {
            selectLocation(point)
        }
    }

    inner class PhotoHandler : PhotoImportListener {
        override fun onResult(bytes: ByteArray?, error: String?) {
            if (bytes != null) {
                getModel().updateDraftPhoto(bytes)
            } else if (!isDestroyed && !isFinishing) {
                statusLabel.text = if (error == null) "Unable to open photo" else error
            }
        }
    }

    inner class SubmissionHandler : SubmissionListener {
        override fun onResult(success: Boolean) {
            if (success && !isDestroyed && !isFinishing) {
                Toast.makeText(this@SubmitActivity, "Photo submitted", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
