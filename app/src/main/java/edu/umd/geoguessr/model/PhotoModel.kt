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
    // Use the Application context so background work does not retain an Activity
    // that may be destroyed during rotation.
    private val applicationContext = context.applicationContext
    // Two worker threads handle slow image/network work. The main-thread Handler
    // returns results to controllers, where Android view updates are allowed.
    private val backgroundWorkers = Executors.newFixedThreadPool(2)
    private val mainThread = Handler(Looper.getMainLooper())

    /** Like ServerTask: do the slow work in the background, then update the UI. */
    fun load(source: String, done: (Bitmap?) -> Unit) {
        backgroundWorkers.execute {
            // An unreadable/download-failed image becomes null; the controller can show
            // an error state instead of receiving an uncaught background exception.
            val bitmap = try {
                decode(readPhoto(source))
            } catch (error: Exception) {
                null
            }
            mainThread.post { done(bitmap) }
        }
    }

    // A shared challenge photo uses HTTPS. A document chosen locally is opened
    // through ContentResolver using its Uri, not a guessed filesystem path.
    private fun readPhoto(source: String): ByteArray {
        if (source.startsWith("https://")) {
            val connection = URL(source).openConnection()
            // Bound connection and read waits. use closes the stream after reading,
            // including when a read fails.
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            return connection.getInputStream().use { readLimited(it, DOWNLOAD_LIMIT) }
        }
        val uri = Uri.parse(source)
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        return stream.use { readLimited(it, DOWNLOAD_LIMIT) }
    }

    // Read and prepare a picked document off the UI thread. done receives either
    // JPEG bytes with no error, or null bytes with a readable error message.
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

    // Bound the input size, downsample, correct camera orientation, and compress
    // to JPEG quality 85. The final file must also fit the 5 MiB upload limit.
    private fun prepareJpeg(uri: Uri): ByteArray {
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        val originalBytes = stream.use { readLimited(it, IMPORT_LIMIT) }
        val decoded = decode(originalBytes) ?: error("This image could not be read")
        val bitmap = correctOrientation(decoded, originalBytes)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)
        // The compressed bytes no longer need this temporary pixel buffer; release its memory.
        bitmap.recycle()
        val jpeg = output.toByteArray()
        require(jpeg.size <= GameModel.MAX_PHOTO_BYTES) { "Please choose a smaller image" }
        return jpeg
    }

    // Camera files may store rotation/mirroring in EXIF metadata instead of
    // rotating their pixels. Apply that transform before making the upload JPEG.
    private fun correctOrientation(bitmap: Bitmap, bytes: ByteArray): Bitmap {
        val orientation = try {
            ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )
        } catch (error: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        // A Matrix describes the required rotation or reflection, including
        // combined transforms for transpose/transverse camera orientations.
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
        // No transform is necessary for normally oriented images. Recycle the old
        // buffer only if createBitmap actually made a different bitmap.
        if (transform.isIdentity) return bitmap
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    // Decode prepared JPEG bytes for the submission preview without uploading them.
    fun preview(bytes: ByteArray): Bitmap? {
        return decode(bytes)
    }

    // First read dimensions without allocating the full image. Increase the
    // sample size by powers of two until the longest decoded side is roughly 1600 or less.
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

    // Read in small chunks and reject a file before buffering more than its limit.
    // This bounds byte-array input size; it is not a complete image-memory budget.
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

    // Source images may be larger than uploads because import resizes/compresses
    // them. Downloading and picking therefore have separate byte limits.
    companion object {
        private const val DOWNLOAD_LIMIT = 8 * 1024 * 1024
        private const val IMPORT_LIMIT = 20 * 1024 * 1024
    }
}
