package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng

/**
 * Model shared by the four controllers. Activities request actions here and
 * redraw when notified. All service and preference access stays behind this model.
 */
class GameModel(
    private val repository: ChallengeRepository,
    private val preferences: Preferences,
    private val store: RoundStore
) {
    // Read-only properties expose settings/service labels to controllers. Getters
    // delegate to the stores instead of keeping a second, potentially stale setting copy.
    fun getServiceDescription(): String {
        return repository.getDescription()
    }
    fun getDifficulty(): Int {
        return preferences.getDifficulty()
    }
    fun getSound(): Boolean {
        return preferences.getSound()
    }

    // Getter methods let controllers read state. Private fields force changes through
    // model actions, where validation, persistence, and notifications happen together.
    private var challenges: List<Challenge> = emptyList()
    // Load the phone's saved round on startup. RoundState? means a round can be absent.
    private var round: RoundState? = store.load()
    // These values describe current loading/upload status and the player's best score.
    // The message is rendered by whichever screen is observing the model.
    private var message = ""
    private var loading = false
    private var submitting = false
    private var bestScore: Int? = null
    // Submission draft: JPEG bytes, campus pin, and title. It lives in memory so
    // Activity rotation keeps it, but process death does not preserve an unfinished upload.
    private var draftPhoto: ByteArray? = null
    private var draftPoint: LatLng? = null
    private var draftTitle = ""

    // Named listener objects follow the implement/create/register pattern from class.
    private val listeners = ArrayList<GameListener>()
    // Keep a cancellation handle for the active Firebase challenge listener.
    private var challengeSubscription: Subscription? = null
    // Increment this number when browsing restarts/stops. Old asynchronous replies
    // can then be recognized and ignored.
    private var browseVersion = 0
    // Track pending result IDs so rapid Retry taps cannot start overlapping saves.
    private val scoresBeingSaved = ArrayList<String>()

    // Register once, then display the current state immediately.
    fun addGameListener(listener: GameListener) {
        if (!listeners.contains(listener)) listeners.add(listener)
        listener.onGameChanged()
    }

    fun removeGameListener(listener: GameListener) {
        listeners.remove(listener)
    }

    private fun notifyChange() {
        // A handler can unregister during notification; iterate over a separate list.
        val currentListeners = ArrayList(listeners)
        for (listener in currentListeners) listener.onGameChanged()
    }

    // Start fresh requests for this difficulty. Repository callbacks run later,
    // after Firebase responds; the controller does not wait for network work.
    fun browse() {
        stopBrowsing()
        // Capture the version for this request before any callback arrives.
        val requestedVersion = browseVersion
        loading = true
        challenges = emptyList()
        message = "Loading challenges…"
        notifyChange()

        // Create and register the named handlers, as in the class listener examples.
        repository.bestScore(BestScoreHandler(requestedVersion))
        challengeSubscription = repository.observe(getDifficulty(), ChallengeHandler(requestedVersion))
    }

    // Invalidate outstanding replies and detach the live listener. ?. calls cancel
    // only if a subscription exists; assigning null drops the handle.
    fun stopBrowsing() {
        browseVersion++
        challengeSubscription?.cancel()
        challengeSubscription = null
    }

    // Save a changed preference and reload that difficulty's challenges. Selecting
    // the same difficulty avoids an unnecessary subscription restart.
    fun setDifficulty(value: Int) {
        if (value < Difficulty.EASY || value > Difficulty.HARD) {
            throw IllegalArgumentException("Unknown difficulty")
        }
        if (value != getDifficulty()) {
            preferences.setDifficulty(value)
            browse()
        }
    }

    // Write the preference through its store and tell visible screens it changed.
    fun setSound(value: Boolean) {
        preferences.setSound(value)
        notifyChange()
    }

    // Start with the tapped challenge, then choose up to four other distinct photos.
    // Fewer available photos produce a shorter round; an unknown ID is ignored.
    fun startRound(firstId: String) {
        // Find the requested challenge using an explicit search loop.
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

    // Validate bounds, then construct the next round state with its new pin.
    fun selectGuess(point: LatLng) {
        require(Campus.contains(point)) { "Choose a point inside the campus area" }
        val currentRound = round
        if (currentRound == null) return
        if (currentRound.isComplete()) return
        round = RoundState(currentRound.challenges, currentRound.results, point)
        saveRoundAndNotify()
    }

    // Require a current photo and pin, calculate the result, then persist it.
    // Returning null means nothing could be submitted; a result means success locally.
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
        // Appending one result advances RoundState.current to the next photo. Clear
        // the selected pin so the next challenge requires a fresh guess.
        round = RoundState(currentRound.challenges, currentRound.results + result, null)
        saveRoundAndNotify()
        // Cloud saving follows the local save. A network failure can be retried from
        // results without losing the completed guess or awarding points twice.
        saveLatestScore()
        return result
    }

    // Keep the on-phone snapshot up to date before asking screens to redraw.
    private fun saveRoundAndNotify() {
        store.save(round)
        notifyChange()
    }

    // Save the newest result under its existing ID. The repository uses this ID
    // as the document name, so a retry addresses the same score record.
    fun saveLatestScore() {
        val result = round?.results?.lastOrNull()
        if (result == null) return
        if (scoresBeingSaved.contains(result.id)) return
        scoresBeingSaved.add(result.id)
        message = "Saving score…"
        notifyChange()
        repository.saveScore(result, ScoreSaveHandler(result))
    }

    // Keep typing in memory. No redraw is needed because the EditText already shows the edit.
    fun updateDraftTitle(title: String) {
        draftTitle = title
    }

    // Only campus locations are valid photo submissions; a new point redraws the map.
    fun updateDraftPoint(point: LatLng) {
        require(Campus.contains(point))
        draftPoint = point
        notifyChange()
    }

    // Accept only a nonempty JPEG-sized byte array prepared by PhotoModel.
    // The size guard matches the upload limit; it does not inspect the image format itself.
    fun updateDraftPhoto(bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_PHOTO_BYTES)
        draftPhoto = bytes
        notifyChange()
    }

    // done is a callback returning true/false to the controller when validation or
    // the upload finishes. The repository's separate callback reports an optional error.
    fun submitPhoto(done: SubmissionListener) {
        // Ignore another submit request while an upload is already pending.
        if (submitting) return
        val title = draftTitle.trim()
        val location = draftPoint
        val photo = draftPhoto
        // Validate all required inputs before starting any Firebase write.
        if (title.length !in 3..80 || location == null || photo == null) {
            message = "Enter a title of 3–80 characters, choose a photo, and tap its campus location."
            notifyChange()
            done.onResult(false)
            return
        }
        submitting = true
        message = "Uploading photo…"
        notifyChange()
        // Send a snapshot of the draft and current difficulty to the service adapter.
        // It uploads the image and then saves the challenge metadata.
        repository.submit(title, photo, location, getDifficulty(), PhotoSaveHandler(done))
    }

    // Clear only after successful submission; failures retain the player's work for retry.
    private fun clearDraft() {
        draftPhoto = null
        draftPoint = null
        draftTitle = ""
    }

    // A companion object holds values shared by every GameModel instance.
    // Bytes are measured in MiB: 5 * 1024 * 1024 bytes is the maximum upload size.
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
            // A slow reply for an earlier difficulty must not replace this list.
            if (requestedVersion == browseVersion) {
                loading = false
                // Convert a missing list to an empty list and sort by title for consistent ordering.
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
            // Whether saving succeeds or fails, remove the pending marker so retry is possible.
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
            // Retain the draft after a failure so the player can retry it.
            message = if (error == null) "Photo submitted. It is now available to other players." else error
            notifyChange()
            done.onResult(error == null)
        }
    }
}
