package edu.umd.geoguessr

import android.app.Application
import edu.umd.geoguessr.model.GameModel
import edu.umd.geoguessr.model.LocalPreferences
import edu.umd.geoguessr.model.LocalRoundStore
import edu.umd.geoguessr.model.PhotoModel
import edu.umd.geoguessr.platform.ServiceFactory

class GeoApplication : Application() {

    private lateinit var model: GameModel

    private lateinit var photos: PhotoModel

    override fun onCreate() {
        super.onCreate()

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
