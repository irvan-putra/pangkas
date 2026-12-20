package com.vanipy.pangkas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File

/** What the walk screen could show of a file, and why it could not when it could not. */
data class PreviewResult(val bitmap: Bitmap?, val note: String?)

/**
 * Builds the small picture the walk shows: the photo itself, or one frame of the video.
 *
 * Memory is the constraint on a phone that is short of space, so nothing full size is ever
 * decoded: the image is subsampled while decoding, the video frame is asked for at the size the
 * screen can use, and both are 16-bit colour. A preview that cannot be produced says why.
 */
class PreviewLoader(private val maxPixels: Int = MAX_PIXELS) {

    fun load(file: File, kind: FileKind): PreviewResult = try {
        when (kind) {
            FileKind.IMAGE -> photo(file)
            FileKind.VIDEO -> frame(file)
            else -> PreviewResult(null, null)
        }
    } catch (error: Exception) {
        PreviewResult(null, error.message ?: error.javaClass.simpleName)
    }

    private fun photo(file: File): PreviewResult {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return PreviewResult(null, "not an image this phone can decode")
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxPixels)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
            ?: return PreviewResult(null, "the image could not be decoded")
        return PreviewResult(bitmap, null)
    }

    private fun frame(file: File): PreviewResult {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val bitmap = if (width > 0 && height > 0) {
                val scale = maxPixels.toFloat() / maxOf(width, height).toFloat()
                val targetWidth = (width * scale).toInt().coerceAtLeast(1)
                val targetHeight = (height * scale).toInt().coerceAtLeast(1)
                retriever.getScaledFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetWidth, targetHeight)
            } else {
                retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            return if (bitmap == null) {
                PreviewResult(null, "this video gave no frame to show")
            } else {
                PreviewResult(bitmap, null)
            }
        } finally {
            retriever.release()
        }
    }

    companion object {
        /** About a phone screen wide: enough to see what it is, small enough to hold in memory. */
        const val MAX_PIXELS = 1080

        fun wantsPreview(kind: FileKind): Boolean = kind == FileKind.IMAGE || kind == FileKind.VIDEO

        /** Power-of-two subsampling, so a 50 MP photo never lands in memory at full size. */
        fun sampleSize(width: Int, height: Int, maxPixels: Int = MAX_PIXELS): Int {
            if (width <= 0 || height <= 0 || maxPixels <= 0) return 1
            var sample = 1
            while (width / sample > maxPixels || height / sample > maxPixels) sample *= 2
            return sample
        }
    }
}
