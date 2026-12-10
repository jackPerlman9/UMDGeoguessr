package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.*
import org.junit.Test
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith

/** On-device model tests: no network calls and no writes to the group's Firebase data. */
@RunWith(AndroidJUnit4::class)
class GameModelTest {
    private class TestPreferences : Preferences {
        private var difficulty = Difficulty.EASY
        override fun getDifficulty(): Int { return difficulty }
        override fun setDifficulty(value: Int) { difficulty = value }
        private var sound = true
        override fun getSound(): Boolean { return sound }
        override fun setSound(value: Boolean) { sound = value }
    }

    private class MemoryRoundStore : RoundStore {
        var value: RoundState? = null
        override fun load() = value
        override fun save(round: RoundState?) { value = round }
    }

    private class TestRepository : ChallengeRepository {
        override fun getDescription(): String { return "Test" }
        val challenges = (1..6).map {
            Challenge("$it", "Photo $it", "https://example.com/test.jpg", Campus.center, Difficulty.EASY)
        }
        val listCallbacks = mutableListOf<ChallengeListener>()
        val bestCallbacks = mutableListOf<BestScoreListener>()
        val savedScores = mutableListOf<GuessResult>()
        var cancelledListeners = 0
        var uploadCount = 0
        var scoreError: String? = null
        var uploadError: String? = null
        var holdUploads = false
        var holdScores = false
        var pendingUpload: (CompletionListener)? = null
        var pendingScore: (CompletionListener)? = null

        override fun observe(
            difficulty: Int,
            update: ChallengeListener
        ): Subscription {
            listCallbacks.add(update)
            update.onResult(challenges, null)
            class CancellationHandler7 : Subscription {
                override fun cancel() {
                    cancelledListeners++
                }
            }
            return CancellationHandler7()
        }

        override fun bestScore(done: BestScoreListener) {
            bestCallbacks.add(done)
            done.onResult(null, null)
        }

        override fun saveScore(result: GuessResult, done: CompletionListener) {
            savedScores.add(result)
            if (holdScores) pendingScore = done else done.onResult(scoreError)
        }

        override fun submit(
            title: String, photo: ByteArray, point: LatLng,
            difficulty: Int, done: CompletionListener
        ) {
            uploadCount++
            if (holdUploads) pendingUpload = done else done.onResult(uploadError)
        }
    }

    private fun validDraft(model: GameModel) {
        model.updateDraftTitle("Library")
        model.updateDraftPhoto(byteArrayOf(1))
        model.updateDraftPoint(Campus.center)
    }

    @Test fun identicalLocationEarnsFullPoints() {
        assertEquals(0.0, Scoring.distance(Campus.center, Campus.center), 0.00001)
        assertEquals(5000, Scoring.points(0.0))
    }

    @Test fun knownDistanceAndSymmetry() {
        val first = LatLng(0.0, 0.0)
        val second = LatLng(0.0, 1.0)
        assertEquals(111319.49, Scoring.distance(first, second), 1.0)
        assertEquals(Scoring.distance(first, second), Scoring.distance(second, first), 0.00001)
    }

