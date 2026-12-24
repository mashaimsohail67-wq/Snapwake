package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

data class ImageSignature(
    val colorHistogram: FloatArray, // 48 bins: H(16) + S(16) + V(16)
    val rgbGrid: FloatArray,        // 16x16 = 256 normalized luminance values
    val dHash: Long,                // 64-bit difference hash
    val avgBrightness: Float,       // 0..1
    val luminanceStdDev: Float,     // 0..1 (detects covered lens / blank wall)
) {
    fun encode(): String {
        val histStr = colorHistogram.joinToString(",") { "%.4f".format(it) }
        val gridStr = rgbGrid.joinToString(",") { "%.4f".format(it) }
        return "$histStr|$gridStr|$dHash|$avgBrightness|$luminanceStdDev"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageSignature) return false
        return dHash == other.dHash &&
            colorHistogram.contentEquals(other.colorHistogram) &&
            rgbGrid.contentEquals(other.rgbGrid)
    }

    override fun hashCode(): Int {
        var result = colorHistogram.contentHashCode()
        result = 31 * result + rgbGrid.contentHashCode()
        result = 31 * result + dHash.hashCode()
        return result
    }

    companion object {
        fun decode(raw: String): ImageSignature? = runCatching {
            val parts = raw.split("|")
            if (parts.size != 5) return null
            val hist = parts[0].split(",").map { it.toFloat() }.toFloatArray()
            val grid = parts[1].split(",").map { it.toFloat() }.toFloatArray()
            val hash = parts[2].toLong()
            val bright = parts[3].toFloat()
            val std = parts[4].toFloat()
            if (hist.size != 48 || grid.size != 256) return null
            ImageSignature(hist, grid, hash, bright, std)
        }.getOrNull()
    }
}

data class VerificationResult(
    val passed: Boolean,
    val overallScore: Float,       // 0..1
    val colorScore: Float,         // 0..1
    val structureScore: Float,     // 0..1
    val hashScore: Float,          // 0..1
    val brightnessOk: Boolean,
    val isLensCovered: Boolean,
    val capturedAtMillis: Long,
    val reason: String,
)

object ImageSimilarityAnalyzer {

    private const val MIN_BRIGHTNESS = 0.045f
    private const val MIN_CONTRAST = 0.025f

    fun extractSignatureFromFile(file: File): ImageSignature? {
        val bitmap = decodeOrientedScaled(file, maxDim = 256) ?: return null
        return try {
            extractSignature(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    fun extractSignature(source: Bitmap): ImageSignature {
        // 1. HSV 48-bin histogram (16 hue, 16 sat, 16 value)
        val histSample = Bitmap.createScaledBitmap(source, 64, 64, true)
        val hist = FloatArray(48)
        val hsv = FloatArray(3)
        val totalPixels = 64 * 64
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val pixel = histSample.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                val hBin = ((hsv[0] / 360f) * 16f).toInt().coerceIn(0, 15)
                val sBin = (hsv[1] * 16f).toInt().coerceIn(0, 15)
                val vBin = (hsv[2] * 16f).toInt().coerceIn(0, 15)
                hist[hBin] += 1f
                hist[16 + sBin] += 1f
                hist[32 + vBin] += 1f
            }
        }
        histSample.recycle()
        for (i in 0 until 48) {
            hist[i] /= totalPixels.toFloat()
        }

        // 2. 16x16 grayscale luminance grid + brightness & contrast stats
        val gridBmp = Bitmap.createScaledBitmap(source, 16, 16, true)
        val grid = FloatArray(256)
        var sum = 0f
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val p = gridBmp.getPixel(x, y)
                val lum = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f
                grid[y * 16 + x] = lum
                sum += lum
            }
        }
        gridBmp.recycle()
        val avg = sum / 256f
        var variance = 0f
        for (v in grid) {
            val d = v - avg
            variance += d * d
        }
        val stdDev = sqrt(variance / 256f)

