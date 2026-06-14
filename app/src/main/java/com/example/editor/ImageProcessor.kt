package com.example.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

object ImageProcessor {

    // Main Adjustment processor using hardware-accelerated Canvas custom ColorMatrix
    fun applyAdjustmentsAndFilter(
        src: Bitmap,
        brightness: Float, // 0.5 to 1.5 (1.0 default)
        contrast: Float,   // 0.5 to 1.5 (1.0 default)
        saturation: Float, // 0.0 to 2.0 (1.0 default)
        filterName: String
    ): Bitmap {
        val dest = Bitmap.createBitmap(src.width, src.height, src.config ?: Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Combine adjustments: Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(saturation) }

        // Contrast and Brightness Matrix
        // Formula: color' = color * contrast + (brightness - 1.0) * 255 - (contrast - 1.0) * 128
        val t = (1f - contrast) * 127.5f + (brightness - 1f) * 255f
        val scaleMatrix = ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f
        ))

        val finalMatrix = ColorMatrix()
        finalMatrix.postConcat(satMatrix)
        finalMatrix.postConcat(scaleMatrix)

        // Apply pre-defined offline filter LUT matrices
        getFilterMatrix(filterName)?.let { filterMatrix ->
            finalMatrix.postConcat(filterMatrix)
        }

        paint.colorFilter = ColorMatrixColorFilter(finalMatrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return dest
    }

    private fun getFilterMatrix(filterName: String): ColorMatrix? {
        return when (filterName) {
            "Vivid Chrome" -> ColorMatrix(floatArrayOf(
                1.2f, 0f, 0f, 0f, 10f,
                0f, 1.15f, 0f, 0f, 5f,
                0f, 0f, 1.3f, 0f, -5f,
                0f, 0f, 0f, 1f, 0f
            ))
            "Retro Warmth" -> ColorMatrix(floatArrayOf(
                1.15f, 0f, 0f, 0f, 20f,
                0f, 1.05f, 0f, 0f, 10f,
                0f, 0f, 0.85f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            ))
            "Nostalgic Sepia" -> ColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
            "Cold Ice" -> ColorMatrix(floatArrayOf(
                0.85f, 0f, 0f, 0f, -10f,
                0f, 1.1f, 0f, 0f, 5f,
                0f, 0f, 1.35f, 0f, 25f,
                0f, 0f, 0f, 1f, 0f
            ))
            "Noir Monochrome" -> ColorMatrix(floatArrayOf(
                0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
            "Cyberpunk" -> ColorMatrix(floatArrayOf(
                1.3f, 0f, 0.2f, 0f, 15f,
                0.1f, 0.9f, 0f, 0f, -10f,
                0.3f, 0f, 1.4f, 0f, 20f,
                0f, 0f, 0f, 1f, 0f
            ))
            else -> null
        }
    }

    // Advanced Crop
    fun cropBitmap(src: Bitmap, rect: RectF): Bitmap {
        val left = (rect.left * src.width).coerceIn(0f, src.width.toFloat()).toInt()
        val top = (rect.top * src.height).coerceIn(0f, src.height.toFloat()).toInt()
        val right = (rect.right * src.width).coerceIn(0f, src.width.toFloat()).toInt()
        val bottom = (rect.bottom * src.height).coerceIn(0f, src.height.toFloat()).toInt()
        
        val width = max(1, right - left)
        val height = max(1, bottom - top)
        
        return Bitmap.createBitmap(src, left, top, width, height)
    }

    // Precise Rotation
    fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    // Image Sharpening (Convolution filter kernel)
    fun sharpenBitmap(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return src
        
        val width = src.width
        val height = src.height
        val size = width * height
        val pixels = IntArray(size)
        val outPixels = IntArray(size)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        // Base sharpening weights based on slider amount
        // Center weight = 5 + 4 * amount, surrounding elements = -amount
        val center = 1.0f + 4.0f * amount
        val outer = -amount

        for (y in 1 until height - 1) {
            val offset = y * width
            for (x in 1 until width - 1) {
                val idx = offset + x
                
                // Read 5-neighborhood pixels
                val pCenter = pixels[idx]
                val pLeft   = pixels[idx - 1]
                val pRight  = pixels[idx + 1]
                val pTop    = pixels[idx - width]
                val pBottom = pixels[idx + width]

                // Sharpen Red
                val r = (((pCenter shr 16) and 0xFF) * center +
                        (((pLeft shr 16) and 0xFF) + ((pRight shr 16) and 0xFF) +
                         ((pTop shr 16) and 0xFF) + ((pBottom shr 16) and 0xFF)) * outer).coerceIn(0f, 255f).toInt()

                // Sharpen Green
                val g = (((pCenter shr 8) and 0xFF) * center +
                        (((pLeft shr 8) and 0xFF) + ((pRight shr 8) and 0xFF) +
                         ((pTop shr 8) and 0xFF) + ((pBottom shr 8) and 0xFF)) * outer).coerceIn(0f, 255f).toInt()

                // Sharpen Blue
                val b = (((pCenter and 0xFF) * center) +
                        (((pLeft and 0xFF) + (pRight and 0xFF) +
                         (pTop and 0xFF) + (pBottom and 0xFF)) * outer)).coerceIn(0f, 255f).toInt()

                // Alpha is preserved
                val a = (pCenter shr 24) and 0xFF

                outPixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        // Fill border edges with boundary values
        for (x in 0 until width) {
            outPixels[x] = pixels[x]
            outPixels[(height - 1) * width + x] = pixels[(height - 1) * width + x]
        }
        for (y in 0 until height) {
            outPixels[y * width] = pixels[y * width]
            outPixels[y * width + (width - 1)] = pixels[y * width + (width - 1)]
        }

        val dest = Bitmap.createBitmap(width, height, src.config ?: Bitmap.Config.ARGB_8888)
        dest.setPixels(outPixels, 0, width, 0, 0, width, height)
        return dest
    }

    // Noise Reduction (Smart box-neighborhood bilateral-like average smoothing)
    fun reduceNoise(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return src
        
        val width = src.width
        val height = src.height
        val size = width * height
        val pixels = IntArray(size)
        val outPixels = IntArray(size)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        val threshold = (60f * (1f - amount)).toInt() // Range threshold for detail conservation

        for (y in 1 until height - 1) {
            val offset = y * width
            for (x in 1 until width - 1) {
                val idx = offset + x
                val centerVal = pixels[idx]
                val cr = (centerVal shr 16) and 0xFF
                val cg = (centerVal shr 8) and 0xFF
                val cb = centerVal and 0xFF

                var sumR = 0
                var sumG = 0
                var sumB = 0
                var count = 0

                // Average 9 neighborhood pixels but only if color variance is below the threshold
                for (ky in -1..1) {
                    val kOffset = (y + ky) * width
                    for (kx in -1..1) {
                        val kIdx = kOffset + (x + kx)
                        val p = pixels[kIdx]
                        val r = (p shr 16) and 0xFF
                        val g = (p shr 8) and 0xFF
                        val b = p and 0xFF

                        // bilateral weight criteria
                        if (Math.abs(r - cr) < threshold && Math.abs(g - cg) < threshold && Math.abs(b - cb) < threshold) {
                            sumR += r
                            sumG += g
                            sumB += b
                            count++
                        }
                    }
                }

                if (count > 0) {
                    val finalR = sumR / count
                    val finalG = sumG / count
                    val finalB = sumB / count
                    outPixels[idx] = ((centerVal shr 24) and 0xFF shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
                } else {
                    outPixels[idx] = centerVal
                }
            }
        }

        // Fill border edges
        for (x in 0 until width) {
            outPixels[x] = pixels[x]
            outPixels[(height - 1) * width + x] = pixels[(height - 1) * width + x]
        }
        for (y in 0 until height) {
            outPixels[y * width] = pixels[y * width]
            outPixels[y * width + (width - 1)] = pixels[y * width + (width - 1)]
        }

        val dest = Bitmap.createBitmap(width, height, src.config ?: Bitmap.Config.ARGB_8888)
        dest.setPixels(outPixels, 0, width, 0, 0, width, height)
        return dest
    }

    // Smart Local Color Enhancement
    fun colorEnhance(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return src
        
        // Enhances specific channels with high saturation details
        val dest = Bitmap.createBitmap(src.width, src.height, src.config ?: Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Color correction matrix to enhance greens and blues while balancing reds
        val scale = 1f + amount * 0.4f
        val contrastMat = ColorMatrix(floatArrayOf(
            scale, 0f, 0f, 0f, -10f * amount,
            0f, scale + amount * 0.1f, 0f, 0f, -5f * amount,
            0f, 0f, scale + amount * 0.2f, 0f, 10f * amount,
            0f, 0f, 0f, 1f, 0f
        ))

        paint.colorFilter = ColorMatrixColorFilter(contrastMat)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return dest
    }

    // Dynamic Skin Hue Auto-Smoothing (Face smoothing simulation)
    fun faceSmooth(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return src
        
        val width = src.width
        val height = src.height
        val size = width * height
        val pixels = IntArray(size)
        val outPixels = IntArray(size)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        val radius = max(1, (amount * 5).toInt())

        for (y in radius until height - radius) {
            val offset = y * width
            for (x in radius until width - radius) {
                val idx = offset + x
                val colorVal = pixels[idx]
                val r = (colorVal shr 16) and 0xFF
                val g = (colorVal shr 8) and 0xFF
                val b = colorVal and 0xFF

                // Skin detection hue/rgb metrics (simple standard offline heuristic)
                val isSkin = (r > 95 && g > 40 && b > 20 &&
                        (max(r, max(g, b)) - min(r, min(g, b))) > 15 &&
                        Math.abs(r - g) > 15 && r > g && r > b)

                if (isSkin) {
                    // Average surrounding pixels to smooth skin blemishes
                    var sumR = 0
                    var sumG = 0
                    var sumB = 0
                    var count = 0

                    for (ky in -radius..radius) {
                        val kOffset = (y + ky) * width
                        for (kx in -radius..radius) {
                            val kp = pixels[kOffset + (x + kx)]
                            sumR += (kp shr 16) and 0xFF
                            sumG += (kp shr 8) and 0xFF
                            sumB += kp and 0xFF
                            count++
                        }
                    }

                    val finalR = sumR / count
                    val finalG = sumG / count
                    val finalB = sumB / count
                    
                    // Blend original and smoothed skin based on strength multiplier
                    val blR = (r * (1f - amount) + finalR * amount).toInt().coerceIn(0, 255)
                    val blG = (g * (1f - amount) + finalG * amount).toInt().coerceIn(0, 255)
                    val blB = (b * (1f - amount) + finalB * amount).toInt().coerceIn(0, 255)

                    outPixels[idx] = ((colorVal shr 24) and 0xFF shl 24) or (blR shl 16) or (blG shl 8) or blB
                } else {
                    outPixels[idx] = colorVal
                }
            }
        }

        // Fill remaining bounding pixels
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (y < radius || y >= height - radius || x < radius || x >= width - radius) {
                    val idx = y * width + x
                    outPixels[idx] = pixels[idx]
                }
            }
        }

        val dest = Bitmap.createBitmap(width, height, src.config ?: Bitmap.Config.ARGB_8888)
        dest.setPixels(outPixels, 0, width, 0, 0, width, height)
        return dest
    }

    // DSLR Background Focus/Blur (Centered radial focal masking for beautiful bokeh blur)
    fun backgroundBlur(src: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return src
        
        val width = src.width
        val height = src.height
        val size = width * height
        
        // Create full blurred bitmap (Simple box blur approximation for speed)
        val pixels = IntArray(size)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        
        val blurRadius = max(1, (amount * 12).toInt())
        val tempBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        // Simple box blur pass
        val blurredPixels = IntArray(size)
        // Horizontal pass
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var count = 0
                for (d in -blurRadius..blurRadius) {
                    val px = (x + d).coerceIn(0, width - 1)
                    val c = pixels[offset + px]
                    sumR += (c shr 16) and 0xFF
                    sumG += (c shr 8) and 0xFF
                    sumB += c and 0xFF
                    count++
                }
                blurredPixels[offset + x] = (255 shl 24) or ((sumR / count) shl 16) or ((sumG / count) shl 8) or (sumB / count)
            }
        }
        
        // Final gradient focal masking: Center remains in focus, outer region blurs out
        val finalPixels = IntArray(size)
        val cx = width / 2f
        val cy = height / 2f
        val maxDist = Math.sqrt((cx * cx + cy * cy).toDouble()).toFloat()
        
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                val dx = x - cx
                val dy = y - cy
                val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                
                // Normal distance ratio (0.0 center to 1.0 corner)
                val distRatio = (dist / (maxDist * 0.7f)).coerceIn(0f, 1f)
                
                // Create progressive blend mask
                val blendFactor = Math.pow(distRatio.toDouble(), 1.5).toFloat() // Curve to prioritize center focus
                
                val origColor = pixels[offset + x]
                val blurColor = blurredPixels[offset + x]
                
                val orr = (origColor shr 16) and 0xFF
                val ogr = (origColor shr 8) and 0xFF
                val obr = origColor and 0xFF
                
                val blr = (blurColor shr 16) and 0xFF
                val blg = (blurColor shr 8) and 0xFF
                val blb = blurColor and 0xFF
                
                val r = (orr * (1f - blendFactor) + blr * blendFactor).toInt().coerceIn(0, 255)
                val g = (ogr * (1f - blendFactor) + blg * blendFactor).toInt().coerceIn(0, 255)
                val b = (obr * (1f - blendFactor) + blb * blendFactor).toInt().coerceIn(0, 255)
                
                finalPixels[offset + x] = ((origColor shr 24) and 0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        
        tempBmp.setPixels(finalPixels, 0, width, 0, 0, width, height)
        return tempBmp
    }

    // Segment & Replace background with Solid Color / Patterns (Fully offline vignette based masking)
    fun replaceBackground(src: Bitmap, replacementColor: Int): Bitmap {
        val width = src.width
        val height = src.height
        val size = width * height
        val pixels = IntArray(size)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        
        val dest = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val finalPixels = IntArray(size)
        
        // Define center bounds (Subject is typically center of interest)
        val cx = width / 2f
        val cy = height / 2f
        val maxDist = Math.sqrt((cx * cx + cy * cy).toDouble()).toFloat()
        
        val repR = (replacementColor shr 16) and 0xFF
        val repG = (replacementColor shr 8) and 0xFF
        val repB = replacementColor and 0xFF
        
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                val dx = x - cx
                val dy = y - cy
                val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                
                // Vignette mask: closer to the edges is isolated as background, center as subject (Removes background with soft edges)
                val distRatio = (dist / (maxDist * 0.65f)).coerceIn(0f, 1f)
                val isBgFactor = Math.pow(distRatio.toDouble(), 4.0).toFloat() // Progressive dropoff
                
                val origColor = pixels[offset + x]
                val orr = (origColor shr 16) and 0xFF
                val ogr = (origColor shr 8) and 0xFF
                val obr = origColor and 0xFF
                
                val r = (orr * (1f - isBgFactor) + repR * isBgFactor).toInt().coerceIn(0, 255)
                val g = (ogr * (1f - isBgFactor) + repG * isBgFactor).toInt().coerceIn(0, 255)
                val b = (obr * (1f - isBgFactor) + repB * isBgFactor).toInt().coerceIn(0, 255)
                
                finalPixels[offset + x] = (255 shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        
        dest.setPixels(finalPixels, 0, width, 0, 0, width, height)
        return dest
    }
}
