package com.tertiaryinfotech.passportphoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ProcessingException(message: String) : Exception(message)

/** A photo ready to crop: the source, the image to draw and the face found in it. */
class PreparedPhoto(
    val source: Bitmap,
    /** The source itself, or the person on a transparent background. */
    val image: Bitmap,
    val face: FaceInfo,
    val replacedBackground: Boolean,
)

/**
 * Turns an arbitrary selfie into a compliant passport photo:
 * 1. Isolates the person with an ML Kit selfie-segmentation mask (removes background + distractors).
 * 2. Crops & scales around the detected face to the chosen spec at 300 DPI, with the user's edits.
 * 3. Places the person on a pure white background.
 *
 * With replaceBackground off, step 1 is skipped and the original pixels are kept
 * (for photos already taken against a plain white wall, and for countries such as the US,
 * UK and Singapore that do not accept digitally altered photos).
 *
 * Every result carries a photo check (pose, expression, framing, lighting, background).
 *
 * Everything runs on-device; nothing is uploaded.
 */
class PassportPhotoProcessor {

    /** The slow part: finds the face and, if asked, cuts the person out. Reused while the user edits. */
    suspend fun prepare(source: Bitmap, replaceBackground: Boolean): PreparedPhoto = withContext(Dispatchers.Default) {
        val input = limited(source)
        val face = detectFace(input)
        PreparedPhoto(input, if (replaceBackground) cutOutPerson(input) else input, face, replaceBackground)
    }

    /** The finished photo with its checks. */
    suspend fun finish(
        prepared: PreparedPhoto,
        spec: PhotoSpec,
        edits: PhotoEdits = PhotoEdits(),
    ): ProcessedPhoto = withContext(Dispatchers.Default) {
        val photo = render(prepared, spec, edits)
        val (ideal, placed) = automaticCrop(prepared, spec)
        ProcessedPhoto(
            photo,
            PhotoChecker.checks(
                prepared.face, prepared.source, photo, spec, prepared.replacedBackground,
                ideal, edits.cropFrom(placed), edits,
            ),
        )
    }

    /** Segments the person: the photo with a transparent background. */
    private suspend fun cutOutPerson(bitmap: Bitmap): Bitmap {
        val segmenter = Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
        )
        val mask = try {
            segmenter.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: Exception) {
            throw ProcessingException("We couldn't separate you from the background. Try better lighting.")
        } finally {
            segmenter.close()
        }

