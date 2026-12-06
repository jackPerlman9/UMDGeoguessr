package edu.umd.geoguessr.model

import java.util.UUID
import kotlin.math.*

enum class Difficulty { EASY, MEDIUM, HARD }
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init { require(latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Invalid coordinates" } }
}
object Campus {
    const val name = "University of Maryland, College Park"
    // Game area around the College Park campus; not an official property boundary.
    const val south = 38.975
    const val north = 39.002
    const val west = -76.957
    const val east = -76.925
    val center = GeoPoint(38.9869, -76.9426)
    fun contains(p: GeoPoint) = p.latitude in south..north && p.longitude in west..east
}
data class Challenge(val id: String, val title: String, val photo: String, val location: GeoPoint, val difficulty: Difficulty)
data class GuessResult(val id: String = UUID.randomUUID().toString(), val challenge: Challenge, val guess: GeoPoint, val distanceMeters: Double, val points: Int)
data class RoundState(val challenges: List<Challenge>, val results: List<GuessResult> = emptyList(), val selected: GeoPoint? = null) {
    init {
        require(challenges.isNotEmpty() && challenges.map { it.id }.distinct().size == challenges.size)
        require(results.size <= challenges.size)
        require(results.map { it.id }.distinct().size == results.size)
        require(results.withIndex().all { (i, r) -> r.challenge == challenges[i] })
    }
    val complete get() = results.size == challenges.size
    val current get() = challenges.getOrNull(results.size)
    val totalPoints get() = results.sumOf { it.points }
}
object Scoring {
    fun distance(a: GeoPoint, b: GeoPoint): Double {
        val lat = Math.toRadians(b.latitude-a.latitude)
        val lng = Math.toRadians(b.longitude-a.longitude)
        val h = sin(lat/2).pow(2) + cos(Math.toRadians(a.latitude))*cos(Math.toRadians(b.latitude))*sin(lng/2).pow(2)
        return 6371000.0 * 2 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
    fun points(meters: Double): Int {
        require(meters.isFinite() && meters >= 0)
        return (5000 * exp(-meters/250)).roundToInt().coerceIn(0, 5000)
    }
}
interface Preferences {
    var difficulty: Difficulty
    var sound: Boolean
}
interface RoundStore {
    fun load(): RoundState?
    fun save(round: RoundState?)
}
fun interface Subscription { fun cancel() }
interface ChallengeRepository {
    val description: String
    fun bestScore(done: (Int?, String?) -> Unit) { done(null, null) }
    fun observe(difficulty: Difficulty, update: (List<Challenge>?, String?) -> Unit): Subscription
    fun submit(title: String, photo: ByteArray, point: GeoPoint, difficulty: Difficulty, done: (String?) -> Unit)
    fun saveScore(result: GuessResult, done: (String?) -> Unit)
}
