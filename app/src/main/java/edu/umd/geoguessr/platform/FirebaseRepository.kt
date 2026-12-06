package edu.umd.geoguessr.platform
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageException
import edu.umd.geoguessr.model.*
import java.util.UUID
import com.google.firebase.firestore.GeoPoint as FirebasePoint

/** Only this model adapter knows Firebase. Scores are client-computed for a class demo. */
class FirebaseRepository(app: FirebaseApp): ChallengeRepository {
    override val description="Student photos from Firebase"
    private val auth=FirebaseAuth.getInstance(app)
    private val db=FirebaseFirestore.getInstance(app)
    private val storage=FirebaseStorage.getInstance(app)
    private var signingIn: com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult>? = null
    override fun bestScore(done: (Int?,String?)->Unit) {
        signedIn { uid,error ->
            if(error != null) done(null,error)
            else db.collection("players").document(uid!!).collection("scores")
                .orderBy("points",Query.Direction.DESCENDING).limit(1).get()
                .addOnSuccessListener { done(it.documents.firstOrNull()?.getLong("points")?.toInt(),null) }
                .addOnFailureListener { done(null,it.localizedMessage) }
        }
    }
    private fun signedIn(done: (String?,String?)->Unit) {
        val user=auth.currentUser
        if(user != null) done(user.uid,null)
        else {
            val task=signingIn ?: auth.signInAnonymously().also { signingIn=it }
            task.addOnSuccessListener { signingIn=null; done(it.user!!.uid,null) }
                .addOnFailureListener { signingIn=null; done(null,it.localizedMessage ?: "Sign-in failed") }
        }
    }
    override fun observe(difficulty: Difficulty,update: (List<Challenge>?,String?)->Unit): Subscription {
        var cancelled=false
        var listener: ListenerRegistration?=null
        signedIn { _,error ->
            if(!cancelled) {
                if(error != null) update(null,error)
                else listener=db.collection("challenges").whereEqualTo("difficulty",difficulty.name).limit(100)
                    .addSnapshotListener { snapshot,failure ->
                        if(!cancelled) {
                            val items=snapshot?.documents?.mapNotNull { doc ->
                                runCatching {
                                    val p=doc.getGeoPoint("location") ?: error("Missing location")
                                    val photo=doc.getString("photo") ?: error("Missing photo")
                                    require(photo.startsWith("https://"))
                                    Challenge(doc.id,doc.getString("title") ?: "Campus photo",photo,GeoPoint(p.latitude,p.longitude),Difficulty.valueOf(doc.getString("difficulty")!!))
                                }.getOrNull()
                            }
                            update(items,failure?.localizedMessage)
                        }
                    }
            }
        }
        return Subscription { cancelled=true; listener?.remove() }
    }
    override fun submit(title: String,photo: ByteArray,point: GeoPoint,difficulty: Difficulty,done: (String?)->Unit) {
        signedIn { uid,error ->
            if(error != null) done(error)
            else {
                val id=UUID.randomUUID().toString()
                val ref=storage.reference.child("photos/$uid/$id.jpg")
                val metadata=StorageMetadata.Builder().setContentType("image/jpeg").build()
                ref.putBytes(photo,metadata).continueWithTask { task ->
                    if(!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload failed")
                    ref.downloadUrl
                }.addOnSuccessListener { url ->
                    val data=mapOf("title" to title,"photo" to url.toString(),"location" to FirebasePoint(point.latitude,point.longitude),"difficulty" to difficulty.name,"createdBy" to uid,"createdAt" to FieldValue.serverTimestamp())
                    db.collection("challenges").document(id).set(data)
                        .addOnSuccessListener { done(null) }
                        .addOnFailureListener { failure -> ref.delete(); done(failure.localizedMessage ?: "Could not save photo details") }
                }.addOnFailureListener { done(photoStorageError(it)) }
            }
        }
    }
    private fun photoStorageError(failure: Exception): String {
        // An unprovisioned bucket can return OBJECT_NOT_FOUND at upload start,
        // even though the SDK's wording sounds like a missing source photo.
        val error = generateSequence<Throwable>(failure) { it.cause }
            .filterIsInstance<StorageException>().firstOrNull()
        return when (error?.errorCode) {
            StorageException.ERROR_OBJECT_NOT_FOUND,
            StorageException.ERROR_BUCKET_NOT_FOUND,
            StorageException.ERROR_PROJECT_NOT_FOUND ->
                "Photo storage could not be found. Ask the app administrator to check Firebase Storage setup, then try again."
            else -> failure.localizedMessage ?: "Could not upload photo. Please try again."
        }
    }
    override fun saveScore(result: GuessResult,done: (String?)->Unit) {
        signedIn { uid,error ->
            if(error != null) done(error)
            else db.collection("players").document(uid!!).collection("scores").document(result.id).set(mapOf(
                "challengeId" to result.challenge.id,"points" to result.points,"distanceMeters" to result.distanceMeters,
                "guess" to FirebasePoint(result.guess.latitude,result.guess.longitude),"createdAt" to FieldValue.serverTimestamp()
            )).addOnSuccessListener { done(null) }.addOnFailureListener { done(it.localizedMessage ?: "Could not save score") }
        }
    }
}
