package edu.umd.geoguessr.model

import android.graphics.Bitmap

// Ordinary interfaces implemented by named handler classes.
// Each callback result is delivered after the associated asynchronous operation.

interface BestScoreListener {
    fun onResult(score: Int?, error: String?)
}

interface ChallengeListener {
    fun onResult(items: List<Challenge>?, error: String?)
}

interface CompletionListener {
    fun onResult(error: String?)
}

interface PhotoLoadListener {
    fun onResult(bitmap: Bitmap?)
}

interface PhotoImportListener {
    fun onResult(bytes: ByteArray?, error: String?)
}

interface SubmissionListener {
    fun onResult(success: Boolean)
}

interface SignInListener {
    fun onResult(playerId: String?, error: String?)
}
