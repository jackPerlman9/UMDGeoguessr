package edu.umd.geoguessr
import android.app.Application
import edu.umd.geoguessr.model.*
import edu.umd.geoguessr.platform.ServiceFactory
class GeoApplication : Application() {
    lateinit var model: GameModel; private set
    lateinit var photos: PhotoModel; private set
    override fun onCreate() {
        super.onCreate()
        model = GameModel(ServiceFactory.repository(this),LocalPreferences(this),LocalRoundStore(this))
        photos = PhotoModel(this)
    }
}
