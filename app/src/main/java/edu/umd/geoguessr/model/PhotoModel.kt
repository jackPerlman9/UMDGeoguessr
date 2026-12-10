package edu.umd.geoguessr.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.util.concurrent.Executors

/** Image I/O belongs to the model, not the Activity controllers. */
class PhotoModel(context: Context) {
    private val applicationContext = context.applicationContext
    private val backgroundWorkers = Executors.newFixedThreadPool(2)
    private val mainThread = Handler(Looper.getMainLooper())

    /** Like ServerTask: do the slow work in the background, then update the UI. */
    fun load(source: String, done: (Bitmap?) -> Unit) {
        backgroundWorkers.execute {
            val bitmap = try {
                decode(readPhoto(source))
            } catch (error: Exception) {
                null
            }
            mainThread.post { done(bitmap) }
        }
    }

    private fun readPhoto(source: String): ByteArray {
        if (source.startsWith("https://")) {
            val connection = URL(source).openConnection()
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            return connection.getInputStream().use { readLimited(it, DOWNLOAD_LIMIT) }
        }
        val uri = Uri.parse(source)
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        return stream.use { readLimited(it, DOWNLOAD_LIMIT) }
    }

    fun importPhoto(uri: Uri, done: (ByteArray?, String?) -> Unit) {
        backgroundWorkers.execute {
            var jpeg: ByteArray? = null
            var errorMessage: String? = null
            try {
                jpeg = prepareJpeg(uri)
            } catch (error: Exception) {
                errorMessage = error.message ?: "Unable to open photo"
            }
            mainThread.post { done(jpeg, errorMessage) }
        }
    }

    private fun prepareJpeg(uri: Uri): ByteArray {
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        val originalBytes = stream.use { readLimited(it, IMPORT_LIMIT) }
        val decoded = decode(originalBytes) ?: error("This image could not be read")
        val bitmap = correctOrientation(decoded, originalBytes)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)
        bitmap.recycle()
        val jpeg = output.toByteArray()
        require(jpeg.size <= GameModel.MAX_PHOTO_BYTES) { "Please choose a smaller image" }
        return jpeg
    }

    private fun correctOrientation(bitmap: Bitmap, bytes: ByteArray): Bitmap {
        val orientation = try {
            ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )
        } catch (error: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                transform.setRotate(90f)
                transform.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                transform.setRotate(270f)
                transform.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(270f)
        }
        if (transform.isIdentity) return bitmap
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    fun preview(bytes: ByteArray): Bitmap? {
        return decode(bytes)
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val dimensions = BitmapFactory.Options()
        dimensions.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dimensions)
        val options = BitmapFactory.Options()
        options.inSampleSize = 1
        val largestSide = maxOf(dimensions.outWidth, dimensions.outHeight)
        while (largestSide / options.inSampleSize > 1600) options.inSampleSize *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun readLimited(stream: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(output.size() + count <= limit) { "Image is too large" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    companion object {
        private const val DOWNLOAD_LIMIT = 8 * 1024 * 1024
        private const val IMPORT_LIMIT = 20 * 1024 * 1024
    }
}
