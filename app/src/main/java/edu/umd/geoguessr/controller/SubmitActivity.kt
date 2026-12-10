package edu.umd.geoguessr.controller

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
import edu.umd.geoguessr.model.GeoPoint
import edu.umd.geoguessr.platform.MapPanel

/** Controller for selecting a document, its campus location, and submitting it. */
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
    private val modelListener: () -> Unit = { updateView() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_submit)
        applyScreenInsets(findViewById(R.id.content))
        initializeViews()

        // Same launcher/callback pattern as the Permissions class example.
        photoPicker = registerForActivityResult(
            ActivityResultContracts.OpenDocument(), PhotoSelectionHandler()
        )
        titleInput.setText(model.draftTitle)
        titleInput.addTextChangedListener(TitleHandler())
        mapPanel = MapPanel(this, savedInstanceState, ::selectLocation)
        chooseButton.setOnClickListener { photoPicker.launch(arrayOf("image/*")) }
        submitButton.setOnClickListener { submitPhoto() }
        findViewById<Button>(R.id.back).setOnClickListener { finish() }
    }

    private fun initializeViews() {
        titleInput = findViewById(R.id.photoTitle)
        photoView = findViewById(R.id.photo)
        statusLabel = findViewById(R.id.status)
        selectionLabel = findViewById(R.id.selection)
        chooseButton = findViewById(R.id.choosePhoto)
        submitButton = findViewById(R.id.publish)
    }

    private fun selectLocation(point: GeoPoint) {
        try {
            model.updateDraftPoint(point)
        } catch (error: IllegalArgumentException) {
            Toast.makeText(this, R.string.location_outside_campus, Toast.LENGTH_SHORT).show()
        }
    }

    private fun importPhoto(uri: Uri) {
        statusLabel.setText(R.string.preparing_photo)
        app.photos.importPhoto(uri) { bytes, error ->
            if (bytes != null) {
                // The draft belongs to the shared model, so rotation keeps it.
                model.updateDraftPhoto(bytes)
            } else if (!isDestroyed && !isFinishing) {
                statusLabel.text = error ?: getString(R.string.photo_import_failed)
            }
        }
    }

    private fun submitPhoto() {
        model.submitPhoto { success ->
            if (success && !isDestroyed && !isFinishing) {
                Toast.makeText(this, R.string.photo_submitted, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        model.addObserver(modelListener)
    }

    override fun onStop() {
        model.removeObserver(modelListener)
        super.onStop()
    }

    override fun onDestroy() {
        mapPanel.release()
        super.onDestroy()
    }

    private fun updateView() {
        statusLabel.text = model.message
        chooseButton.isEnabled = !model.submitting
        submitButton.isEnabled = !model.submitting
        val location = model.draftPoint
        selectionLabel.text = if (location == null) {
            getString(R.string.select_photo_location)
        } else {
            getString(R.string.photo_location_selected, model.difficulty.displayName.lowercase())
        }
        mapPanel.show(location, null)

        val photo = model.draftPhoto
        if (photo != null && photo !== displayedPhoto) {
            displayedPhoto = photo
            photoView.setImageBitmap(app.photos.preview(photo))
        } else if (photo == null) {
            displayedPhoto = null
            photoView.setImageDrawable(null)
        }
        if (!model.submitting && model.draftTitle.isEmpty() && titleInput.text.isNotEmpty()) {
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
            model.updateDraftTitle(text.toString())
        }
    }
}
