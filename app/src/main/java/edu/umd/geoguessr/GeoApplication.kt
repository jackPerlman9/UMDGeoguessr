package edu.umd.geoguessr

import android.app.Application
import edu.umd.geoguessr.model.GameModel
import edu.umd.geoguessr.model.LocalPreferences
import edu.umd.geoguessr.model.LocalRoundStore
import edu.umd.geoguessr.model.PhotoModel
import edu.umd.geoguessr.platform.ServiceFactory

/** One shared model for all four screens, similar to the shared Mortgage object. */
class GeoApplication : Application() {
    // Android creates this Application before the screens. All controllers get the same
    // GameModel instance, so changing screens does not create a separate round.
    // lateinit means onCreate assigns the object before a screen uses it.
    // Getter methods expose the shared model without allowing screens to replace it.
    private lateinit var model: GameModel

    // Image reading and conversion are shared too, keeping file/network work out of controllers.
    private lateinit var photos: PhotoModel

    // Connect the real service adapter and local stores to the model once per app process.
    // The stores reload settings and the saved round when a new process starts.
    override fun onCreate() {
        super.onCreate()
        // The repository talks to Firebase; the two local stores use this phone's SharedPreferences.
        val repository = ServiceFactory.repository(this)
        val preferences = LocalPreferences(this)
        val roundStore = LocalRoundStore(this)

        model = GameModel(repository, preferences, roundStore)
        photos = PhotoModel(this)
    }
    fun getModel(): GameModel {
        return model
    }
    fun getPhotos(): PhotoModel {
        return photos
    }
}
