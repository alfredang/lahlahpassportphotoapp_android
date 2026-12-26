package com.tertiaryinfotech.passportphoto

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Colour filters. The matrices match the iOS app, so a photo looks the same on both. */
enum class PhotoFilter(val title: String, private val rows: List<FloatArray>?) {
    /** Red, green and blue rows: three channel weights and an offset (0 to 1). */
    ORIGINAL("Original", null),
    BRIGHT("Bright", scale(1.08f, 1.08f, 1.08f, 0.055f)),
    CONTRAST("Contrast", scale(1.18f, 1.18f, 1.18f, -0.09f)),
    VIVID("Vivid", saturation(1.3f)),
    WARM("Warm", scale(1.06f, 1f, 0.9f)),
    COOL("Cool", scale(0.92f, 1f, 1.07f)),
    MONO("B&W", saturation(0f));

    /** The 4 × 5 matrix Android expects, or null to keep the photo as it is. */
    fun matrix(): FloatArray? = rows?.let { r ->
        r.flatMap { listOf(it[0], it[1], it[2], 0f, it[3] * 255f) }.toFloatArray() + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    }
}

private fun scale(r: Float, g: Float, b: Float, offset: Float = 0f) =
    listOf(floatArrayOf(r, 0f, 0f, offset), floatArrayOf(0f, g, 0f, offset), floatArrayOf(0f, 0f, b, offset))

private fun saturation(s: Float): List<FloatArray> {
    val r = 0.213f * (1 - s)
    val g = 0.715f * (1 - s)
    val b = 0.072f * (1 - s)
    return listOf(floatArrayOf(r + s, g, b, 0f), floatArrayOf(r, g + s, b, 0f), floatArrayOf(r, g, b + s, 0f))
}

/** A crop area in the photo's pixels. */
data class Crop(val left: Double, val top: Double, val width: Double, val height: Double) {
    val right get() = left + width
    val bottom get() = top + height
    val centerX get() = left + width / 2
    val centerY get() = top + height / 2
}

/** What the user changed by hand, on top of the automatic crop. */
data class PhotoEdits(
    /** 1 is the automatic size. */
    val zoom: Double = 1.0,
    /** How far the photo is moved, as a fraction of the frame at zoom 1. */
    val offsetX: Double = 0.0,
    val offsetY: Double = 0.0,
    /** Clockwise degrees. */
    val straighten: Double = 0.0,
    val filter: PhotoFilter = PhotoFilter.ORIGINAL,
) {
    val changesCrop get() = zoom != 1.0 || offsetX != 0.0 || offsetY != 0.0 || straighten != 0.0

    fun withoutCrop() = PhotoEdits(filter = filter)

    fun zoomed(by: Double) = copy(zoom = (zoom * by).coerceIn(MIN_ZOOM, MAX_ZOOM))

    /** Moves the photo by a fraction of the frame. */
    fun moved(x: Double, y: Double) = copy(
        offsetX = (offsetX + x / zoom).coerceIn(-OFFSET_LIMIT, OFFSET_LIMIT),
        offsetY = (offsetY + y / zoom).coerceIn(-OFFSET_LIMIT, OFFSET_LIMIT),
    )

    /** The part of the photo inside the frame, before straightening, given the automatic crop. */
    fun cropFrom(base: Crop): Crop {
        if (!changesCrop) return base
        val angle = -straighten * PI / 180
        val dx = -offsetX * base.width
        val dy = -offsetY * base.height
        val x = base.centerX + dx * cos(angle) - dy * sin(angle)
        val y = base.centerY + dx * sin(angle) + dy * cos(angle)
        val w = base.width / zoom
        val h = base.height / zoom
        return Crop(x - w / 2, y - h / 2, w, h)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("zoom", zoom).put("offsetX", offsetX).put("offsetY", offsetY)
        .put("straighten", straighten).put("filter", filter.name)

    companion object {
        const val MIN_ZOOM = 0.5
        const val MAX_ZOOM = 3.0
        const val MAX_STRAIGHTEN = 15.0
        private const val OFFSET_LIMIT = 0.6

        fun fromJson(json: JSONObject) = PhotoEdits(
            zoom = json.optDouble("zoom", 1.0),
            offsetX = json.optDouble("offsetX", 0.0),
            offsetY = json.optDouble("offsetY", 0.0),
            straighten = json.optDouble("straighten", 0.0),
            filter = PhotoFilter.entries.firstOrNull { it.name == json.optString("filter") } ?: PhotoFilter.ORIGINAL,
        )
    }
}
