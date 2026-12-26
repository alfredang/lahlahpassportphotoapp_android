package com.tertiaryinfotech.passportphoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoEditsTest {
    private val base = Crop(0.0, 0.0, 400.0, 500.0)

    @Test fun noEditsKeepTheAutomaticCrop() = assertEquals(base, PhotoEdits().cropFrom(base))

    @Test fun zoomAndMove() {
        val crop = PhotoEdits(zoom = 2.0, offsetX = 0.1, offsetY = -0.1).cropFrom(base)
        assertEquals(200.0, crop.width, 0.001)
        // Moving the photo right shows more of its left side.
        assertEquals(160.0, crop.centerX, 0.001)
        assertEquals(300.0, crop.centerY, 0.001)
    }

    @Test fun zoomAndMoveStayInRange() {
        assertEquals(PhotoEdits.MAX_ZOOM, PhotoEdits().zoomed(99.0).zoom, 0.0)
        assertEquals(PhotoEdits.MIN_ZOOM, PhotoEdits().zoomed(0.01).zoom, 0.0)
        assertEquals(0.6, PhotoEdits().moved(9.0, 0.0).offsetX, 0.0)
    }

    @Test fun editsAndPhotosSurviveJson() {
        val edits = PhotoEdits(1.5, 0.1, -0.2, 7.0, PhotoFilter.WARM)
        assertEquals(edits, PhotoEdits.fromJson(edits.toJson()))
        val photo = SavedPhoto("id", 1, 2, "IN", true, edits)
        assertEquals(photo, SavedPhoto.fromJson(org.json.JSONObject(photo.toJson().toString())))
        assertEquals(PhotoSpec.INDIA, photo.spec)
    }

    @Test fun resettingTheCropKeepsTheFilter() =
        assertEquals(PhotoEdits(filter = PhotoFilter.MONO), PhotoEdits(2.0, 0.1, 0.1, 5.0, PhotoFilter.MONO).withoutCrop())

    @Test fun filterMatrices() {
        assertNull(PhotoFilter.ORIGINAL.matrix())
        PhotoFilter.entries.drop(1).forEach {
            val m = it.matrix()!!
            assertEquals(20, m.size)
            assertEquals(1f, m[18]) // alpha is untouched
        }
    }

    @Test fun unknownCountryFallsBackToTheDefault() = assertEquals(PhotoSpec.DEFAULT, PhotoSpec.byId("XX"))
}
