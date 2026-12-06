package edu.umd.geoguessr.model
import org.junit.Assert.*
import org.junit.Test

class GameModelTest {
    private class Prefs: Preferences { override var difficulty=Difficulty.EASY; override var sound=true }
    private class Store: RoundStore { var value: RoundState?=null; override fun load()=value; override fun save(round: RoundState?) { value=round } }
    private class Repo: ChallengeRepository {
        override val description="Test"
        val list=(1..6).map { Challenge("$it","Photo $it","https://example.com/test.jpg",Campus.center,Difficulty.EASY) }
        val callbacks=mutableListOf<(List<Challenge>?,String?)->Unit>()
        val saved=mutableListOf<GuessResult>(); var cancelled=0; var uploads=0; var scoreError: String?=null
        override fun observe(difficulty: Difficulty,update: (List<Challenge>?,String?)->Unit): Subscription { callbacks.add(update); update(list,null); return Subscription { cancelled++ } }
        override fun saveScore(result: GuessResult,done: (String?)->Unit) { saved.add(result); done(scoreError) }
        override fun submit(title: String,photo: ByteArray,point: GeoPoint,difficulty: Difficulty,done: (String?)->Unit) { uploads++; done(null) }
    }
    @Test fun identicalLocationEarnsFullPoints() { assertEquals(0.0,Scoring.distance(Campus.center,Campus.center),0.00001); assertEquals(5000,Scoring.points(0.0)) }
    @Test fun knownDistanceAndSymmetry() {
        val a=GeoPoint(0.0,0.0); val b=GeoPoint(0.0,1.0)
        assertEquals(111194.93,Scoring.distance(a,b),1.0); assertEquals(Scoring.distance(a,b),Scoring.distance(b,a),0.00001)
    }
    @Test fun scoreDecreasesWithDistance() { assertTrue(Scoring.points(20.0)>Scoring.points(200.0)); assertEquals(0,Scoring.points(100000.0)) }
    @Test(expected=IllegalArgumentException::class) fun nonfiniteCoordinateRejected() { GeoPoint(Double.NaN,0.0) }
    @Test(expected=IllegalArgumentException::class) fun negativeDistanceRejected() { Scoring.points(-1.0) }
    @Test fun campusBounds() { assertTrue(Campus.contains(Campus.center)); assertFalse(Campus.contains(GeoPoint(0.0,0.0))) }
    @Test fun preferencesWriteThroughModel() {
        val prefs=Prefs(); val repo=Repo(); val model=GameModel(repo,prefs,Store())
        model.setDifficulty(Difficulty.HARD); model.setSound(false)
        assertEquals(Difficulty.HARD,prefs.difficulty); assertFalse(prefs.sound)
    }
    @Test fun staleDifficultyCallbackCannotReplaceCurrentList() {
        val repo=Repo(); val model=GameModel(repo,Prefs(),Store()); model.browse(); model.setDifficulty(Difficulty.HARD)
        repo.callbacks[0](emptyList(),"stale error")
        assertEquals(6,model.challenges.size); assertFalse(model.message.contains("stale")); assertEquals(1,repo.cancelled)
    }
    @Test fun roundStartsWithChosenChallengeAndAtMostFiveUniquePhotos() {
        val repo=Repo(); val model=GameModel(repo,Prefs(),Store()); model.browse(); model.startRound("3")
        assertEquals("3",model.round!!.current!!.id); assertEquals(5,model.round!!.challenges.size); assertEquals(5,model.round!!.challenges.map { it.id }.distinct().size)
    }
    @Test fun guessingRequiresPinAndCannotDoubleSubmit() {
        val repo=Repo(); val store=Store(); val model=GameModel(repo,Prefs(),store); model.browse(); model.startRound("1")
        assertNull(model.submitGuess()); model.selectGuess(Campus.center); assertNotNull(model.submitGuess()); assertNull(model.submitGuess())
        assertEquals(1,repo.saved.size); assertEquals(1,store.value!!.results.size); assertEquals(5000,store.value!!.totalPoints)
    }
    @Test fun completedRoundStopsAtFiveAndRestoresSharedData() {
        val repo=Repo(); val store=Store(); val model=GameModel(repo,Prefs(),store); model.browse(); model.startRound("1")
        repeat(5) { model.selectGuess(Campus.center); assertNotNull(model.submitGuess()) }
        assertTrue(model.round!!.complete); assertNull(model.submitGuess()); assertEquals(25000,model.round!!.totalPoints)
        assertEquals(model.round,GameModel(repo,Prefs(),store).round)
    }
    @Test fun submissionValidatesAndClearsDraftOnSuccess() {
        val repo=Repo(); val model=GameModel(repo,Prefs(),Store())
        model.submitPhoto { assertFalse(it) }; assertEquals(0,repo.uploads)
        model.updateDraftTitle("Library"); model.updateDraftPhoto(byteArrayOf(1)); model.updateDraftPoint(Campus.center)
        model.submitPhoto { assertTrue(it) }; assertEquals(1,repo.uploads); assertNull(model.draftPhoto); assertNull(model.draftPoint); assertEquals("",model.draftTitle)
    }
    @Test fun scoreRetryUsesSameDocumentId() {
        val repo=Repo(); val model=GameModel(repo,Prefs(),Store()); model.browse(); model.startRound("1"); repo.scoreError="Offline"
        model.selectGuess(Campus.center); model.submitGuess(); assertTrue(model.message.contains("not saved"))
        repo.scoreError=null; model.saveLatestScore(); assertEquals(repo.saved[0].id,repo.saved[1].id); assertEquals("Score saved.",model.message)
    }
    @Test fun invalidRoundResultOrderRejected() {
        val repo=Repo(); val c=repo.list
        assertThrows(IllegalArgumentException::class.java) { RoundState(c,listOf(GuessResult(challenge=c[1],guess=Campus.center,distanceMeters=0.0,points=5000))) }
    }
    @Test fun stoppedListenerDoesNotUpdateScreen() {
        val repo=Repo(); val model=GameModel(repo,Prefs(),Store()); model.browse(); model.stopBrowsing(); repo.callbacks[0](emptyList(),null)
        assertEquals(6,model.challenges.size)
    }
}
