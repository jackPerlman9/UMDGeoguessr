package edu.umd.geoguessr.model

import android.location.Location
import com.google.android.gms.maps.model.LatLng
import java.util.UUID
import kotlin.math.exp
import kotlin.math.roundToInt

// Integer constants follow the fixed choices used in the class game examples.
// Convert only at the storage boundary to retain existing EASY/MEDIUM/HARD records.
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

// Locations use the Google Maps LatLng class taught in Google Maps slides 14 and 26.
// object declares one shared set of campus constants, not one per screen.
class Campus {
    companion object {
        const val name = "University of Maryland, College Park"
        // Gameplay area around campus, rather than an official property boundary.
        const val south = 38.975
        const val north = 39.002
        const val west = -76.957
        const val east = -76.925
        val center = LatLng(38.9869, -76.9426)

        // Both latitude and longitude must lie within the rectangular gameplay area.
        fun contains(point: LatLng): Boolean {
            return point.latitude in south..north && point.longitude in west..east
        }
    }
}

// One photo challenge. id is the Firestore document ID; photo is its image
// source URL, and location is the answer hidden until the results screen.
data class Challenge(
    val id: String,
    val title: String,
    val photo: String,
    val location: LatLng,
    val difficulty: Int
)

// A completed guess keeps its challenge, selected point, computed distance,
// and awarded points. Generate its ID once so score retries reuse that ID.
data class GuessResult(
    val id: String = UUID.randomUUID().toString(),
    val challenge: Challenge,
    val guess: LatLng,
    val distanceMeters: Double,
    val points: Int
)

/** Each result belongs to the corresponding challenge, in the same order. */
data class RoundState(
    val challenges: List<Challenge>,
    val results: List<GuessResult> = emptyList(),
    val selected: LatLng? = null
) {
    // Reject empty rounds, duplicate challenges, extra results, or results out of
    // challenge order. These rules also protect restored JSON from invalid state.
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

    // A round is complete when every challenge has a corresponding result.
    fun isComplete(): Boolean {
        return results.size == challenges.size
    }

    // The result count is the next unanswered index; return null once complete.
    fun getCurrent(): Challenge? {
        if (results.size >= challenges.size) return null
        return challenges[results.size]
    }

    // Compute the total from results so there is no separate total that can go stale.
    fun getTotalPoints(): Int {
        var total = 0
        for (result in results) total += result.points
        return total
    }
}

// Android computes geographic distance; our game defines how meters become points.
class Scoring {
    companion object {
        private const val MAX_POINTS = 5_000
        private const val SCORE_DISTANCE_SCALE = 250.0

        // GPS slide 21 uses Location.distanceTo for distance in meters.
        // These Location objects contain chosen coordinates; this does not request device GPS.
        fun distance(first: LatLng, second: LatLng): Double {
            val photoLocation = Location("photo")
            photoLocation.latitude = first.latitude
            photoLocation.longitude = first.longitude
            val guessLocation = Location("guess")
            guessLocation.latitude = second.latitude
            guessLocation.longitude = second.longitude
            return photoLocation.distanceTo(guessLocation).toDouble()
        }

        // Exponential decay awards 5,000 points at zero meters and decreases smoothly
        // as the guess moves away. Round and clamp to the legal integer score range.
        fun points(meters: Double): Int {
            require(meters.isFinite() && meters >= 0)
            val score = MAX_POINTS * exp(-meters / SCORE_DISTANCE_SCALE)
            return score.roundToInt().coerceIn(0, MAX_POINTS)
        }
    }
}

/** These small contracts let the model use real services or test replacements. */
// An interface describes operations without choosing storage technology.
// LocalPreferences implements this contract; tests can supply a small fake.
interface Preferences {
    fun getDifficulty(): Int
    fun setDifficulty(value: Int)
    fun getSound(): Boolean
    fun setSound(value: Boolean)
}

// The model saves/loads rounds through this contract. A null round represents no saved game.
interface RoundStore {
    fun load(): RoundState?
    fun save(round: RoundState?)
}

// A named handler implements cancel to detach its active database listener.
interface Subscription {
    fun cancel()
}

// GameModel depends on this service contract, not Firebase SDK classes.
// Callbacks return later: a null error String means the operation succeeded.
interface ChallengeRepository {
    fun getDescription(): String

    // Default implementation reports no best score. FirebaseRepository overrides
    // it to read the current player's highest-scoring guess.
    fun bestScore(done: BestScoreListener) {
        done.onResult(null, null)
    }

    // A live challenge listener returns a cancellation handle. update can be
    // called multiple times as shared data changes at the selected difficulty.
    fun observe(difficulty: Int, update: ChallengeListener): Subscription
    // Create a shared challenge from a title, JPEG bytes, location, and difficulty.
    fun submit(title: String, photo: ByteArray, point: LatLng, difficulty: Int, done: CompletionListener)
    // Persist one completed guess; the existing result ID makes retry safe.
    fun saveScore(result: GuessResult, done: CompletionListener)
}
