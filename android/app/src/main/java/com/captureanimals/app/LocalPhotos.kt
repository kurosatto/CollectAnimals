package com.captureanimals.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Badge photos saved on the phone, decoded off the main thread at about the size they're
 * shown, and kept for small sizes so scrolling My photos doesn't decode each one again.
 */
object LocalPhotos {
    private val thumbs = LruCache<String, Bitmap>(120)

    suspend fun load(path: String, maxSide: Int): Bitmap? {
        val key = "$maxSide $path"
        thumbs.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                    inSampleSize = Online.sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
                })
            }.getOrNull()
        }?.also { if (maxSide <= 512) thumbs.put(key, it) }
    }
}
