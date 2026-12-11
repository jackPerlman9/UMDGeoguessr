package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalPreferences(context: Context) : Preferences {

    private val data = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)

    override fun getDifficulty(): Int {
        val storedName = data.getString("difficulty", "EASY")
        if (storedName == null) return Difficulty.EASY
        try {
            return Difficulty.fromStoredName(storedName)
        } catch (error: IllegalArgumentException) {
            return Difficulty.EASY
        }
    }

    override fun setDifficulty(value: Int) {
        data.edit().putString("difficulty", Difficulty.getStoredName(value)).apply()
    }

    override fun getSound(): Boolean {

        return data.getBoolean("sound", true)

    }

    override fun setSound(value: Boolean) {
        data.edit().putBoolean("sound", value).apply()
    }

}

class LocalRoundStore(context: Context) : RoundStore {

    private val data = context.getSharedPreferences("round", Context.MODE_PRIVATE)

    override fun save(round: RoundState?) {
        if (round == null) {
            data.edit().clear().apply()
            return
        }

        val challenges = JSONArray()
        for (challenge in round.challenges) challenges.put(writeChallenge(challenge))
        val results = JSONArray()
        for (result in round.results) results.put(writeResult(result))

        val json = JSONObject()
        json.put("challenges", challenges)
        json.put("results", results)

        val selectedPoint = round.selected
        if (selectedPoint != null) json.put("selected", writePoint(selectedPoint))
        data.edit().putString("state", json.toString()).apply()
    }

    override fun load(): RoundState? {
        val savedState = data.getString("state", null)
        if (savedState == null) return null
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

            null
        }
    }

    private fun writePoint(point: LatLng): JSONObject {
        val json = JSONObject()
        json.put("lat", point.latitude)
        json.put("lng", point.longitude)
        return json
    }

    private fun readPoint(json: JSONObject): LatLng {
        val latitude = json.getDouble("lat")
        val longitude = json.getDouble("lng")
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
        return LatLng(latitude, longitude)
    }

    private fun writeChallenge(challenge: Challenge): JSONObject {
        val json = JSONObject()
        json.put("id", challenge.id)
        json.put("title", challenge.title)
        json.put("photo", challenge.photo)
        json.put("point", writePoint(challenge.location))
        json.put("difficulty", Difficulty.getStoredName(challenge.difficulty))
        return json
    }

    private fun readChallenge(json: JSONObject): Challenge {
        return Challenge(
            id = json.getString("id"),
            title = json.getString("title"),
            photo = json.getString("photo"),
            location = readPoint(json.getJSONObject("point")),
            difficulty = Difficulty.fromStoredName(json.getString("difficulty"))
        )
    }

    private fun writeResult(result: GuessResult): JSONObject {
        val json = JSONObject()
        json.put("id", result.id)
        json.put("challenge", writeChallenge(result.challenge))
        json.put("guess", writePoint(result.guess))
        json.put("meters", result.distanceMeters)
        json.put("points", result.points)
        return json
    }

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
