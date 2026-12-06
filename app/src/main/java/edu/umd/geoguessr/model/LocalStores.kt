package edu.umd.geoguessr.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalPreferences(context: Context) : Preferences {
    private val data = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)
    override var difficulty: Difficulty
        get() = runCatching { Difficulty.valueOf(data.getString("difficulty", "EASY")!!) }.getOrDefault(Difficulty.EASY)
        set(value) { data.edit().putString("difficulty", value.name).apply() }
    override var sound: Boolean
        get() = data.getBoolean("sound", true)
        set(value) { data.edit().putBoolean("sound", value).apply() }
}
class LocalRoundStore(context: Context) : RoundStore {
    private val data = context.getSharedPreferences("round", Context.MODE_PRIVATE)
    private fun point(p: GeoPoint) = JSONObject().put("lat", p.latitude).put("lng", p.longitude)
    private fun readPoint(o: JSONObject) = GeoPoint(o.getDouble("lat"), o.getDouble("lng"))
    private fun challenge(c: Challenge) = JSONObject().put("id",c.id).put("title",c.title).put("photo",c.photo).put("point",point(c.location)).put("difficulty",c.difficulty.name)
    private fun readChallenge(o: JSONObject) = Challenge(o.getString("id"),o.getString("title"),o.getString("photo"),readPoint(o.getJSONObject("point")),Difficulty.valueOf(o.getString("difficulty")))
    override fun save(round: RoundState?) {
        if (round == null) { data.edit().clear().apply(); return }
        val json = JSONObject().put("challenges", JSONArray(round.challenges.map { challenge(it) }))
        json.put("results", JSONArray(round.results.map { JSONObject().put("id",it.id).put("challenge",challenge(it.challenge)).put("guess",point(it.guess)).put("meters",it.distanceMeters).put("points",it.points) }))
        round.selected?.let { json.put("selected",point(it)) }
        data.edit().putString("state",json.toString()).apply()
    }
    override fun load(): RoundState? = runCatching {
        val json = JSONObject(data.getString("state",null) ?: return null)
        val cs = json.getJSONArray("challenges"); val rs = json.getJSONArray("results")
        RoundState((0 until cs.length()).map { readChallenge(cs.getJSONObject(it)) }, (0 until rs.length()).map {
            val r = rs.getJSONObject(it)
            GuessResult(r.getString("id"),readChallenge(r.getJSONObject("challenge")),readPoint(r.getJSONObject("guess")),r.getDouble("meters"),r.getInt("points"))
        },json.optJSONObject("selected")?.let { readPoint(it) })
    }.getOrNull()
}
