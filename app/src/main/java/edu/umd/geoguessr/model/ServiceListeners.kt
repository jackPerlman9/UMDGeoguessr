package edu.umd.geoguessr.model

import android.graphics.Bitmap

// Named single-method listener contracts, following the functional-interface lesson.
// Each callback result is delivered after the associated asynchronous operation.

fun interface BestScoreListener {
    fun onResult(score: Int?, error: String?)
}

fun interface ChallengeListener {
    fun onResult(challenges: List<Challenge>?, error: String?)
}

fun interface CompletionListener {
    fun onResult(error: String?)
}

fun interface PhotoLoadListener {
    fun onResult(bitmap: Bitmap?)
}

fun interface PhotoImportListener {
    fun onResult(bytes: ByteArray?, error: String?)
}

fun interface SubmissionListener {
    fun onResult(success: Boolean)
}

fun interface SignInListener {
    fun onResult(playerId: String?, error: String?)
}
