package edu.umd.geoguessr.platform

import edu.umd.geoguessr.model.SignInListener
import edu.umd.geoguessr.model.CompletionListener
import edu.umd.geoguessr.model.ChallengeListener
import edu.umd.geoguessr.model.BestScoreListener
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import edu.umd.geoguessr.model.Challenge
import edu.umd.geoguessr.model.ChallengeRepository
import edu.umd.geoguessr.model.Difficulty
import com.google.android.gms.maps.model.LatLng
import edu.umd.geoguessr.model.GuessResult
import edu.umd.geoguessr.model.Subscription
import java.util.UUID
import com.google.firebase.firestore.GeoPoint as FirebasePoint

class FirebaseRepository(app: FirebaseApp) : ChallengeRepository {
    override fun getDescription(): String {
        return "Student photos from Firebase"
    }

    private val authentication = FirebaseAuth.getInstance(app)
    private val database = FirebaseFirestore.getInstance(app)
    private val storage = FirebaseStorage.getInstance(app)

    private var signInTask: Task<AuthResult>? = null

    private fun signedIn(done: SignInListener) {
        val currentUser = authentication.currentUser
        if (currentUser != null) {
            done.onResult(currentUser.uid, null)
            return
        }

        val pendingSignIn = if (signInTask == null) authentication.signInAnonymously() else signInTask!!
        signInTask = pendingSignIn
        pendingSignIn.addOnSuccessListener { result ->
            signInTask = null
            done.onResult(result.user!!.uid, null)
        }
        pendingSignIn.addOnFailureListener { error ->
            signInTask = null
            done.onResult(null, if (error.localizedMessage == null) "Sign-in failed" else error.localizedMessage!!)
        }
    }

    override fun bestScore(done: BestScoreListener) {
        signedIn(BestScoreSignInHandler(done))
    }

    override fun observe(
        difficulty: Int,
        update: ChallengeListener
    ): Subscription {
        val handler = ChallengeSignInHandler(difficulty, update)
        signedIn(handler)
        return handler
    }

    private inner class ChallengeSignInHandler(
        private val difficulty: Int,
        private val update: ChallengeListener
    ) : SignInListener, Subscription, com.google.firebase.firestore.EventListener<com.google.firebase.firestore.QuerySnapshot> {
        private var cancelled = false
        private var registration: ListenerRegistration? = null

        override fun onResult(playerId: String?, error: String?) {
            if (cancelled) return
            if (error != null) {
                update.onResult(null, error)
                return
            }
            registration = database.collection("challenges")
                .whereEqualTo("difficulty", Difficulty.getStoredName(difficulty)).limit(100)
                .addSnapshotListener(this)
        }

        override fun onEvent(snapshot: com.google.firebase.firestore.QuerySnapshot?, error: com.google.firebase.firestore.FirebaseFirestoreException?) {
            if (cancelled) return
            val challenges = ArrayList<Challenge>()
            if (snapshot != null) {
                for (document in snapshot.documents) {
                    val challenge = readChallenge(document)
                    if (challenge != null) challenges.add(challenge)
                }
            }
            update.onResult(challenges, error?.localizedMessage)
        }

        override fun cancel() {
            cancelled = true
            registration?.remove()
        }
    }

    private fun readChallenge(document: DocumentSnapshot): Challenge? {
        return try {
            val location = document.getGeoPoint("location")
            if (location == null) return null
            val photoUrl = document.getString("photo")
            if (photoUrl == null) return null
            val difficultyName = document.getString("difficulty")
            if (difficultyName == null) return null
            require(photoUrl.startsWith("https://"))
            Challenge(
                id = document.id,
                title = if (document.getString("title") == null) "Campus photo" else document.getString("title")!!,
                photo = photoUrl,
                location = LatLng(location.latitude, location.longitude),
                difficulty = Difficulty.fromStoredName(difficultyName)
            )
        } catch (error: Exception) {

            null
        }
    }

    override fun submit(
        title: String,
        photo: ByteArray,
        point: LatLng,
        difficulty: Int,
        done: CompletionListener
    ) {
        signedIn(UploadSignInHandler(title, photo, point, difficulty, done))
    }

