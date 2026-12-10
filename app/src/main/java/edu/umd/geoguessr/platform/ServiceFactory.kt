package edu.umd.geoguessr.platform

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Challenge
import edu.umd.geoguessr.model.ChallengeRepository
import edu.umd.geoguessr.model.Difficulty
import edu.umd.geoguessr.model.GeoPoint
import edu.umd.geoguessr.model.GuessResult
import edu.umd.geoguessr.model.Subscription

/** Choose the configured Firebase adapter once, when GeoApplication starts. */
object ServiceFactory {
    fun repository(context: Context): ChallengeRepository {
        return try {
            var defaultApp: FirebaseApp? = null
            for (firebaseApp in FirebaseApp.getApps(context)) {
                if (firebaseApp.name == FirebaseApp.DEFAULT_APP_NAME) {
                    defaultApp = firebaseApp
                    break
                }
            }
            // google-services.json normally supplies the default app's resources.
            if (defaultApp == null) defaultApp = FirebaseApp.initializeApp(context)
            if (defaultApp == null) defaultApp = manuallyConfiguredApp(context)
            if (defaultApp == null) MissingConfiguration() else FirebaseRepository(defaultApp)
        } catch (error: Exception) {
            MissingConfiguration()
        }
    }

    private fun manuallyConfiguredApp(context: Context): FirebaseApp? {
        val appId = context.getString(R.string.firebase_app_id)
        val apiKey = context.getString(R.string.firebase_api_key)
        val projectId = context.getString(R.string.firebase_project_id)
        val bucket = context.getString(R.string.firebase_storage_bucket)
        if (appId.isBlank() || apiKey.isBlank() || projectId.isBlank() || bucket.isBlank()) {
            return null
        }
        val options = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
            .setProjectId(projectId)
            .setStorageBucket(bucket)
            .build()
        return FirebaseApp.initializeApp(context, options)
    }
}

private class MissingConfiguration : ChallengeRepository {
    override val description = "Firebase configuration required"
    private val error = "Add the Firebase Android configuration file as app/google-services.json for edu.umd.geoguessr, sync Gradle, and rebuild debug."

    override fun observe(
        difficulty: Difficulty,
        update: (List<Challenge>?, String?) -> Unit
    ): Subscription {
        update(null, error)
        return Subscription { }
    }

    override fun submit(
        title: String,
        photo: ByteArray,
        point: GeoPoint,
        difficulty: Difficulty,
        done: (String?) -> Unit
    ) {
        done(error)
    }

    override fun saveScore(result: GuessResult, done: (String?) -> Unit) {
        done(error)
    }
}
