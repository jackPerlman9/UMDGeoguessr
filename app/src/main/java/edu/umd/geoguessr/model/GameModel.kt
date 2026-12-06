package edu.umd.geoguessr.model

/** Controllers use this model for all application data. Repository and stores stay private. */
class GameModel(private val repository: ChallengeRepository, private val preferences: Preferences, private val store: RoundStore) {
    val serviceDescription get() = repository.description
    val difficulty get() = preferences.difficulty
    val sound get() = preferences.sound
    var challenges: List<Challenge> = emptyList(); private set
    var round: RoundState? = store.load(); private set
    var message = ""; private set
    var loading = false; private set
    var submitting = false; private set
    var bestScore: Int? = null; private set
    var draftPhoto: ByteArray? = null; private set
    var draftPoint: GeoPoint? = null; private set
    var draftTitle = ""; private set
    private val observers = mutableSetOf<() -> Unit>()
    private var subscription: Subscription? = null
    private var generation = 0
    private val saving = mutableSetOf<String>()
    fun addObserver(observer: () -> Unit) { observers.add(observer); observer() }
    fun removeObserver(observer: () -> Unit) { observers.remove(observer) }
    private fun notifyChange() { observers.toList().forEach { it() } }
    fun browse() {
        stopBrowsing()
        val token = generation
        loading = true; challenges = emptyList(); message = "Loading challenges…"; notifyChange()
        repository.bestScore { score, _ -> if(token == generation) { bestScore = score; notifyChange() } }
        subscription = repository.observe(difficulty) { items, error ->
            if (token == generation) {
                loading = false
                challenges = items.orEmpty().sortedBy { it.title }
                message = error ?: if (challenges.isEmpty()) "No challenges at this difficulty. Submit the first photo." else "Choose a challenge to begin a round."
                notifyChange()
            }
        }
    }
    fun stopBrowsing() { generation++; subscription?.cancel(); subscription = null }
    fun setDifficulty(value: Difficulty) { if (value != difficulty) { preferences.difficulty = value; browse() } }
    fun setSound(value: Boolean) { preferences.sound = value; notifyChange() }
    fun startRound(firstId: String) {
        val first = challenges.firstOrNull { it.id == firstId } ?: return
        val ordered = listOf(first) + challenges.filter { it.id != firstId }.shuffled().take(4)
        round = RoundState(ordered); store.save(round); notifyChange()
    }
    fun selectGuess(point: GeoPoint) { require(Campus.contains(point)) { "Choose a point inside the campus area" }; round = round?.takeUnless { it.complete }?.copy(selected = point) ?: return; store.save(round); notifyChange() }
    fun submitGuess(): GuessResult? {
        val current = round ?: return null
        val challenge = current.current ?: return null
        val guess = current.selected ?: return null
        val distance = Scoring.distance(challenge.location, guess)
        val result = GuessResult(challenge = challenge, guess = guess, distanceMeters = distance, points = Scoring.points(distance))
        round = current.copy(results = current.results + result, selected = null)
        store.save(round); notifyChange(); saveLatestScore()
        return result
    }
    fun saveLatestScore() {
        val result = round?.results?.lastOrNull() ?: return
        if (!saving.add(result.id)) return
        message = "Saving score…"; notifyChange()
        repository.saveScore(result) { error ->
            saving.remove(result.id)
            message = error?.let { "Score not saved: $it. Tap Retry score." } ?: if(serviceDescription.startsWith("LOCAL")) "Demo score kept for this session." else "Score saved."
            notifyChange()
        }
    }
    fun updateDraftTitle(title: String) { draftTitle = title }
    fun updateDraftPoint(point: GeoPoint) { require(Campus.contains(point)); draftPoint = point; notifyChange() }
    fun updateDraftPhoto(bytes: ByteArray) { require(bytes.isNotEmpty() && bytes.size <= 5*1024*1024); draftPhoto = bytes; notifyChange() }
    fun submitPhoto(done: (Boolean) -> Unit) {
        if (submitting) return
        val title = draftTitle.trim()
        val point = draftPoint
        val photo = draftPhoto
        if (title.length !in 3..80 || point == null || photo == null) { message = "Enter a title of 3–80 characters, choose a photo, and tap its campus location."; notifyChange(); done(false); return }
        submitting = true; message = "Uploading photo…"; notifyChange()
        repository.submit(title, photo, point, difficulty) { error ->
            submitting = false
            if (error == null) { draftPhoto = null; draftPoint = null; draftTitle = "" }
            message = error ?: if(serviceDescription.startsWith("LOCAL")) "Demo photo added for this app session." else "Photo submitted. It is now available to other players."
            notifyChange(); done(error == null)
        }
    }
}