    @Test fun scoreDecreasesWithDistance() {
        assertTrue(Scoring.points(20.0) > Scoring.points(200.0))
        assertEquals(0, Scoring.points(100000.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonfiniteCoordinateRejected() {
        val model = GameModel(TestRepository(), TestPreferences(), MemoryRoundStore())
        model.updateDraftPoint(LatLng(Double.NaN, 0.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeDistanceRejected() { Scoring.points(-1.0) }

    @Test fun campusBounds() {
        assertTrue(Campus.contains(Campus.center))
        assertFalse(Campus.contains(LatLng(0.0, 0.0)))
    }

    @Test fun preferencesWriteThroughModel() {
        val preferences = TestPreferences()
        val model = GameModel(TestRepository(), preferences, MemoryRoundStore())
        model.setDifficulty(Difficulty.HARD)
        model.setSound(false)
        assertEquals(Difficulty.HARD, preferences.getDifficulty())
        assertFalse(preferences.getSound())
    }

    @Test fun staleDifficultyCallbackCannotReplaceCurrentList() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        model.setDifficulty(Difficulty.HARD)
        repository.listCallbacks[0].onResult(emptyList(), "stale error")
        assertEquals(6, model.getChallenges().size)
        assertFalse(model.getMessage().contains("stale"))
        assertEquals(1, repository.cancelledListeners)
    }

    @Test fun roundStartsWithChosenChallengeAndAtMostFiveUniquePhotos() {
        val model = GameModel(TestRepository(), TestPreferences(), MemoryRoundStore())
        model.browse()
        model.startRound("3")
        assertEquals("3", model.getRound()!!.getCurrent()!!.id)
        assertEquals(5, model.getRound()!!.challenges.size)
        assertEquals(5, model.getRound()!!.challenges.map { it.id }.distinct().size)
    }

    @Test fun guessingRequiresPinAndCannotDoubleSubmit() {
        val repository = TestRepository()
        val store = MemoryRoundStore()
        val model = GameModel(repository, TestPreferences(), store)
        model.browse()
        model.startRound("1")
        assertNull(model.submitGuess())
        model.selectGuess(Campus.center)
        assertNotNull(model.submitGuess())
        assertNull(model.submitGuess())
        assertEquals(1, repository.savedScores.size)
        assertEquals(1, store.value!!.results.size)
        assertEquals(5000, store.value!!.getTotalPoints())
    }

    @Test fun completedRoundStopsAtFiveAndRestoresSharedData() {
        val repository = TestRepository()
        val store = MemoryRoundStore()
        val model = GameModel(repository, TestPreferences(), store)
        model.browse()
        model.startRound("1")
        repeat(5) {
            model.selectGuess(Campus.center)
            assertNotNull(model.submitGuess())
        }
        assertTrue(model.getRound()!!.isComplete())
        assertNull(model.submitGuess())
        assertEquals(25000, model.getRound()!!.getTotalPoints())
        assertEquals(model.getRound(), GameModel(repository, TestPreferences(), store).getRound())
    }

    @Test fun submissionValidatesAndClearsDraftOnSuccess() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        class SubmissionHandler1 : SubmissionListener {
            override fun onResult(success: Boolean) {
                assertFalse(success)
            }
        }
        model.submitPhoto(SubmissionHandler1())
        assertEquals(0, repository.uploadCount)
        validDraft(model)
        class SubmissionHandler2 : SubmissionListener {
            override fun onResult(success: Boolean) {
                assertTrue(success)
            }
        }
        model.submitPhoto(SubmissionHandler2())
        assertEquals(1, repository.uploadCount)
        assertNull(model.getDraftPhoto())
        assertNull(model.getDraftPoint())
        assertEquals("", model.getDraftTitle())
    }

    @Test fun scoreRetryUsesSameDocumentId() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        model.startRound("1")
        repository.scoreError = "Offline"
        model.selectGuess(Campus.center)
        model.submitGuess()
        assertTrue(model.getMessage().contains("not saved"))
        repository.scoreError = null
        model.saveLatestScore()
        assertEquals(repository.savedScores[0].id, repository.savedScores[1].id)
        assertEquals("Score saved.", model.getMessage())
    }

    @Test fun invalidRoundResultOrderRejected() {
        val challenges = TestRepository().challenges
        assertThrows(IllegalArgumentException::class.java) {
            RoundState(challenges, listOf(GuessResult(
                challenge = challenges[1], guess = Campus.center, distanceMeters = 0.0, points = 5000
            )))
        }
    }

    @Test fun stoppedListenerDoesNotUpdateScreen() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        model.stopBrowsing()
        repository.listCallbacks[0].onResult(emptyList(), null)
        assertEquals(6, model.getChallenges().size)
    }

    @Test fun failedUploadRetainsDraftAndCanBeRetried() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        validDraft(model)
        repository.uploadError = "Network unavailable"
        class SubmissionHandler3 : SubmissionListener {
            override fun onResult(success: Boolean) {
                assertFalse(success)
            }
        }
        model.submitPhoto(SubmissionHandler3())
        assertEquals("Library", model.getDraftTitle())
        assertNotNull(model.getDraftPhoto())
        assertEquals(Campus.center, model.getDraftPoint())
        assertFalse(model.getSubmitting())
        repository.uploadError = null
        class SubmissionHandler4 : SubmissionListener {
            override fun onResult(success: Boolean) {
                assertTrue(success)
            }
        }
        model.submitPhoto(SubmissionHandler4())
        assertEquals(2, repository.uploadCount)
        assertNull(model.getDraftPhoto())
    }

    @Test fun secondTapCannotStartAnotherPendingUpload() {
        val repository = TestRepository()
        repository.holdUploads = true
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        validDraft(model)
        class SubmissionHandler5 : SubmissionListener {
            override fun onResult(success: Boolean) {
                assertTrue(success)
            }
        }
        model.submitPhoto(SubmissionHandler5())
        class SubmissionHandler6 : SubmissionListener {
            override fun onResult(success: Boolean) {
                fail("Duplicate request should not start")
            }
        }
        model.submitPhoto(SubmissionHandler6())
        assertEquals(1, repository.uploadCount)
        assertTrue(model.getSubmitting())
        repository.pendingUpload!!.onResult(null)
        assertFalse(model.getSubmitting())
        assertNull(model.getDraftPhoto())
    }

    @Test fun retryCannotDuplicateAPendingScoreWrite() {
        val repository = TestRepository()
        repository.holdScores = true
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        model.startRound("1")
        model.selectGuess(Campus.center)
        model.submitGuess()
        model.saveLatestScore()
        assertEquals(1, repository.savedScores.size)
        repository.pendingScore!!.onResult(null)
        assertEquals("Score saved.", model.getMessage())
    }

    @Test fun aSingleAvailablePhotoCompletesAOnePhotoRound() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        repository.listCallbacks.last().onResult(repository.challenges.take(1), null)
        model.startRound("1")
        model.selectGuess(Campus.center)
        model.submitGuess()
        assertTrue(model.getRound()!!.isComplete())
        assertEquals(1, model.getRound()!!.results.size)
    }

