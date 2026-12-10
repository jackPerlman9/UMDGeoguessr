package edu.umd.geoguessr.model

/**
 * Model shared by the four controllers. Activities request actions here and
 * redraw when notified. All service and preference access stays behind this model.
 */
class GameModel(
    private val repository: ChallengeRepository,
    private val preferences: Preferences,
    private val store: RoundStore
) {
    val serviceDescription: String
        get() = repository.description
    val difficulty: Difficulty
        get() = preferences.difficulty
    val sound: Boolean
        get() = preferences.sound

    var challenges: List<Challenge> = emptyList()
        private set
    var round: RoundState? = store.load()
        private set
    var message = ""
        private set
    var loading = false
        private set
    var submitting = false
        private set
    var bestScore: Int? = null
        private set
    var draftPhoto: ByteArray? = null
        private set
    var draftPoint: GeoPoint? = null
        private set
    var draftTitle = ""
        private set

    private val observers = mutableSetOf<() -> Unit>()
    private var challengeSubscription: Subscription? = null
    private var browseVersion = 0
    private val scoresBeingSaved = mutableSetOf<String>()

    fun addObserver(observer: () -> Unit) {
        observers.add(observer)
        observer()
    }

    fun removeObserver(observer: () -> Unit) {
        observers.remove(observer)
    }

    private fun notifyChange() {
        // Copy before notifying: a callback can navigate away and unregister.
        for (observer in observers.toList()) observer()
    }

    fun browse() {
        stopBrowsing()
        val requestedVersion = browseVersion
        loading = true
        challenges = emptyList()
        message = "Loading challenges…"
        notifyChange()

        repository.bestScore { score, _ ->
            if (requestedVersion == browseVersion) {
                bestScore = score
                notifyChange()
            }
        }
        challengeSubscription = repository.observe(difficulty) { items, error ->
            // A slow reply for an earlier difficulty must not replace this list.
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

    fun stopBrowsing() {
        browseVersion++
        challengeSubscription?.cancel()
        challengeSubscription = null
    }

    fun setDifficulty(value: Difficulty) {
        if (value != difficulty) {
            preferences.difficulty = value
            browse()
        }
    }

    fun setSound(value: Boolean) {
        preferences.sound = value
        notifyChange()
    }

    fun startRound(firstId: String) {
        val firstChallenge = challenges.firstOrNull { it.id == firstId } ?: return
        val otherChallenges = challenges.filter { it.id != firstId }.shuffled().take(4)
        round = RoundState(listOf(firstChallenge) + otherChallenges)
        saveRoundAndNotify()
    }

    fun selectGuess(point: GeoPoint) {
        require(Campus.contains(point)) { "Choose a point inside the campus area" }
        val currentRound = round ?: return
        if (currentRound.complete) return
        round = currentRound.copy(selected = point)
        saveRoundAndNotify()
    }

    fun submitGuess(): GuessResult? {
        val currentRound = round ?: return null
        val challenge = currentRound.current ?: return null
        val guess = currentRound.selected ?: return null
        val distance = Scoring.distance(challenge.location, guess)
        val result = GuessResult(
            challenge = challenge,
            guess = guess,
            distanceMeters = distance,
            points = Scoring.points(distance)
        )
        round = currentRound.copy(
            results = currentRound.results + result,
            selected = null
        )
        saveRoundAndNotify()
        saveLatestScore()
        return result
    }

    private fun saveRoundAndNotify() {
        store.save(round)
        notifyChange()
    }

    fun saveLatestScore() {
        val result = round?.results?.lastOrNull() ?: return
        if (!scoresBeingSaved.add(result.id)) return
        message = "Saving score…"
        notifyChange()
        repository.saveScore(result) { error ->
            scoresBeingSaved.remove(result.id)
            message = if (error == null) {
                "Score saved."
            } else {
                "Score not saved: $error. Tap Retry score."
            }
            notifyChange()
        }
    }

    fun updateDraftTitle(title: String) {
        draftTitle = title
    }

    fun updateDraftPoint(point: GeoPoint) {
        require(Campus.contains(point))
        draftPoint = point
        notifyChange()
    }

    fun updateDraftPhoto(bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_PHOTO_BYTES)
        draftPhoto = bytes
        notifyChange()
    }

    fun submitPhoto(done: (Boolean) -> Unit) {
        if (submitting) return
        val title = draftTitle.trim()
        val location = draftPoint
        val photo = draftPhoto
        if (title.length !in 3..80 || location == null || photo == null) {
            message = "Enter a title of 3–80 characters, choose a photo, and tap its campus location."
            notifyChange()
            done(false)
            return
        }
        submitting = true
        message = "Uploading photo…"
        notifyChange()
        repository.submit(title, photo, location, difficulty) { error ->
            submitting = false
            if (error == null) clearDraft()
            // Retain the draft after a failure so the player can retry it.
            message = error ?: "Photo submitted. It is now available to other players."
            notifyChange()
            done(error == null)
        }
    }

    private fun clearDraft() {
        draftPhoto = null
        draftPoint = null
        draftTitle = ""
    }

    companion object {
        const val MAX_PHOTO_BYTES = 5 * 1024 * 1024
    }
}
