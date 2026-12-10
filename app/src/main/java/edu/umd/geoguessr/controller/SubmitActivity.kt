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

/** Controller for selecting a document, its campus location, and submitting it. */
class SubmitActivity : BaseActivity() {
    // References to activity_submit.xml controls. User input becomes a draft
    // in the shared model, while these properties refer only to this screen's views.
    private lateinit var titleInput: EditText
    private lateinit var photoView: ImageView
    private lateinit var statusLabel: TextView
    private lateinit var selectionLabel: TextView
    private lateinit var chooseButton: Button
    private lateinit var submitButton: Button
    private lateinit var mapPanel: MapPanel
    // The launcher opens Android's document picker; its callback receives a Uri
    // (a reference to the selected document), not the image bytes themselves.
    private lateinit var photoPicker: ActivityResultLauncher<Array<String>>
    // Track the byte-array object used for the preview so unrelated model updates
    // do not repeatedly decode the same JPEG.
    private var displayedPhoto: ByteArray? = null
    private val gameHandler = GameHandler()

    // Inflate the view, register input callbacks, restore the shared draft, and set up the map.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_submit)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()

        // Same launcher/callback pattern as the Permissions class example.
        photoPicker = registerForActivityResult(
            ActivityResultContracts.OpenDocument(), PhotoSelectionHandler()
        )
        // Restore text before attaching the watcher. Subsequent edits update the model
        // so a newly created Activity can recover the draft after rotation.
        titleInput.setText(getModel().getDraftTitle())
        titleInput.addTextChangedListener(TitleHandler())
        mapPanel = MapPanel(this, savedInstanceState, MapHandler())
        // image/* lets the picker show supported image documents. PhotoModel later
        // validates the selected content and converts it to our upload JPEG format.
        val buttonHandler = ButtonHandler()
        chooseButton.setOnClickListener(buttonHandler)
        submitButton.setOnClickListener(buttonHandler)
        findViewById<Button>(R.id.back).setOnClickListener(buttonHandler)
    }

    // Resolve XML IDs after setContentView; controllers keep typed references for later redraws.
    private fun initializeViews() {
        titleInput = findViewById(R.id.photoTitle)
        photoView = findViewById(R.id.photo)
        statusLabel = findViewById(R.id.status)
        selectionLabel = findViewById(R.id.selection)
        chooseButton = findViewById(R.id.choosePhoto)
        submitButton = findViewById(R.id.publish)
    }

    // Ask the model to accept a campus point; show a Toast if validation rejects it.
    private fun selectLocation(point: LatLng) {
        try {
            getModel().updateDraftPoint(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, R.string.location_outside_campus, Toast.LENGTH_SHORT).show()
        }
    }

    // The model reads/converts the image in the background. Its callback supplies
    // either JPEG bytes or an error; successful bytes become the shared draft.
    private fun importPhoto(uri: Uri) {
        statusLabel.setText(R.string.preparing_photo)
        getApp().getPhotos().importPhoto(uri, PhotoHandler())
    }

    // Start validation/upload through GameModel. Close this Activity only after
    // success; a failed submission keeps the draft available for another attempt.
    private fun submitPhoto() {
        getModel().submitPhoto(SubmissionHandler())
    }

    // Register for model changes, including asynchronous import/upload completion.
    override fun onStart() {
        super.onStart()
        getModel().addGameListener(gameHandler)
    }

    // Do not redraw the old screen after navigation or rotation.
    override fun onStop() {
        getModel().removeGameListener(gameHandler)
        super.onStop()
    }

    // Remove this Activity's map listeners. The draft stays in the shared model
    // during Activity recreation, but is not saved across app process death.
    override fun onDestroy() {
        mapPanel.release()
        super.onDestroy()
    }

    // Display model state and block repeated upload/picker actions while submitting.
    private fun updateView() {
        statusLabel.text = getModel().getMessage()
        chooseButton.isEnabled = !getModel().getSubmitting()
        submitButton.isEnabled = !getModel().getSubmitting()
        val location = getModel().getDraftPoint()
        selectionLabel.text = if (location == null) {
            getString(R.string.select_photo_location)
        } else {
            getString(R.string.photo_location_selected, Difficulty.getDisplayName(getModel().getDifficulty()).lowercase())
        }
        // Show only the proposed photo location; submission has no separate answer marker.
        mapPanel.show(location, null)

        val photo = getModel().getDraftPhoto()
        // !== compares object identity: redraw when a different byte array is imported.
        if (photo != null && photo !== displayedPhoto) {
            displayedPhoto = photo
            photoView.setImageBitmap(getApp().getPhotos().preview(photo))
        } else if (photo == null) {
            displayedPhoto = null
            photoView.setImageDrawable(null)
        }
        // A successful upload clears the model draft. Clear the old text field as well
        // if this Activity is still on screen when that notification arrives.
        if (!getModel().getSubmitting() && getModel().getDraftTitle().isEmpty() && titleInput.text.isNotEmpty()) {
            titleInput.setText("")
        }
    }

    // Android calls this handler after the document picker returns. A null result
    // means the player canceled, so there is no photo to import.
    inner class PhotoSelectionHandler : ActivityResultCallback<Uri?> {
        override fun onActivityResult(result: Uri?) {
            if (result != null) importPhoto(result)
        }
    }

    // TextWatcher connects typing to the model. This app only needs onTextChanged;
    // the other two methods are required by the interface and intentionally empty.
    inner class TitleHandler : TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun afterTextChanged(text: Editable?) {}
        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
            getModel().updateDraftTitle(text.toString())
        }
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
                statusLabel.text = if (error == null) getString(R.string.photo_import_failed) else error
            }
        }
    }

    inner class SubmissionHandler : SubmissionListener {
        override fun onResult(success: Boolean) {
            if (success && !isDestroyed && !isFinishing) {
                Toast.makeText(this@SubmitActivity, R.string.photo_submitted, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