        val w = bitmap.width
        val h = bitmap.height
        val maskBuffer = mask.buffer
        maskBuffer.rewind()

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // The mask is returned at the input image size in SINGLE_IMAGE_MODE.
        var foregroundConfidenceTotal = 0.0
        for (i in pixels.indices) {
            val confidence = maskBuffer.float
            foregroundConfidenceTotal += confidence
            val alpha = (confidence * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = (pixels[i] and 0x00FFFFFF) or (alpha shl 24)
        }

        // If almost nothing was classified as a person, treat it as "no person detected".
        if (foregroundConfidenceTotal / pixels.size < 0.01) {
            throw ProcessingException("No person was found in the photo. Make sure your face is clearly visible.")
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /** Finds the largest face with its pose, eye line and expression. */
    private suspend fun detectFace(bitmap: Bitmap): FaceInfo {
        val detector = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .build()
        )
        val faces = try {
            detector.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: Exception) {
            emptyList()
        } finally {
            detector.close()
        }
        val face = faces.maxByOrNull { it.boundingBox.width().toLong() * it.boundingBox.height() }
            ?: return FaceInfo(faceCount = 0)
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val eyesOpen = listOfNotNull(face.leftEyeOpenProbability, face.rightEyeOpenProbability)
        return FaceInfo(
            faceCount = faces.size,
            faceRect = RectF(face.boundingBox),
            eyeY = if (leftEye != null && rightEye != null) (leftEye.y + rightEye.y) / 2.0 else null,
            rollDegrees = face.headEulerAngleZ.toDouble(),
            yawDegrees = face.headEulerAngleY.toDouble(),
            pitchDegrees = face.headEulerAngleX.toDouble(),
            eyesOpen = if (eyesOpen.size == 2) eyesOpen.min() else null,
            smiling = face.smilingProbability,
        )
    }

    companion object {
        /** Keeps segmentation + pixel blending fast and memory-safe on large camera images. */
        private const val MAX_DIMENSION = 2400

        fun limited(bitmap: Bitmap): Bitmap {
            val largest = max(bitmap.width, bitmap.height)
            if (largest <= MAX_DIMENSION) return bitmap
            val scale = MAX_DIMENSION.toFloat() / largest
            val w = min((bitmap.width * scale).roundToInt(), MAX_DIMENSION)
            val h = min((bitmap.height * scale).roundToInt(), MAX_DIMENSION)
            return Bitmap.createScaledBitmap(bitmap, w, h, true)
        }

        /**
         * The crop that meets the country's head size and eye line, and the one used, which is shifted
         * to stay inside the photo when the original background is kept.
         */
        fun automaticCrop(prepared: PreparedPhoto, spec: PhotoSpec): Pair<Crop, Crop> {
            val ideal = faceAwareCrop(prepared.face, prepared.source, spec)
            return ideal to if (prepared.replacedBackground) ideal
            else clampedInside(ideal, prepared.source.width, prepared.source.height)
        }

        fun render(prepared: PreparedPhoto, spec: PhotoSpec, edits: PhotoEdits): Bitmap {
            val out = Bitmap.createBitmap(spec.pixelWidth, spec.pixelHeight, Bitmap.Config.ARGB_8888)
            draw(Canvas(out), out.width.toFloat(), out.height.toFloat(), prepared, spec, edits)
            return out
        }

        /**
         * Draws the photo on white in a [width] × [height] frame: automatic crop, then the user's zoom,
         * position and straightening, with the filter. The white stays white.
         */
        fun draw(
            canvas: Canvas, width: Float, height: Float,
            prepared: PreparedPhoto, spec: PhotoSpec, edits: PhotoEdits,
        ) {
            val crop = automaticCrop(prepared, spec).second
            val scale = (height / crop.height).toFloat()
            val zoom = edits.zoom.toFloat()
            canvas.save()
            canvas.clipRect(0f, 0f, width, height)
            canvas.drawColor(Color.WHITE)
            canvas.translate(
                width / 2 + edits.offsetX.toFloat() * width * zoom,
                height / 2 + edits.offsetY.toFloat() * height * zoom,
            )
            canvas.rotate(edits.straighten.toFloat())
            canvas.scale(zoom, zoom)
            val left = (-crop.centerX * scale).toFloat()
            val top = (-crop.centerY * scale).toFloat()
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            paint.colorFilter = edits.filter.matrix()?.let { ColorMatrixColorFilter(it) }
            val image = prepared.image
            canvas.drawBitmap(image, null, RectF(left, top, left + image.width * scale, top + image.height * scale), paint)
            canvas.restore()
        }

        /**
         * Shifts the crop so it stays inside the photo (no white bars over the original background).
         * A crop larger than the photo is left as is.
         */
        private fun clampedInside(crop: Crop, width: Int, height: Int) = crop.copy(
            left = if (crop.width <= width) crop.left.coerceIn(0.0, width - crop.width) else crop.left,
            top = if (crop.height <= height) crop.top.coerceIn(0.0, height - crop.height) else crop.top,
        )

        /** Computes the crop rectangle in top-left pixel coordinates from face geometry. */
        private fun faceAwareCrop(face: FaceInfo, bitmap: Bitmap, spec: PhotoSpec): Crop {
            val bb = face.faceRect ?: return centeredCrop(bitmap.width, bitmap.height, spec)

            // ML Kit's box covers roughly forehead → below chin; extend to approximate crown → chin.
            val headHeight = bb.height() * 1.35
            val cropHeight = headHeight / spec.headHeightFraction
            val cropWidth = cropHeight * spec.aspectRatio

            // Prefer real eye landmarks for the eye line; fall back to a fraction of the face box.
            val eyeY = face.eyeY ?: (bb.top + bb.height() * 0.42)
            return Crop(
                bb.centerX() - cropWidth / 2, eyeY - cropHeight * (1 - spec.eyeLineFromBottom), cropWidth, cropHeight,
            )
        }

        /** Fallback: centered crop to the spec aspect ratio. */
        private fun centeredCrop(width: Int, height: Int, spec: PhotoSpec): Crop {
            var cropW = width.toDouble()
            var cropH = cropW / spec.aspectRatio
            if (cropH > height) {
                cropH = height.toDouble()
                cropW = cropH * spec.aspectRatio
            }
            return Crop((width - cropW) / 2, (height - cropH) / 2, cropW, cropH)
        }
    }
}
