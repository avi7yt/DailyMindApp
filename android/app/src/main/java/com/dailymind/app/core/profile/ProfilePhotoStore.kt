package com.dailymind.app.core.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Keeps the profile photo as a small JPEG in app storage. A picked content:// URI only stays
 * readable while the picker grant lasts, so the image is copied (downscaled, orientation applied).
 */
@Singleton
class ProfilePhotoStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dir get() = File(context.filesDir, "profile").apply { mkdirs() }

    /** Copies [source] into app storage and returns the new file path. */
    suspend fun importPhoto(source: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = decodeScaled(source)
        // Unique name per save so anything caching by path picks up the new picture.
        val target = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bitmap.recycle()
        deleteAllExcept(target)
        target.absolutePath
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun deleteAllExcept(keep: File) {
        dir.listFiles()?.filter { it != keep }?.forEach { it.delete() }
    }

    private fun decodeScaled(source: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies EXIF rotation for us.
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_EDGE_PX) {
                    val scale = MAX_EDGE_PX.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(source).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE_PX) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(source).use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Unsupported image")
    }

    private companion object {
        const val MAX_EDGE_PX = 512
    }
}
