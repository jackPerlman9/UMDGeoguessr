package edu.umd.geoguessr.model

import java.util.UUID
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Stored names must remain EASY/MEDIUM/HARD to read existing Firebase data. */
// An enum is a fixed set of choices. displayName is for labels; name (EASY,
// MEDIUM, HARD) is the stable value stored in Firebase and preferences.
enum class Difficulty(val displayName: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

/** A data class holds a value; Kotlin supplies equality and copy operations. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    // init validates every new point. require throws IllegalArgumentException
    // for invalid input, which controllers catch when handling out-of-bounds taps.
    init {
        require(latitude.isFinite() && longitude.isFinite()) { "Invalid coordinates" }
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            "Invalid coordinates"
        }
    }
}

// object declares one shared set of campus constants, not one per screen.
object Campus {
    const val name = "University of Maryland, College Park"
    // Gameplay area around campus, rather than an official property boundary.
    const val south = 38.975
    const val north = 39.002
    const val west = -76.957
    const val east = -76.925
    val center = GeoPoint(38.9869, -76.9426)

    // Both latitude and longitude must lie within the rectangular gameplay area.
    fun contains(point: GeoPoint): Boolean {
        return point.latitude in south..north && point.longitude in west..east
    }
}

// One photo challenge. id is the Firestore document ID; photo is its image
// source URL, and location is the answer hidden until the results screen.
data class Challenge(
    val id: String,
    val title: String,
    val photo: String,
    val location: GeoPoint,
    val difficulty: Difficulty
)

// A completed guess keeps its challenge, selected point, computed distance,
// and awarded points. Generate its ID once so score retries reuse that ID.
data class GuessResult(
    val id: String = UUID.randomUUID().toString(),
    val challenge: Challenge,
    val guess: GeoPoint,
    val distanceMeters: Double,
    val points: Int
)

/** Each result belongs to the corresponding challenge, in the same order. */
data class RoundState(
    val challenges: List<Challenge>,
    val results: List<GuessResult> = emptyList(),
    val selected: GeoPoint? = null
) {
    // Reject empty rounds, duplicate challenges, extra results, or results out of
    // challenge order. These rules also protect restored JSON from invalid state.
    init {
        require(challenges.isNotEmpty())
        require(challenges.map { it.id }.distinct().size == challenges.size)
        require(results.size <= challenges.size)
        for ((index, result) in results.withIndex()) {
            require(result.challenge == challenges[index])
        }
    }

    // A round is complete when every challenge has a corresponding result.
    val complete: Boolean
        get() = results.size == challenges.size

    // The result count is the next unanswered index. getOrNull returns null
    // instead of throwing when every photo has been answered.
    val current: Challenge?
        get() = challenges.getOrNull(results.size)

    // Compute the total from results so there is no separate total that can go stale.
    val totalPoints: Int
        get() {
            var total = 0
            for (result in results) total += result.points
            return total
        }
}

// Pure calculations: these functions need no Activity, network, or database,
// which makes distance and point rules straightforward to unit test.
object Scoring {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MAX_POINTS = 5_000
    // A larger scale would make points drop more slowly with distance.
    private const val SCORE_DISTANCE_SCALE = 250.0

    /** Haversine formula: distance on a sphere, with coordinates in degrees. */
    fun distance(first: GeoPoint, second: GeoPoint): Double {
        // Trigonometric functions use radians, while map coordinates arrive in degrees.
        val latitudeChange = Math.toRadians(second.latitude - first.latitude)
        val longitudeChange = Math.toRadians(second.longitude - first.longitude)
        val firstLatitude = Math.toRadians(first.latitude)
        val secondLatitude = Math.toRadians(second.latitude)
        val halfChord = sin(latitudeChange / 2).pow(2) +
            cos(firstLatitude) * cos(secondLatitude) * sin(longitudeChange / 2).pow(2)
        // Clamp tiny rounding errors into the valid square-root/arcsine range,
        // then convert the angle between points into meters along Earth's surface.
        val centralAngle = 2 * asin(sqrt(halfChord.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * centralAngle
    }

    // Exponential decay awards 5,000 points at zero meters and decreases smoothly
    // as the guess moves away. Round and clamp to the legal integer score range.
    fun points(meters: Double): Int {
        require(meters.isFinite() && meters >= 0)
        val score = MAX_POINTS * exp(-meters / SCORE_DISTANCE_SCALE)
        return score.roundToInt().coerceIn(0, MAX_POINTS)
    }
}

/** These small contracts let the model use real services or test replacements. */
// An interface describes operations without choosing storage technology.
// LocalPreferences implements this contract; tests can supply a small fake.
interface Preferences {
    var difficulty: Difficulty
    var sound: Boolean
}

// The model saves/loads rounds through this contract. A null round represents no saved game.
interface RoundStore {
    fun load(): RoundState?
    fun save(round: RoundState?)
}

// A one-method interface can be created with a lambda. cancel detaches an
// active subscription; this is a listener handle, not a paid subscription.
fun interface Subscription {
    fun cancel()
}

// GameModel depends on this service contract, not Firebase SDK classes.
// Callbacks return later: a null error String means the operation succeeded.
interface ChallengeRepository {
    val description: String

    // Default implementation reports no best score. FirebaseRepository overrides
    // it to read the current player's highest-scoring guess.
    fun bestScore(done: (Int?, String?) -> Unit) {
        done(null, null)
    }

    // A live challenge listener returns a cancellation handle. update can be
    // called multiple times as shared data changes at the selected difficulty.
    fun observe(difficulty: Difficulty, update: (List<Challenge>?, String?) -> Unit): Subscription
    // Create a shared challenge from a title, JPEG bytes, location, and difficulty.
    fun submit(title: String, photo: ByteArray, point: GeoPoint, difficulty: Difficulty, done: (String?) -> Unit)
    // Persist one completed guess; the existing result ID makes retry safe.
    fun saveScore(result: GuessResult, done: (String?) -> Unit)
}
