package edu.umd.geoguessr

import android.app.Application
import edu.umd.geoguessr.model.GameModel
import edu.umd.geoguessr.model.LocalPreferences
import edu.umd.geoguessr.model.LocalRoundStore
import edu.umd.geoguessr.model.PhotoModel
import edu.umd.geoguessr.platform.ServiceFactory

/** One shared model for all four screens, similar to the shared Mortgage object. */
class GeoApplication : Application() {
    lateinit var model: GameModel
        private set

    lateinit var photos: PhotoModel
        private set

    override fun onCreate() {
        super.onCreate()
        val repository = ServiceFactory.repository(this)
        val preferences = LocalPreferences(this)
        val roundStore = LocalRoundStore(this)

        model = GameModel(repository, preferences, roundStore)
        photos = PhotoModel(this)
    }
}
