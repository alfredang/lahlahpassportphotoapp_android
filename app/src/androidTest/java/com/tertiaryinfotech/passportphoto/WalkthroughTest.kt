package com.tertiaryinfotech.passportphoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Walks through every tab with a drawn portrait and keeps a screenshot of each screen. */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private val model get() = ViewModelProvider(ui.activity)[AppModel::class.java]

    @Before fun reset() {
        ui.runOnUiThread {
            model.deleteAll()
            model.createSession.clear()
            model.setDefaultCountry(PhotoSpec.SINGAPORE)
            model.settings.appearance = Appearance.LIGHT
            model.settings.keepPhotos = true
        }
    }

    private fun shot(name: String) {
        ui.waitForIdle()
        Thread.sleep(500)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(ui.activity.getExternalFilesDir(null), "$name.png").outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun start(spec: PhotoSpec = PhotoSpec.SINGAPORE, background: Int = Color.rgb(236, 236, 232)) {
        ui.runOnUiThread {
            model.createSession.choose(spec)
            model.createSession.start(drawnPortrait(background))
        }
        settle(model.createSession)
    }

    private fun settle(session: PhotoSession) {
        ui.waitUntil(60_000) { !session.isProcessing }
        assertEquals(null, session.errorMessage)
    }

    private fun text(label: String) = ui.onNodeWithText(label)

    @Test fun createEditReopenAndDelete() {
        shot("home")
        start()
        shot("result")
        assertEquals(1, model.library.photos.size)

        text("Crop, Filters & Background").performScrollTo().performClick()
        shot("crop")
        ui.onNodeWithContentDescription("Zoom").performSemanticsAction(SemanticsActions.SetProgress) { it(1.4f) }
        ui.onNodeWithContentDescription("Photo preview").performTouchInput { swipeUp(centerY + 100, centerY) }
        shot("crop-moved")
        text("Filters").performClick()
        text("Warm").performClick()
        shot("filters")
        text("Background").performClick()
        shot("background")
        text("Done").performClick()
        settle(model.createSession)
        text("Warm filter applied").performScrollTo()
        assertEquals(PhotoFilter.WARM, model.library.photos.single().edits.filter)
        assertTrue(model.library.photos.single().edits.offsetY < 0)

        // Read back from disk, as after a restart.
        val again = PhotoLibrary(File(ui.activity.noBackupFilesDir, "photos"))
        assertEquals(model.library.photos, again.photos)

        text("Photo").performClick()
        ui.waitForIdle()
        shot("photos")
        ui.runOnUiThread { model.createSession.clear() }
        ui.onNode(hasContentDescription("Singapore photo", substring = true)).performClick()
        ui.waitUntil(30_000) { ui.onAllNodes(hasText("Warm filter applied")).fetchSemanticsNodes().isNotEmpty() }
        shot("detail")
        text("Delete Photo").performScrollTo().performClick()
        text("Delete").performClick()
        text("No photos yet").assertExists()
        shot("photos-empty")
        assertTrue(model.library.photos.isEmpty())
        text("Create a Photo").performClick()
        text("Take a Selfie").assertExists()
    }

    @Test fun settings() {
        start()
        text("Settings").performClick()
        text("Light").assertIsSelected()
        shot("settings")
        text("Dark").performClick()
        shot("settings-dark")
        text("Create").performClick()
        shot("result-dark")
        text("Settings").performClick()
        text("Keep photos in the Photo tab").performClick()
        assertEquals(false, model.settings.keepPhotos)
        start()
        assertEquals("not kept when turned off", 1, model.library.photos.size)
        text("Light").performScrollTo().performClick()
        text("Delete All Photos").performScrollTo().performClick()
        text("Delete").performClick()
        assertTrue(model.library.photos.isEmpty())
        text("Feedback").performClick()
        ui.onNode(hasSetTextAction() and hasText("Title")).assertExists()
        shot("feedback")
    }

    /** Background removal and filters on real pixels: the backdrop turns white and stays white. */
    @Test fun backgroundRemovalKeepsWhiteUnderFilters() {
        val green = Color.rgb(110, 150, 120)
        start(PhotoSpec.MALAYSIA, green)
        val session = model.createSession
        shot("replaced")
        assertNotEquals(green, session.result!!.bitmap.getPixel(6, 6))
        for (filter in PhotoFilter.entries) {
            ui.runOnUiThread { session.apply(PhotoEdits(filter = filter), true) }
            settle(session)
            val corner = session.result!!.bitmap.getPixel(6, 6)
            assertTrue("$filter ${Integer.toHexString(corner)}",
                minOf(Color.red(corner), Color.green(corner), Color.blue(corner)) >= 250)
        }
        ui.runOnUiThread { session.apply(PhotoEdits(), false) }
        settle(session)
        assertEquals(Color.green(green), Color.green(session.result!!.bitmap.getPixel(6, 6)))
        assertEquals("one photo, updated in place", 1, model.library.photos.size)
    }

    /** With a face found, the eyes land on the country's eye line and the head fills its share. */
    @Test fun faceIsPlacedByTheCountrysRules() {
        val source = Bitmap.createBitmap(1800, 2400, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        Canvas(source).drawRect(888f, 1068f, 912f, 1092f, Paint().apply { color = Color.RED })
        val face = FaceInfo(faceCount = 1, faceRect = RectF(700f, 900f, 1100f, 1300f), eyeY = 1080.0)
        for (spec in PhotoSpec.ALL) {
            val prepared = PreparedPhoto(source, source, face, false)
            val photo = PassportPhotoProcessor.render(prepared, spec, PhotoEdits())
            val eyes = photo.getPixel(photo.width / 2, (photo.height * (1 - spec.eyeLineFromBottom)).toInt())
            assertTrue("${spec.country}: eye line", Color.green(eyes) < 80)
            val (ideal, placed) = PassportPhotoProcessor.automaticCrop(prepared, spec)
            assertEquals(spec.headHeightFraction, 540 / placed.height, 0.001)

            fun frame(edits: PhotoEdits) =
                PhotoChecker.checks(face, source, photo, spec, false, ideal, edits.cropFrom(placed), edits)
                    .first { it.id == "frame" }.title
            assertEquals("Head size and position", frame(PhotoEdits()))
            assertEquals("Head size or position changed", frame(PhotoEdits(zoom = 1.5)))
        }
    }
}
