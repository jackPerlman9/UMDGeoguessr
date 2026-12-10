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
enum class Difficulty(val displayName: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

/** A data class holds a value; Kotlin supplies equality and copy operations. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && longitude.isFinite()) { "Invalid coordinates" }
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            "Invalid coordinates"
        }
    }
}

object Campus {
    const val name = "University of Maryland, College Park"
    // Gameplay area around campus, rather than an official property boundary.
    const val south = 38.975
    const val north = 39.002
    const val west = -76.957
    const val east = -76.925
    val center = GeoPoint(38.9869, -76.9426)

    fun contains(point: GeoPoint): Boolean {
        return point.latitude in south..north && point.longitude in west..east
    }
}

data class Challenge(
    val id: String,
    val title: String,
    val photo: String,
    val location: GeoPoint,
    val difficulty: Difficulty
)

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
    init {
        require(challenges.isNotEmpty())
        require(challenges.map { it.id }.distinct().size == challenges.size)
        require(results.size <= challenges.size)
        for ((index, result) in results.withIndex()) {
            require(result.challenge == challenges[index])
        }
    }

    val complete: Boolean
        get() = results.size == challenges.size

    val current: Challenge?
        get() = challenges.getOrNull(results.size)

    val totalPoints: Int
        get() {
            var total = 0
            for (result in results) total += result.points
            return total
        }
}

object Scoring {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MAX_POINTS = 5_000
    private const val SCORE_DISTANCE_SCALE = 250.0

    /** Haversine formula: distance on a sphere, with coordinates in degrees. */
    fun distance(first: GeoPoint, second: GeoPoint): Double {
        val latitudeChange = Math.toRadians(second.latitude - first.latitude)
        val longitudeChange = Math.toRadians(second.longitude - first.longitude)
        val firstLatitude = Math.toRadians(first.latitude)
        val secondLatitude = Math.toRadians(second.latitude)
        val halfChord = sin(latitudeChange / 2).pow(2) +
            cos(firstLatitude) * cos(secondLatitude) * sin(longitudeChange / 2).pow(2)
        val centralAngle = 2 * asin(sqrt(halfChord.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * centralAngle
    }

    fun points(meters: Double): Int {
        require(meters.isFinite() && meters >= 0)
        val score = MAX_POINTS * exp(-meters / SCORE_DISTANCE_SCALE)
        return score.roundToInt().coerceIn(0, MAX_POINTS)
    }
}

/** These small contracts let the model use real services or test replacements. */
interface Preferences {
    var difficulty: Difficulty
    var sound: Boolean
}

interface RoundStore {
    fun load(): RoundState?
    fun save(round: RoundState?)
}

fun interface Subscription {
    fun cancel()
}

interface ChallengeRepository {
    val description: String

    fun bestScore(done: (Int?, String?) -> Unit) {
        done(null, null)
    }

    fun observe(difficulty: Difficulty, update: (List<Challenge>?, String?) -> Unit): Subscription
    fun submit(title: String, photo: ByteArray, point: GeoPoint, difficulty: Difficulty, done: (String?) -> Unit)
    fun saveScore(result: GuessResult, done: (String?) -> Unit)
}
