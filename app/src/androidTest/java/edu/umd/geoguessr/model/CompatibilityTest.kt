package edu.umd.geoguessr.model

import com.google.android.gms.maps.model.LatLng
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Device tests use isolated preference names and temporary files, never cloud writes. */
@RunWith(AndroidJUnit4::class)
class CompatibilityTest {
    private val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
    private val context = object : ContextWrapper(targetContext) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            return targetContext.getSharedPreferences("migration_test_$name", mode)
        }
    }
    private val temporaryFiles = mutableListOf<File>()

    @Before fun prepare() { clearTestPreferences() }

    @After fun cleanup() {
        clearTestPreferences()
        for (file in temporaryFiles) file.delete()
    }

    private fun clearTestPreferences() {
        targetContext.getSharedPreferences("migration_test_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
        targetContext.getSharedPreferences("migration_test_round", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test fun preferencesFromEarlierInstallRemainReadable() {
        context.getSharedPreferences("preferences", Context.MODE_PRIVATE).edit()
            .putString("difficulty", "HARD").putBoolean("sound", false).commit()
        val preferences = LocalPreferences(context)
        assertEquals(Difficulty.HARD, preferences.getDifficulty())
        assertFalse(preferences.getSound())
        preferences.setDifficulty(Difficulty.MEDIUM)
        assertEquals(Difficulty.MEDIUM, LocalPreferences(context).getDifficulty())
    }

    @Test fun olderRoundJsonRestoresResultIdAndSelectedPin() {
        // Hand-written pre-migration format, including its original JSON keys.
        val legacy = """{
          "challenges":[
            {"id":"old-1","title":"Old photo","photo":"https://example.com/1.jpg","point":{"lat":38.9869,"lng":-76.9426},"difficulty":"EASY"},
            {"id":"old-2","title":"Next photo","photo":"https://example.com/2.jpg","point":{"lat":38.9869,"lng":-76.9426},"difficulty":"EASY"}
          ],
          "results":[{"id":"existing-score-id","challenge":{"id":"old-1","title":"Old photo","photo":"https://example.com/1.jpg","point":{"lat":38.9869,"lng":-76.9426},"difficulty":"EASY"},"guess":{"lat":38.9869,"lng":-76.9426},"meters":0.0,"points":5000}],
          "selected":{"lat":38.987,"lng":-76.943}
        }"""
        context.getSharedPreferences("round", Context.MODE_PRIVATE).edit()
            .putString("state", legacy).commit()
        val store = LocalRoundStore(context)
        val restored = store.load()!!
        assertEquals("existing-score-id", restored.results[0].id)
        assertEquals("old-2", restored.getCurrent()!!.id)
        assertEquals(LatLng(38.987, -76.943), restored.selected)
        assertEquals(5000, restored.getTotalPoints())
        store.save(restored)
        assertEquals(restored, LocalRoundStore(context).load())
    }

    @Test fun damagedRoundDoesNotCrashStartup() {
        context.getSharedPreferences("round", Context.MODE_PRIVATE).edit()
            .putString("state", "not JSON").commit()
        assertNull(LocalRoundStore(context).load())
    }

    @Test fun importCorrectsJpegOrientationAndReturnsOnMainThread() {
        val file = temporaryFile(".jpg")
        val bitmap = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        val metadata = ExifInterface(file.absolutePath)
        metadata.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
        metadata.saveAttributes()
        val completed = CountDownLatch(1)
        var imported: ByteArray? = null
        var failure: String? = null
        var callbackOnMainThread = false
        val photos = PhotoModel(targetContext)
        class ImportHandler1 : PhotoImportListener {
            override fun onResult(bytes: ByteArray?, error: String?) {
                imported = bytes
                failure = error
                callbackOnMainThread = Looper.myLooper() == Looper.getMainLooper()
                completed.countDown()
            }
        }
        photos.importPhoto(Uri.fromFile(file), ImportHandler1())
        assertTrue(completed.await(10, TimeUnit.SECONDS))
        assertNull(failure)
        assertTrue(callbackOnMainThread)
        val preview = photos.preview(imported!!)!!
        assertEquals(2, preview.width)
        assertEquals(4, preview.height)
        preview.recycle()
    }

    @Test fun unreadablePhotoReturnsAnError() {
        val file = temporaryFile(".jpg")
        file.writeText("This is not an image")
        val completed = CountDownLatch(1)
        var imported: ByteArray? = null
        var failure: String? = null
        class ImportHandler2 : PhotoImportListener {
            override fun onResult(bytes: ByteArray?, error: String?) {
                imported = bytes
                failure = error
                completed.countDown()
            }
        }
        PhotoModel(targetContext).importPhoto(Uri.fromFile(file), ImportHandler2())
        assertTrue(completed.await(10, TimeUnit.SECONDS))
        assertNull(imported)
        assertNotNull(failure)
    }

    @Test fun oversizedSourcePhotoIsRejected() {
        val file = temporaryFile(".jpg")
        file.outputStream().use { stream ->
            val megabyte = ByteArray(1024 * 1024)
            repeat(21) { stream.write(megabyte) }
        }
        val completed = CountDownLatch(1)
        var failure: String? = null
        class ImportHandler3 : PhotoImportListener {
            override fun onResult(ignored: ByteArray?, error: String?) {
                failure = error
                completed.countDown()
            }
        }
        PhotoModel(targetContext).importPhoto(Uri.fromFile(file), ImportHandler3())
        assertTrue(completed.await(10, TimeUnit.SECONDS))
        assertEquals("Image is too large", failure)
    }

    @Test fun invalidStoredLatitudeIsRejectedBeforeMapsClampsIt() {
        val legacy = """{"challenges":[{"id":"bad","title":"Bad point","photo":"https://example.com/a.jpg","point":{"lat":120.0,"lng":-76.94},"difficulty":"EASY"}],"results":[]}"""
        context.getSharedPreferences("round", Context.MODE_PRIVATE).edit()
            .putString("state", legacy).commit()
        assertNull(LocalRoundStore(context).load())
    }

    @Test fun nativeLocationDistanceIsReasonableAcrossCampus() {
        val first = LatLng(38.9869, -76.9426)
        val second = LatLng(38.9879, -76.9426)
        val distance = Scoring.distance(first, second)
        assertTrue(distance in 110.0..112.0)
        assertTrue(Scoring.points(distance) in 1..4999)
    }

    @Test fun bundledGuessSoundLoadsAndPlaysThroughSoundPool() {
        val loaded = CountDownLatch(1)
        val pool = android.media.SoundPool.Builder().setMaxStreams(1).build()
        var streamId = 0
        try {
            pool.setOnLoadCompleteListener { sounds, sampleId, status ->
                if (status == 0) streamId = sounds.play(sampleId, 0.0f, 0.0f, 1, 0, 1.0f)
                loaded.countDown()
            }
            assertTrue(pool.load(targetContext, edu.umd.geoguessr.R.raw.guess_sound, 1) > 0)
            assertTrue(loaded.await(10, TimeUnit.SECONDS))
            assertTrue(streamId > 0)
        } finally {
            pool.release()
        }
    }

    @Test fun integerDifficultiesPreserveAllExistingStoredNames() {
        val names = arrayOf("EASY", "MEDIUM", "HARD")
        for (value in Difficulty.EASY..Difficulty.HARD) {
            assertEquals(names[value], Difficulty.getStoredName(value))
            assertEquals(value, Difficulty.fromStoredName(names[value]))
            LocalPreferences(context).setDifficulty(value)
            assertEquals(names[value], context.getSharedPreferences("preferences", Context.MODE_PRIVATE)
                .getString("difficulty", null))
            assertEquals(value, LocalPreferences(context).getDifficulty())
        }
        assertThrows(IllegalArgumentException::class.java) { Difficulty.fromStoredName("UNKNOWN") }
    }

    @Test fun invalidIntegerDifficultyDoesNotChangePlayerPreference() {
        val preferences = LocalPreferences(context)
        preferences.setDifficulty(Difficulty.MEDIUM)
        assertThrows(IllegalArgumentException::class.java) { preferences.setDifficulty(3) }
        assertEquals(Difficulty.MEDIUM, preferences.getDifficulty())
    }

    private fun temporaryFile(suffix: String): File {
        val file = File.createTempFile("migration-test-", suffix, targetContext.cacheDir)
        temporaryFiles.add(file)
        return file
    }
}
