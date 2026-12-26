package com.dailymind.app.core.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.dailymind.app.core.network.AssistantImageDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** A photo ready to send: an upright JPEG small enough for the assistant request. */
class EncodedPhoto(val jpeg: ByteArray) {
    fun toDto(): AssistantImageDto = AssistantImageDto(
        mimeType = "image/jpeg",
        data = Base64.getEncoder().encodeToString(jpeg)
    )
}

/** Width and height scaled so the longer side is at most [maxEdge]. Never enlarges; each side stays at least 1. */
fun scaledSize(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
    val longest = max(width, height)
    if (longest <= maxEdge) return width to height
    val scale = maxEdge.toDouble() / longest
    return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
}

/** Power-of-two decode step that keeps the decoded long edge between [maxEdge] and twice it. */
fun sampleSizeFor(longest: Int, maxEdge: Int): Int {
    var sample = 1
    while (longest / (sample * 2) >= maxEdge) sample *= 2
    return sample
}

/** The camera's capture if it was saved and has content; otherwise it's deleted and null. */
fun keptCapture(path: String?, saved: Boolean): File? {
    val file = path?.let(::File) ?: return null
    if (saved && file.isFile && file.length() > 0) return file
    file.delete()
    return null
}

/** What a photo turn looks like in the text history sent with follow-up questions. The image itself is never re-sent. */
fun photoTurnText(text: String): String = if (text.isBlank()) "[Photo]" else "[Photo] ${text.trim()}"

/** Turns a picked or captured photo into an upright JPEG, long edge 1600px (1200px if still over 1.5 MB). */
@Singleton
class PhotoEncoder @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun encode(uri: Uri): EncodedPhoto = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // With inJustDecodeBounds the decoder returns null by design; only the sizes in `bounds` matter.
        val stream = resolver.openInputStream(uri) ?: throw IOException("Can't open photo")
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image")

        // Decode at no more than twice the target size so large camera photos don't fill memory.
        val sample = sampleSizeFor(max(bounds.outWidth, bounds.outHeight), MAX_EDGE)
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IOException("Can't decode photo")

        val upright = rotateUpright(decoded, orientationOf(uri))
        var jpeg = compress(upright, MAX_EDGE)
        if (jpeg.size > MAX_BYTES) jpeg = compress(upright, SMALL_EDGE)
        upright.recycle()
        EncodedPhoto(jpeg)
    }

    private fun orientationOf(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

    private fun rotateUpright(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun compress(bitmap: Bitmap, maxEdge: Int): ByteArray {
        val (w, h) = scaledSize(bitmap.width, bitmap.height, maxEdge)
        val scaled = if (w == bitmap.width && h == bitmap.height) bitmap else bitmap.scale(w, h)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        if (scaled !== bitmap) scaled.recycle()
        return out.toByteArray()
    }

    private companion object {
        const val MAX_EDGE = 1600
        const val SMALL_EDGE = 1200
        const val MAX_BYTES = 1_500_000
        const val QUALITY = 80
    }
}
