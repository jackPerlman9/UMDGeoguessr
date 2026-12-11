package edu.umd.geoguessr.model

import android.location.Location
import com.google.android.gms.maps.model.LatLng
import java.util.UUID
import kotlin.math.exp
import kotlin.math.roundToInt

class Difficulty {
    companion object {
        const val EASY = 0
        const val MEDIUM = 1
        const val HARD = 2

        fun getStoredName(value: Int): String {
            if (value == EASY) return "EASY"
            if (value == MEDIUM) return "MEDIUM"
            if (value == HARD) return "HARD"
            throw IllegalArgumentException("Unknown difficulty")
        }

        fun fromStoredName(name: String): Int {
            if (name == "EASY") return EASY
            if (name == "MEDIUM") return MEDIUM
            if (name == "HARD") return HARD
            throw IllegalArgumentException("Unknown stored difficulty")
        }

        fun getDisplayName(value: Int): String {
            if (value == EASY) return "Easy"
            if (value == MEDIUM) return "Medium"
            if (value == HARD) return "Hard"
            throw IllegalArgumentException("Unknown difficulty")
        }
    }
}

class Campus {
    companion object {
        const val name = "University of Maryland, College Park"

        const val south = 38.975
        const val north = 39.002
        const val west = -76.957
        const val east = -76.925
        val center = LatLng(38.9869, -76.9426)

        fun contains(point: LatLng): Boolean {
            return point.latitude in south..north && point.longitude in west..east
        }
    }
}

data class Challenge(
    val id: String,
    val title: String,
    val photo: String,
    val location: LatLng,
    val difficulty: Int
)

data class GuessResult(
    val id: String = UUID.randomUUID().toString(),
    val challenge: Challenge,
    val guess: LatLng,
    val distanceMeters: Double,
    val points: Int
)

data class RoundState(
    val challenges: List<Challenge>,
    val results: List<GuessResult> = emptyList(),
    val selected: LatLng? = null
) {

    init {
        require(challenges.isNotEmpty())
        val challengeIds = ArrayList<String>()
        for (challenge in challenges) {
            require(!challengeIds.contains(challenge.id))
            challengeIds.add(challenge.id)
        }
        require(results.size <= challenges.size)
        for ((index, result) in results.withIndex()) {
            require(result.challenge == challenges[index])
        }
    }

    fun isComplete(): Boolean {
        return results.size == challenges.size
    }

    fun getCurrent(): Challenge? {
        if (results.size >= challenges.size) return null
        return challenges[results.size]
    }

    fun getTotalPoints(): Int {
        var total = 0
        for (result in results) total += result.points
        return total
    }
}

class Scoring {
    companion object {
        private const val MAX_POINTS = 5_000
        private const val SCORE_DISTANCE_SCALE = 250.0

        fun distance(first: LatLng, second: LatLng): Double {
            val photoLocation = Location("photo")
            photoLocation.latitude = first.latitude
            photoLocation.longitude = first.longitude
            val guessLocation = Location("guess")
            guessLocation.latitude = second.latitude
            guessLocation.longitude = second.longitude
            return photoLocation.distanceTo(guessLocation).toDouble()
        }

        fun points(meters: Double): Int {
            require(meters.isFinite() && meters >= 0)
            val score = MAX_POINTS * exp(-meters / SCORE_DISTANCE_SCALE)
            return score.roundToInt().coerceIn(0, MAX_POINTS)
        }
    }
}

interface Preferences {
    fun getDifficulty(): Int
    fun setDifficulty(value: Int)
    fun getSound(): Boolean
    fun setSound(value: Boolean)
}

interface RoundStore {
    fun load(): RoundState?
    fun save(round: RoundState?)
}

interface Subscription {
    fun cancel()
}

interface ChallengeRepository {
    fun getDescription(): String

    fun bestScore(done: BestScoreListener) {
        done.onResult(null, null)
    }

    fun observe(difficulty: Int, update: ChallengeListener): Subscription

    fun submit(title: String, photo: ByteArray, point: LatLng, difficulty: Int, done: CompletionListener)

    fun saveScore(result: GuessResult, done: CompletionListener)
}
