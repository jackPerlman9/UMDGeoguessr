package edu.umd.geoguessr.platform

import edu.umd.geoguessr.model.CompletionListener
import edu.umd.geoguessr.model.ChallengeListener
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.Challenge
import edu.umd.geoguessr.model.ChallengeRepository
import edu.umd.geoguessr.model.Difficulty
import com.google.android.gms.maps.model.LatLng
import edu.umd.geoguessr.model.GuessResult
import edu.umd.geoguessr.model.Subscription

/** Choose the configured Firebase adapter once, when GeoApplication starts. */
class ServiceFactory {
    companion object {
        // Application startup asks this factory for the model's repository dependency.
        // Reuse Firebase's default app if the SDK already initialized it.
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
                // Support the earlier manual-properties setup only if the normal default
                // configuration did not initialize an app.
                if (defaultApp == null) defaultApp = manuallyConfiguredApp(context)
                if (defaultApp == null) MissingConfiguration() else FirebaseRepository(defaultApp)
            } catch (error: Exception) {
                MissingConfiguration()
            }
        }

        // These resource values come from optional local Gradle properties.
        // They configure a Firebase client; they are not Admin SDK credentials.
        private fun manuallyConfiguredApp(context: Context): FirebaseApp? {
            val appId = context.getString(R.string.firebase_app_id)
            val apiKey = context.getString(R.string.firebase_api_key)
            val projectId = context.getString(R.string.firebase_project_id)
            val bucket = context.getString(R.string.firebase_storage_bucket)
            // Return null when any required setting is absent instead of building a partial client.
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
}

// This repository implementation reports setup errors through the same
// contract, allowing the model/screens to show guidance without Firebase calls.
private class MissingConfiguration : ChallengeRepository {
    override fun getDescription(): String {
        return "Firebase configuration required"
    }
    private val error = "Add the Firebase Android configuration file as app/google-services.json for edu.umd.geoguessr, sync Gradle, and rebuild debug."

    // Immediately report the setup problem; the empty cancellation handle has
    // no active Firebase listener to detach.
    override fun observe(
        difficulty: Int,
        update: ChallengeListener
    ): Subscription {
        update.onResult(null, error)
        return EmptySubscription()
    }

    // Report the configuration error instead of attempting a photo write.
    override fun submit(
        title: String,
        photo: ByteArray,
        point: LatLng,
        difficulty: Int,
        done: CompletionListener
    ) {
        done.onResult(error)
    }

    // Report the same setup error if a saved round attempts a score retry.
    override fun saveScore(result: GuessResult, done: CompletionListener) {
        done.onResult(error)
    }
    private class EmptySubscription : Subscription {
        override fun cancel() { }
    }
}
