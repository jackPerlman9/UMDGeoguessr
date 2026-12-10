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

/** Image I/O belongs to the model, not the Activity controllers. */
class PhotoModel(context: Context) {
    // Use the Application context so background work does not retain an Activity
    // that may be destroyed during rotation.
    private val applicationContext = context.applicationContext
    // Named Thread subclasses follow ServerTask. Handler returns their results
    // to the UI thread without keeping an Activity reference.
    private val mainThread = Handler(Looper.getMainLooper())

    /** Like ServerTask: do the slow work in the background, then update the UI. */
    fun load(source: String, done: PhotoLoadListener) {
        val task = PhotoLoadTask(source, done)
        task.start()
    }

    private inner class PhotoLoadTask(
        private val source: String,
        private val listener: PhotoLoadListener
    ) : Thread() {
        override fun run() {
            val bitmap = try {
                decode(readPhoto(source))
            } catch (error: Exception) {
                null
            }
            mainThread.post(PhotoResult(listener, bitmap))
        }
    }

    private class PhotoResult(
        private val listener: PhotoLoadListener,
        private val bitmap: Bitmap?
    ) : Runnable {
        override fun run() {
            listener.onResult(bitmap)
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
            return readAndClose(connection.getInputStream(), DOWNLOAD_LIMIT)
        }
        val uri = Uri.parse(source)
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        return readAndClose(stream, DOWNLOAD_LIMIT)
    }

    // Read and prepare a picked document off the UI thread. done receives either
    // JPEG bytes with no error, or null bytes with a readable error message.
    fun importPhoto(uri: Uri, done: PhotoImportListener) {
        val task = PhotoImportTask(uri, done)
        task.start()
    }

    private inner class PhotoImportTask(
        private val uri: Uri,
        private val listener: PhotoImportListener
    ) : Thread() {
        override fun run() {
            var jpeg: ByteArray? = null
            var errorMessage: String? = null
            try {
                jpeg = prepareJpeg(uri)
            } catch (error: Exception) {
                errorMessage = if (error.message == null) "Unable to open photo" else error.message
            }
            mainThread.post(ImportResult(listener, jpeg, errorMessage))
        }
    }

    private class ImportResult(
        private val listener: PhotoImportListener,
        private val bytes: ByteArray?,
        private val error: String?
    ) : Runnable {
        override fun run() {
            listener.onResult(bytes, error)
        }
    }

    // Bound the input size, downsample, correct camera orientation, and compress
    // to JPEG quality 85. The final file must also fit the 5 MiB upload limit.
    private fun prepareJpeg(uri: Uri): ByteArray {
        val stream = requireNotNull(applicationContext.contentResolver.openInputStream(uri))
        val originalBytes = readAndClose(stream, IMPORT_LIMIT)
        val decoded = decode(originalBytes)
        if (decoded == null) throw IllegalArgumentException("This image could not be read")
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
    // finally closes the stream on both successful reads and errors.
    private fun readAndClose(stream: InputStream, limit: Int): ByteArray {
        try {
            return readLimited(stream, limit)
        } finally {
            stream.close()
        }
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

    // Source images may be larger than uploads because import resizes/compresses
    // them. Downloading and picking therefore have separate byte limits.
    companion object {
        private const val DOWNLOAD_LIMIT = 8 * 1024 * 1024
        private const val IMPORT_LIMIT = 20 * 1024 * 1024
    }
}