    @Test fun stalePersonalBestCallbackIsIgnored() {
        val repository = TestRepository()
        val model = GameModel(repository, TestPreferences(), MemoryRoundStore())
        model.browse()
        model.setDifficulty(Difficulty.HARD)
        repository.bestCallbacks[1].onResult(2000, null)
        repository.bestCallbacks[0].onResult(5000, null)
        assertEquals(2000, model.getBestScore())
    }

    @Test fun outsideCampusInputCannotChangeSavedPinOrDraft() {
        val store = MemoryRoundStore()
        val model = GameModel(TestRepository(), TestPreferences(), store)
        model.browse()
        model.startRound("1")
        model.selectGuess(Campus.center)
        assertThrows(IllegalArgumentException::class.java) { model.selectGuess(LatLng(0.0, 0.0)) }
        assertThrows(IllegalArgumentException::class.java) { model.updateDraftPoint(LatLng(0.0, 0.0)) }
        assertEquals(Campus.center, store.value!!.selected)
        assertNull(model.getDraftPoint())
    }

    @Test fun aHandlerCanUnregisterDuringNotification() {
        val model = GameModel(TestRepository(), TestPreferences(), MemoryRoundStore())
        class GameHandler : GameListener {
            var calls = 0
            override fun onGameChanged() {
                calls++
                model.removeGameListener(this)
            }
        }
        val handler = GameHandler()
        model.addGameListener(handler)
        model.setSound(false)
        assertEquals(1, handler.calls)
    }

    @Test fun duplicateRegistrationDoesNotDuplicateLaterNotifications() {
        val model = GameModel(TestRepository(), TestPreferences(), MemoryRoundStore())
        class GameHandler : GameListener {
            var calls = 0
            override fun onGameChanged() { calls++ }
        }
        val handler = GameHandler()
        model.addGameListener(handler)
        model.addGameListener(handler)
        val initialCalls = handler.calls
        model.setSound(false)
        assertEquals(initialCalls + 1, handler.calls)
        model.removeGameListener(handler)
        model.setSound(true)
        assertEquals(initialCalls + 1, handler.calls)
    }
}