    private fun uploadPhoto(
        playerId: String,
        title: String,
        photo: ByteArray,
        point: LatLng,
        difficulty: Int,
        done: CompletionListener
    ) {
        val challengeId = UUID.randomUUID().toString()
        val reference = storage.reference.child("photos/$playerId/$challengeId.jpg")
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
        reference.putBytes(photo, metadata)
            .addOnSuccessListener {
                reference.downloadUrl
                    .addOnSuccessListener { url ->
                        saveChallenge(
                            challengeId, playerId, title, url.toString(), point,
                            difficulty, reference, done
                        )
                    }
                    .addOnFailureListener { error -> done.onResult(photoStorageError(error)) }
            }
            .addOnFailureListener { error -> done.onResult(photoStorageError(error)) }
    }

    private fun saveChallenge(
        challengeId: String,
        playerId: String,
        title: String,
        photoUrl: String,
        point: LatLng,
        difficulty: Int,
        reference: StorageReference,
        done: CompletionListener
    ) {

        val fields = mapOf(
            "title" to title,
            "photo" to photoUrl,
            "location" to FirebasePoint(point.latitude, point.longitude),
            "difficulty" to Difficulty.getStoredName(difficulty),
            "createdBy" to playerId,
            "createdAt" to FieldValue.serverTimestamp()
        )
        database.collection("challenges").document(challengeId).set(fields)
            .addOnSuccessListener { done.onResult(null) }
            .addOnFailureListener { error ->

                reference.delete()
                done.onResult(if (error.localizedMessage == null) "Could not save photo details" else error.localizedMessage!!)
            }
    }

    private fun photoStorageError(failure: Exception): String {
        var cause: Throwable? = failure
        while (cause != null && cause !is StorageException) cause = cause.cause
        val storageError = cause
        return when (storageError?.errorCode) {
            StorageException.ERROR_OBJECT_NOT_FOUND,
            StorageException.ERROR_BUCKET_NOT_FOUND,
            StorageException.ERROR_PROJECT_NOT_FOUND ->
                "Photo storage could not be found. Ask the app administrator to check Firebase Storage setup, then try again."
            else -> if (failure.localizedMessage == null) "Could not upload photo. Please try again." else failure.localizedMessage!!
        }
    }

    override fun saveScore(result: GuessResult, done: CompletionListener) {
        signedIn(ScoreSignInHandler(result, done))
    }

    private inner class BestScoreSignInHandler(private val done: BestScoreListener) : SignInListener {
        override fun onResult(playerId: String?, error: String?) {
            if (error != null) {
                done.onResult(null, error)
            } else {
                database.collection("players").document(playerId!!).collection("scores")
                    .orderBy("points", Query.Direction.DESCENDING).limit(1).get()
                    .addOnSuccessListener { snapshot ->
                        val bestDocument = snapshot.documents.firstOrNull()
                        val points = bestDocument?.getLong("points")?.toInt()
                        done.onResult(points, null)
                    }
                    .addOnFailureListener { failure -> done.onResult(null, failure.localizedMessage) }
            }
        }
    }

    private inner class UploadSignInHandler(private val title: String, private val photo: ByteArray, private val point: LatLng, private val difficulty: Int, private val done: CompletionListener) : SignInListener {
        override fun onResult(playerId: String?, error: String?) {
            if (error != null) {
                done.onResult(error)
            } else {
                uploadPhoto(playerId!!, title, photo, point, difficulty, done)
            }
        }
    }

    private inner class ScoreSignInHandler(private val result: GuessResult, private val done: CompletionListener) : SignInListener {
        override fun onResult(playerId: String?, error: String?) {
            if (error != null) {
                done.onResult(error)
            } else {
                val fields = mapOf(
                    "challengeId" to result.challenge.id,
                    "points" to result.points,
                    "distanceMeters" to result.distanceMeters,
                    "guess" to FirebasePoint(result.guess.latitude, result.guess.longitude),
                    "createdAt" to FieldValue.serverTimestamp()
                )

                database.collection("players").document(playerId!!)
                    .collection("scores").document(result.id).set(fields)
                    .addOnSuccessListener { done.onResult(null) }
                    .addOnFailureListener { failure ->
                        done.onResult(if (failure.localizedMessage == null) "Could not save score" else failure.localizedMessage!!)
                    }
            }
        }
    }
}
