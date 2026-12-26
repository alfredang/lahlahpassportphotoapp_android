package com.tertiaryinfotech.passportphoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

/** A drawn portrait, so tests and store screenshots need no real person's photo. */
internal fun drawnPortrait(background: Int = Color.rgb(236, 236, 232)): Bitmap {
    val out = Bitmap.createBitmap(1500, 2000, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun oval(x: Float, y: Float, w: Float, h: Float, color: Int) { p.color = color; c.drawOval(RectF(x, y, x + w, y + h), p) }
    val hair = Color.rgb(51, 36, 26)
    c.drawColor(background)
    oval(250f, 1350f, 1000f, 1100f, Color.rgb(41, 56, 92))
    p.color = Color.rgb(217, 168, 138); c.drawRect(640f, 1150f, 860f, 1430f, p)
    oval(470f, 480f, 560f, 620f, hair)
    oval(500f, 590f, 500f, 680f, Color.rgb(242, 199, 166))
    for (x in listOf(600f, 800f)) {
        oval(x, 860f, 100f, 46f, Color.WHITE); oval(x + 30, 862f, 42f, 42f, hair)
        p.color = hair; c.drawRect(x - 5, 805f, x + 105, 823f, p)
    }
    oval(715f, 940f, 70f, 100f, Color.rgb(219, 168, 135))
    oval(670f, 1100f, 160f, 40f, Color.rgb(191, 92, 87))
    return out
}