        // 3. 64-bit dHash (9x8 grayscale comparison)
        val hashBmp = Bitmap.createScaledBitmap(source, 9, 8, true)
        var dHash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = luminance(hashBmp.getPixel(x, y))
                val right = luminance(hashBmp.getPixel(x + 1, y))
                if (left > right) {
                    dHash = dHash or (1L shl bit)
                }
                bit++
            }
        }
        hashBmp.recycle()

        return ImageSignature(
            colorHistogram = hist,
            rgbGrid = grid,
            dHash = dHash,
            avgBrightness = avg,
            luminanceStdDev = stdDev,
        )
    }

    fun compare(
        reference: ImageSignature,
        live: ImageSignature,
        threshold: Float,
        capturedAtMillis: Long = System.currentTimeMillis(),
    ): VerificationResult {
        val isCovered = live.avgBrightness < MIN_BRIGHTNESS || live.luminanceStdDev < MIN_CONTRAST
        val brightnessOk = !isCovered

        // Color histogram intersection across H, S, V (each segment sums to 1.0)
        var hInt = 0f
        var sInt = 0f
        var vInt = 0f
        for (i in 0 until 16) {
            hInt += min(reference.colorHistogram[i], live.colorHistogram[i])
            sInt += min(reference.colorHistogram[16 + i], live.colorHistogram[16 + i])
            vInt += min(reference.colorHistogram[32 + i], live.colorHistogram[32 + i])
        }
        val colorScore = (hInt * 0.45f + sInt * 0.30f + vInt * 0.25f).coerceIn(0f, 1f)

        // Mean-centered cosine similarity (Pearson correlation) on 16x16 grid
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in 0 until 256) {
            val a = reference.rgbGrid[i] - reference.avgBrightness
            val b = live.rgbGrid[i] - live.avgBrightness
            dot += a * b
            normA += a * a
            normB += b * b
        }
        val rawCorr = if (normA > 1e-6f && normB > 1e-6f) {
            dot / (sqrt(normA) * sqrt(normB))
        } else {
            0f
        }
        val structureScore = ((rawCorr + 1f) / 2f).coerceIn(0f, 1f)

        // dHash Hamming similarity
        val hamming = java.lang.Long.bitCount(reference.dHash xor live.dHash)
        val hashScore = (1f - (hamming / 64f)).coerceIn(0f, 1f)

        // Anti-cheat penalty if lens appears covered or pitch black
        val brightnessPenalty = abs(reference.avgBrightness - live.avgBrightness) * 0.1f
        val combined = (
            colorScore * 0.44f +
                structureScore * 0.34f +
                hashScore * 0.22f -
                brightnessPenalty
            ).coerceIn(0f, 1f)

        val passed = brightnessOk && combined >= threshold
        val reason = when {
            isCovered -> "Lens looks covered or too dark. Turn on a light and try again."
            passed -> "Target verified (${(combined * 100).toInt()}% match)."
            colorScore < 0.45f -> "Color palette doesn't match the target (${(combined * 100).toInt()}%)."
            structureScore < 0.50f -> "Angle or framing differs too much (${(combined * 100).toInt()}%)."
            else -> "Match ${(combined * 100).toInt()}% is below ${(threshold * 100).toInt()}% target."
        }

        return VerificationResult(
            passed = passed,
            overallScore = combined,
            colorScore = colorScore,
            structureScore = structureScore,
            hashScore = hashScore,
            brightnessOk = brightnessOk,
            isLensCovered = isCovered,
            capturedAtMillis = capturedAtMillis,
            reason = reason,
        )
    }

    private fun luminance(pixel: Int): Float =
        0.299f * Color.red(pixel) + 0.587f * Color.green(pixel) + 0.114f * Color.blue(pixel)

    private fun decodeOrientedScaled(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null

        val rotation = runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (rotation == 0f) return decoded
        val matrix = Matrix().apply { postRotate(rotation) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated != decoded) decoded.recycle()
        return rotated
    }
}
