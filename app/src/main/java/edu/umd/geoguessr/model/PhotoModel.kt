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
import java.net.URL
import java.util.concurrent.Executors

/** All image reads, including ContentResolver and network I/O, live in the model. */
class PhotoModel(context: Context) {
    private val context = context.applicationContext
    private val worker = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    fun load(source: String, done: (Bitmap?) -> Unit) {
        worker.execute {
            val bitmap = runCatching {
                val bytes = if (source.startsWith("https://")) {
                    val c = URL(source).openConnection().apply { connectTimeout = 10000; readTimeout = 10000 }
                    c.getInputStream().use { it.readBytesLimited(8*1024*1024) }
                } else context.contentResolver.openInputStream(Uri.parse(source))!!.use { it.readBytesLimited(8*1024*1024) }
                decode(bytes)
            }.getOrNull()
            main.post { done(bitmap) }
        }
    }
    fun importPhoto(uri: Uri, done: (ByteArray?, String?) -> Unit) {
        worker.execute {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytesLimited(20*1024*1024) }
                val decoded = decode(bytes) ?: error("This image could not be read")
                val orientation=runCatching { ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                val transform=Matrix().apply {
                    when(orientation) {
                        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f,1f)
                        ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                        ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f,-1f)
                        ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f,1f) }
                        ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                        ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(270f); postScale(-1f,1f) }
                        ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
                    }
                }
                val bitmap=if(transform.isIdentity) decoded else Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,transform,true).also { if(it !== decoded) decoded.recycle() }
                ByteArrayOutputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG,85,out); bitmap.recycle(); out.toByteArray() }.also { require(it.size <= 5*1024*1024) { "Please choose a smaller image" } }
            }
            main.post { done(result.getOrNull(),result.exceptionOrNull()?.message) }
        }
    }
    fun preview(bytes: ByteArray) = decode(bytes)
    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        val options = BitmapFactory.Options().apply { inSampleSize=1; while (maxOf(bounds.outWidth,bounds.outHeight)/inSampleSize > 1600) inSampleSize *= 2 }
        return BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
    }
    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val bytes = ByteArrayOutputStream(); val buffer = ByteArray(8192)
        while (true) { val n=read(buffer); if(n<0) break; require(bytes.size()+n <= limit) { "Image is too large" }; bytes.write(buffer,0,n) }
        return bytes.toByteArray()
    }
}
