package edu.umd.geoguessr.platform
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import edu.umd.geoguessr.R
import edu.umd.geoguessr.model.*
object ServiceFactory {
    fun repository(context: Context): ChallengeRepository {
        return runCatching {
            // The Google services plugin reads app/google-services.json. Its
            // resources normally initialize the default app before Application.
            val registeredApp = FirebaseApp.getApps(context)
                .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(context)
            val app = registeredApp ?: manuallyConfiguredApp(context)
            if (app == null) MissingConfiguration() else FirebaseRepository(app)
        }.getOrElse { MissingConfiguration() }
    }

    // Retain compatibility with the original properties-based starter setup.
    private fun manuallyConfiguredApp(context: Context): FirebaseApp? {
        val appId=context.getString(R.string.firebase_app_id)
        val apiKey=context.getString(R.string.firebase_api_key)
        val projectId=context.getString(R.string.firebase_project_id)
        val bucket=context.getString(R.string.firebase_storage_bucket)
        if(listOf(appId,apiKey,projectId,bucket).any { it.isBlank() }) return null
        val options=FirebaseOptions.Builder().setApplicationId(appId).setApiKey(apiKey).setProjectId(projectId).setStorageBucket(bucket).build()
        return FirebaseApp.initializeApp(context,options)
    }
}
private class MissingConfiguration: ChallengeRepository {
    override val description="Firebase configuration required"
    private val error="Add the Firebase Android configuration file as app/google-services.json for edu.umd.geoguessr, sync Gradle, and rebuild debug."
    override fun observe(difficulty: Difficulty,update: (List<Challenge>?,String?)->Unit): Subscription { update(null,error); return Subscription {} }
    override fun submit(title: String,photo: ByteArray,point: GeoPoint,difficulty: Difficulty,done: (String?)->Unit) { done(error) }
    override fun saveScore(result: GuessResult,done: (String?)->Unit) { done(error) }
}
