package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** SharedPreferences, like MortgageV3. Keep these file names and keys stable. */
class LocalPreferences(context: Context) : Preferences {
    // MODE_PRIVATE makes this preference file private to the app. These small
    // settings belong on the phone rather than in the shared challenge collection.
    private val data = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)

    // The getter converts the stored enum name back into a Difficulty value.
    // The setter saves value.name; apply updates memory and schedules a disk write.
    override var difficulty: Difficulty
        get() {
            val storedName = data.getString("difficulty", "EASY")
            return try {
                Difficulty.valueOf(storedName ?: "EASY")
            // Fall back to Easy if an older or damaged stored value is not a known enum name.
            } catch (error: IllegalArgumentException) {
                Difficulty.EASY
            }
        }
        set(value) {
            data.edit().putString("difficulty", value.name).apply()
        }

    // Default sound is enabled if the player has not chosen a value yet.
    override var sound: Boolean
        get() = data.getBoolean("sound", true)
        set(value) {
            data.edit().putBoolean("sound", value).apply()
        }
}

/** Store a round as JSON. The schema is unchanged, so earlier installs restore. */
class LocalRoundStore(context: Context) : RoundStore {
    // Keep the entire round snapshot as one JSON string under the state key.
    // Retain these names so existing installations can read their earlier saved rounds.
    private val data = context.getSharedPreferences("round", Context.MODE_PRIVATE)

    // Convert nested Kotlin objects into JSON arrays/objects before saving.
    // Only this round preference file is cleared when there is no round to store.
    override fun save(round: RoundState?) {
        if (round == null) {
            data.edit().clear().apply()
            return
        }
        // Store challenges and results in order because each result belongs to the
        // challenge at the same index. JSON contains text/numbers, not Kotlin object references.
        val challenges = JSONArray()
        for (challenge in round.challenges) challenges.put(writeChallenge(challenge))
        val results = JSONArray()
        for (result in round.results) results.put(writeResult(result))

        val json = JSONObject()
        json.put("challenges", challenges)
        json.put("results", results)
        // A selected pin is optional. Omit its JSON field when there is no pending pin.
        val selectedPoint = round.selected
        if (selectedPoint != null) json.put("selected", writePoint(selectedPoint))
        data.edit().putString("state", json.toString()).apply()
    }

    // Rebuild Kotlin data objects from the saved JSON. No state key means no
    // saved round; malformed JSON or failed data validation returns null safely.
    override fun load(): RoundState? {
        val savedState = data.getString("state", null) ?: return null
        return try {
            val json = JSONObject(savedState)
            val challengeArray = json.getJSONArray("challenges")
            val resultArray = json.getJSONArray("results")
            val challenges = mutableListOf<Challenge>()
            val results = mutableListOf<GuessResult>()
            for (index in 0 until challengeArray.length()) {
                challenges.add(readChallenge(challengeArray.getJSONObject(index)))
            }
            for (index in 0 until resultArray.length()) {
                results.add(readResult(resultArray.getJSONObject(index)))
            }
            val selectedJson = json.optJSONObject("selected")
            val selected = if (selectedJson == null) null else readPoint(selectedJson)
            RoundState(challenges, results, selected)
        } catch (error: Exception) {
            // Ignore an invalid snapshot instead of crashing during app startup.
            null
        }
    }

    // Convert the model coordinate into the existing local lat/lng JSON fields.
    // These are local snapshot keys; Firestore uses its own GeoPoint type.
    private fun writePoint(point: LatLng): JSONObject {
        val json = JSONObject()
        json.put("lat", point.latitude)
        json.put("lng", point.longitude)
        return json
    }

    // Validate stored numbers before LatLng can clamp latitude or wrap longitude.
    private fun readPoint(json: JSONObject): LatLng {
        val latitude = json.getDouble("lat")
        val longitude = json.getDouble("lng")
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        return LatLng(latitude, longitude)
    }

    // Save every field needed to resume a photo even before the live list reloads.
    private fun writeChallenge(challenge: Challenge): JSONObject {
        val json = JSONObject()
        json.put("id", challenge.id)
        json.put("title", challenge.title)
        json.put("photo", challenge.photo)
        json.put("point", writePoint(challenge.location))
        json.put("difficulty", challenge.difficulty.name)
        return json
    }

    // Convert stored field values into a typed Challenge and its difficulty enum.
    private fun readChallenge(json: JSONObject): Challenge {
        return Challenge(
            id = json.getString("id"),
            title = json.getString("title"),
            photo = json.getString("photo"),
            location = readPoint(json.getJSONObject("point")),
            difficulty = Difficulty.valueOf(json.getString("difficulty"))
        )
    }

    // Keep the original result ID in the snapshot so reopening the app and
    // retrying a score save does not create a different score document.
    private fun writeResult(result: GuessResult): JSONObject {
        val json = JSONObject()
        json.put("id", result.id)
        json.put("challenge", writeChallenge(result.challenge))
        json.put("guess", writePoint(result.guess))
        json.put("meters", result.distanceMeters)
        json.put("points", result.points)
        return json
    }

    // Restore the original result values rather than scoring the guess again.
    private fun readResult(json: JSONObject): GuessResult {
        return GuessResult(
            id = json.getString("id"),
            challenge = readChallenge(json.getJSONObject("challenge")),
            guess = readPoint(json.getJSONObject("guess")),
            distanceMeters = json.getDouble("meters"),
            points = json.getInt("points")
        )
    }
}
