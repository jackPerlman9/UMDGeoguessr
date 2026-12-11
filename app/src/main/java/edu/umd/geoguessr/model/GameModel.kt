package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng

class GameModel(
    private val repository: ChallengeRepository,
    private val preferences: Preferences,
    private val store: RoundStore
) {

    fun getServiceDescription(): String {
        return repository.getDescription()
    }
    fun getDifficulty(): Int {
        return preferences.getDifficulty()
    }
    fun getSound(): Boolean {
        return preferences.getSound()
    }

    private var challenges: List<Challenge> = emptyList()

    private var round: RoundState? = store.load()

    private var message = ""
    private var loading = false
    private var submitting = false
    private var bestScore: Int? = null

    private var draftPhoto: ByteArray? = null
    private var draftPoint: LatLng? = null
    private var draftTitle = ""

    private val listeners = ArrayList<GameListener>()

    private var challengeSubscription: Subscription? = null

    private var browseVersion = 0

    private val scoresBeingSaved = ArrayList<String>()

    fun addGameListener(listener: GameListener) {
        if (!listeners.contains(listener)) listeners.add(listener)
        listener.onGameChanged()
    }

    fun removeGameListener(listener: GameListener) {
        listeners.remove(listener)
    }

    private fun notifyChange() {

        val currentListeners = ArrayList(listeners)
        for (listener in currentListeners) listener.onGameChanged()
    }

    fun browse() {
        stopBrowsing()

        val requestedVersion = browseVersion
        loading = true
        challenges = emptyList()
        message = "Loading challenges…"
        notifyChange()

        repository.bestScore(BestScoreHandler(requestedVersion))
        challengeSubscription = repository.observe(getDifficulty(), ChallengeHandler(requestedVersion))
    }

    fun stopBrowsing() {
        browseVersion++
        challengeSubscription?.cancel()
        challengeSubscription = null
    }

    fun setDifficulty(value: Int) {
        if (value < Difficulty.EASY || value > Difficulty.HARD) {
            throw IllegalArgumentException("Unknown difficulty")
        }
        if (value != getDifficulty()) {
            preferences.setDifficulty(value)
            browse()
        }
    }

    fun setSound(value: Boolean) {
        preferences.setSound(value)
        notifyChange()
    }

    fun startRound(firstId: String) {

        var firstChallenge: Challenge? = null
        val otherChallenges = ArrayList<Challenge>()
        for (challenge in challenges) {
            if (challenge.id == firstId) firstChallenge = challenge
            else otherChallenges.add(challenge)
        }
        if (firstChallenge == null) return
        otherChallenges.shuffle()
        val roundChallenges = ArrayList<Challenge>()
        roundChallenges.add(firstChallenge)
        for (challenge in otherChallenges) {
            if (roundChallenges.size == 5) break
            roundChallenges.add(challenge)
        }
        round = RoundState(roundChallenges)
        saveRoundAndNotify()
    }

    fun selectGuess(point: LatLng) {
        require(Campus.contains(point)) { "Choose a point inside the campus area" }
        val currentRound = round
        if (currentRound == null) return
        if (currentRound.isComplete()) return
        round = RoundState(currentRound.challenges, currentRound.results, point)
        saveRoundAndNotify()
    }

    fun submitGuess(): GuessResult? {
        val currentRound = round
        if (currentRound == null) return null
        val challenge = currentRound.getCurrent()
        if (challenge == null) return null
        val guess = currentRound.selected
        if (guess == null) return null
        val distance = Scoring.distance(challenge.location, guess)
        val result = GuessResult(
            challenge = challenge,
            guess = guess,
            distanceMeters = distance,
            points = Scoring.points(distance)
        )

        round = RoundState(currentRound.challenges, currentRound.results + result, null)
        saveRoundAndNotify()

        saveLatestScore()
        return result
    }

    private fun saveRoundAndNotify() {
        store.save(round)
        notifyChange()
    }

    fun saveLatestScore() {
        val result = round?.results?.lastOrNull()
        if (result == null) return
        if (scoresBeingSaved.contains(result.id)) return
        scoresBeingSaved.add(result.id)
        message = "Saving score…"
        notifyChange()
        repository.saveScore(result, ScoreSaveHandler(result))
    }

    fun updateDraftTitle(title: String) {
        draftTitle = title
    }

    fun updateDraftPoint(point: LatLng) {
        require(Campus.contains(point))
        draftPoint = point
        notifyChange()
    }

    fun updateDraftPhoto(bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_PHOTO_BYTES)
        draftPhoto = bytes
        notifyChange()
    }

    fun submitPhoto(done: SubmissionListener) {

        if (submitting) return
        val title = draftTitle.trim()
        val location = draftPoint
        val photo = draftPhoto

        if (title.length !in 3..80 || location == null || photo == null) {
            message = "Enter a title of 3–80 characters, choose a photo, and tap its campus location."
            notifyChange()
            done.onResult(false)
            return
        }
        submitting = true
        message = "Uploading photo…"
        notifyChange()

        repository.submit(title, photo, location, getDifficulty(), PhotoSaveHandler(done))
    }

    private fun clearDraft() {
        draftPhoto = null
        draftPoint = null
        draftTitle = ""
    }

    companion object {
        const val MAX_PHOTO_BYTES = 5 * 1024 * 1024
    }

    fun getChallenges(): List<Challenge> {

        return challenges

    }
    fun getRound(): RoundState? {
        return round
    }
    fun getMessage(): String {
        return message
    }
    fun getLoading(): Boolean {
        return loading
    }
    fun getSubmitting(): Boolean {
        return submitting
    }
    fun getBestScore(): Int? {
        return bestScore
    }
    fun getDraftPhoto(): ByteArray? {
        return draftPhoto
    }
    fun getDraftPoint(): LatLng? {
        return draftPoint
    }
    fun getDraftTitle(): String {
        return draftTitle
    }

    private inner class BestScoreHandler(private val requestedVersion: Int) : BestScoreListener {
        override fun onResult(score: Int?, error: String?) {
            if (requestedVersion == browseVersion) {
                bestScore = score
                notifyChange()
            }
        }
    }

    private inner class ChallengeHandler(private val requestedVersion: Int) : ChallengeListener {
        override fun onResult(items: List<Challenge>?, error: String?) {

            if (requestedVersion == browseVersion) {
                loading = false

                challenges = items.orEmpty().sortedBy { it.title }
                message = when {
                    error != null -> error
                    challenges.isEmpty() -> "No challenges at this difficulty. Submit the first photo."
                    else -> "Choose a challenge to begin a round."
                }
                notifyChange()
            }
        }
    }

    private inner class ScoreSaveHandler(private val result: GuessResult) : CompletionListener {
        override fun onResult(error: String?) {

            scoresBeingSaved.remove(result.id)
            message = if (error == null) {
                "Score saved."
            } else {
                "Score not saved: $error. Tap Retry score."
            }
            notifyChange()
        }
    }

    private inner class PhotoSaveHandler(private val done: SubmissionListener) : CompletionListener {
        override fun onResult(error: String?) {
            submitting = false
            if (error == null) clearDraft()

            message = if (error == null) "Photo submitted. It is now available to other players." else error
            notifyChange()
            done.onResult(error == null)
        }
    }
}
