package edu.umd.geoguessr.controller
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import edu.umd.geoguessr.databinding.ActivitySubmitBinding
import edu.umd.geoguessr.platform.MapPanel
class SubmitActivity : BaseActivity() {
    private lateinit var ui: ActivitySubmitBinding
    private lateinit var map: MapPanel
    private var photoIdentity: ByteArray? = null
    private val observer: () -> Unit = { render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); ui=ActivitySubmitBinding.inflate(layoutInflater); setContentView(ui.root); inset(ui.root)
        ui.photoTitle.setText(model.draftTitle)
        ui.photoTitle.addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
            override fun onTextChanged(s: CharSequence?,start: Int,before: Int,count: Int) { model.updateDraftTitle(s.toString()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        map=MapPanel(this,ui.mapBox,savedInstanceState) { point ->
            runCatching { model.updateDraftPoint(point) }.onFailure { Toast.makeText(this,"Choose a location inside campus",Toast.LENGTH_SHORT).show() }
        }
        ui.choosePhoto.setOnClickListener {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="image/*"; addCategory(Intent.CATEGORY_OPENABLE) },41)
        }
        ui.publish.setOnClickListener { model.submitPhoto { success -> if(!isDestroyed && success) { Toast.makeText(this,"Photo submitted",Toast.LENGTH_LONG).show(); finish() } } }
        ui.back.setOnClickListener { finish() }
    }
    @Deprecated("Platform Activity result API is sufficient for this starter")
    override fun onActivityResult(requestCode: Int,resultCode: Int,data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode == 41 && resultCode == Activity.RESULT_OK) data?.data?.let { uri ->
            ui.status.text="Preparing photo…"; app.photos.importPhoto(uri) { bytes,error ->
                if(bytes != null) model.updateDraftPhoto(bytes)
                else if(!isDestroyed) ui.status.text=error ?: "Unable to open photo"
            }
        }
    }
    override fun onStart() { super.onStart(); map.start(); model.addObserver(observer) }
    override fun onResume() { super.onResume(); map.resume() }
    override fun onPause() { map.pause(); super.onPause() }
    override fun onStop() { model.removeObserver(observer); map.stop(); super.onStop() }
    override fun onDestroy() { map.destroy(); super.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); map.lowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); map.save(outState) }
    private fun render() {
        ui.status.text=model.message
        ui.publish.isEnabled=!model.submitting
        ui.choosePhoto.isEnabled=!model.submitting
        ui.selection.text=if(model.draftPoint == null) "Tap the photo location on campus" else "Photo location selected · ${model.difficulty.name.lowercase()} difficulty"
        map.show(model.draftPoint,null)
        val photo=model.draftPhoto
        if(photo != null && photo !== photoIdentity) { photoIdentity=photo; ui.photo.setImageBitmap(app.photos.preview(photo)) }
        if(photo == null) { photoIdentity=null; ui.photo.setImageDrawable(null) }
        if(!model.submitting && model.draftTitle.isEmpty() && ui.photoTitle.text.isNotEmpty()) ui.photoTitle.setText("")
    }
}
